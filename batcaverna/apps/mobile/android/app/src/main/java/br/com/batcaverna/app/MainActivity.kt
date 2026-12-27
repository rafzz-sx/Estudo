package br.com.batcaverna.app

import android.Manifest
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.notifications.BatNotificationHelper
import br.com.batcaverna.app.notifications.NotificationSyncWorker
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.screens.*
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class NotificationDeepLink(
    val targetTab: BatTab? = null,
    val openNotifications: Boolean = false,
    val autoStartStudy: Boolean = false,
    val timestamp: Long = System.currentTimeMillis()
)

class MainActivity : ComponentActivity() {

    private lateinit var sessionManager: SessionManager
    private var deepLinkState by mutableStateOf<NotificationDeepLink?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0B0B0F")),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0B0B0F"))
        )

        sessionManager = SessionManager(applicationContext)
        BatNotificationHelper.ensureChannels(applicationContext)
        parseIntentDeepLink(intent)

        setContent {
            BatCavernaTheme {
                BatCavernaNativeRoot(
                    sessionManager = sessionManager,
                    deepLink = deepLinkState,
                    onConsumeDeepLink = { deepLinkState = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        parseIntentDeepLink(intent)
    }

    private fun parseIntentDeepLink(intent: Intent?) {
        intent ?: return
        val tabRaw = intent.getStringExtra(BatNotificationHelper.EXTRA_TARGET_TAB)
        val openNotif = intent.getBooleanExtra(BatNotificationHelper.EXTRA_OPEN_NOTIFICATIONS, false)
        val startStudy = intent.getBooleanExtra(BatNotificationHelper.EXTRA_START_STUDY, false)
        if (tabRaw != null || openNotif || startStudy) {
            deepLinkState = NotificationDeepLink(
                targetTab = BatTab.fromId(tabRaw),
                openNotifications = openNotif,
                autoStartStudy = startStudy
            )
        }
    }
}

@Composable
private fun BatCavernaNativeRoot(
    sessionManager: SessionManager,
    deepLink: NotificationDeepLink?,
    onConsumeDeepLink: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()

    var user by remember { mutableStateOf(sessionManager.getUser()) }
    var loggedIn by remember { mutableStateOf(sessionManager.isLoggedIn() && user != null) }

    var activeTab by remember { mutableStateOf(BatTab.INICIO) }
    var concursoQuestoes by remember { mutableStateOf<String?>(null) }
    var concursoSimulado by remember { mutableStateOf<String?>(null) }
    var concursoBizus by remember { mutableStateOf<String?>(null) }
    var subPageWeb by remember { mutableStateOf<Pair<String, String>?>(null) }
    var simuladoEmProva by remember { mutableStateOf(false) }

    // Sheets & Badges
    var showExplorarSheet by remember { mutableStateOf(false) }
    var showNotificacoesSheet by remember { mutableStateOf(false) }
    var notificacoes by remember { mutableStateOf<List<NotificacaoItem>>(emptyList()) }
    var unreadNotifCount by remember { mutableIntStateOf(0) }
    var revisoesVencidasCount by remember { mutableIntStateOf(0) }

    // Sessão de estudo ao vivo (persiste entre abas + envia heartbeat a cada 30s)
    var studyActive by remember { mutableStateOf(false) }
    var studySeconds by remember { mutableLongStateOf(0L) }
    var studyMultiplicador by remember { mutableDoubleStateOf(1.0) }
    var sincroniaAtiva by remember { mutableStateOf(false) }
    var boosterSegundosUsados by remember { mutableIntStateOf(0) }

    // Permissão de notificações Android 13+ (atualiza também ao voltar das Configurações)
    var notifPermissionGranted by remember { mutableStateOf(BatNotificationHelper.hasPermission(context)) }
    var globalFeedback by remember { mutableStateOf<String?>(null) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                notifPermissionGranted = BatNotificationHelper.hasPermission(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        notifPermissionGranted = granted || BatNotificationHelper.hasPermission(context)
        if (notifPermissionGranted) {
            NotificationSyncWorker.schedulePeriodicSync(context)
            globalFeedback = "Notificações ativadas com sucesso!"
        }
    }

    fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            if (!BatNotificationHelper.hasPermission(context)) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                notifPermissionGranted = true
            }
        } else {
            notifPermissionGranted = BatNotificationHelper.hasPermission(context)
        }
    }

    fun openRouteSmart(titulo: String, rota: String) {
        val matchingTab = BatTab.fromWebPath(rota)
        if (matchingTab != null) {
            subPageWeb = null
            activeTab = matchingTab
        } else {
            subPageWeb = titulo to rota
        }
    }

    val api = remember {
        ApiClient.getApi(sessionManager) {
            loggedIn = false
            user = null
        }
    }

    fun iniciarSessaoEstudo() {
        if (studyActive) return
        scope.launch {
            try {
                val res = api.startStudySession(StudyStartRequest(dispositivo = "app"))
                val data = res.body()?.data
                if (res.isSuccessful && data != null) {
                    studyActive = true
                    studySeconds = data.duracao_segundos
                    studyMultiplicador = data.multiplicador
                    globalFeedback = "Sessão de estudo iniciada! Foco total."
                }
            } catch (_: Exception) {
                globalFeedback = "Não foi possível iniciar o cronômetro agora."
            }
        }
    }

    fun finalizarSessaoEstudo() {
        if (!studyActive) return
        scope.launch {
            try {
                api.stopStudySession()
                studyActive = false
                sincroniaAtiva = false
                globalFeedback = "Sessão de estudo finalizada e salva!"
            } catch (_: Exception) {
                studyActive = false
            }
        }
    }

    // Solicita permissão Android 13+, agenda WorkManager e recupera sessão de estudo ativa ao logar
    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            requestNotificationPermissionIfNeeded()
            NotificationSyncWorker.schedulePeriodicSync(context)
            try {
                val statusRes = api.getStudyStatus()
                val ativa = statusRes.body()?.data?.sessao_ativa
                if (statusRes.isSuccessful && ativa != null) {
                    studyActive = true
                    studySeconds = ativa.duracao_segundos
                    studyMultiplicador = ativa.multiplicador
                }
            } catch (_: Exception) {}
        } else {
            studyActive = false
            studySeconds = 0L
            NotificationSyncWorker.cancelPeriodicSync(context)
        }
    }

    // Deep link ao tocar em uma notificação nativa
    LaunchedEffect(deepLink, loggedIn) {
        if (loggedIn && deepLink != null) {
            subPageWeb = null
            deepLink.targetTab?.let { activeTab = it }
            if (deepLink.openNotifications) showNotificacoesSheet = true
            if (deepLink.autoStartStudy) iniciarSessaoEstudo()
            onConsumeDeepLink()
        }
    }

    // Polling de notificações em primeiro plano (a cada 45s) + disparo de alerta nativo
    LaunchedEffect(loggedIn) {
        if (!loggedIn) return@LaunchedEffect
        while (true) {
            try {
                val res = api.getNotificacoes()
                val data = res.body()?.data
                if (res.isSuccessful && data != null) {
                    notificacoes = data.notificacoes
                    unreadNotifCount = data.nao_lidas
                    BatNotificationHelper.notifyNewItems(context, data.notificacoes)
                }
            } catch (_: Exception) {}
            delay(45_000L)
        }
    }

    // Cronômetro de estudo (tick a cada 1s + heartbeat no servidor a cada 30s)
    LaunchedEffect(loggedIn, studyActive) {
        if (!loggedIn || !studyActive) return@LaunchedEffect
        var segundosDesdeHeartbeat = 0
        while (studyActive) {
            delay(1000L)
            studySeconds += 1L
            segundosDesdeHeartbeat += 1
            if (sincroniaAtiva) boosterSegundosUsados += 1

            if (segundosDesdeHeartbeat >= 30) {
                segundosDesdeHeartbeat = 0
                try {
                    val hb = api.heartbeatStudySession(
                        StudyHeartbeatRequest(
                            duracao_segundos = studySeconds,
                            dispositivo = "app",
                            booster_segundos_usados = boosterSegundosUsados
                        )
                    )
                    val hbData = hb.body()?.data
                    if (hb.isSuccessful && hbData != null) {
                        studyMultiplicador = hbData.multiplicador
                        sincroniaAtiva = hbData.sincronia_esquadrao || hbData.booster_ativo
                        val uAtual = user
                        if (uAtual != null && hbData.xp_total != null && hbData.xp_total > uAtual.xp_total) {
                            val updated = uAtual.copy(
                                xp_total = hbData.xp_total,
                                nivel_atual = hbData.nivel?.nivel ?: uAtual.nivel_atual
                            )
                            user = updated
                            sessionManager.saveUser(updated)
                        }
                    }
                } catch (_: Exception) {}
            }
        }
    }

    if (!loggedIn || user == null) {
        AuthScreen(
            api = api,
            sessionManager = sessionManager,
            onAuthSuccess = { newUser ->
                user = newUser
                loggedIn = true
                activeTab = BatTab.INICIO
            }
        )
        return
    }

    // Subpáginas específicas fora do dock principal (ex.: Trilha/Edital de um concurso específico)
    val currentSubPage = subPageWeb
    if (currentSubPage != null) {
        WebModuleScreen(
            titulo = currentSubPage.first,
            path = currentSubPage.second,
            sessionManager = sessionManager,
            embeddedInShell = false,
            onBack = { subPageWeb = null }
        )
        return
    }

    val currentUser = user!!
    val isAdmin = currentUser.role == "admin"
    val userInitial = (currentUser.apelido.firstOrNull() ?: currentUser.nome.firstOrNull() ?: 'B').uppercase()
    val mostrarCromo = !simuladoEmProva

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(BatBg)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar Oficial BatCaverna (logo oficial + timer vivo + sino com badge)
            AnimatedVisibility(visible = mostrarCromo) {
                BatAppTopBar(
                    unreadNotifications = unreadNotifCount,
                    studySessionActive = studyActive,
                    studySeconds = studySeconds,
                    sincroniaAtiva = sincroniaAtiva,
                    onToggleStudy = {
                        if (studyActive) finalizarSessaoEstudo() else iniciarSessaoEstudo()
                    },
                    onOpenNotifications = { showNotificacoesSheet = true }
                )
            }

            // Conteúdo principal com transição suave entre TODAS as abas da plataforma
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                Crossfade(
                    targetState = activeTab,
                    animationSpec = tween(durationMillis = 190),
                    label = "tab_crossfade"
                ) { tab ->
                    val embeddedPath = tab.webPath
                    if (embeddedPath != null) {
                        WebModuleScreen(
                            titulo = tab.fullTitle,
                            path = embeddedPath,
                            sessionManager = sessionManager,
                            embeddedInShell = true
                        )
                    } else {
                        when (tab) {
                            BatTab.INICIO -> DashboardScreen(
                                api = api,
                                user = currentUser,
                                studyActive = studyActive,
                                studySeconds = studySeconds,
                                studyMultiplicador = studyMultiplicador,
                                sincroniaAtiva = sincroniaAtiva,
                                onToggleStudy = {
                                    if (studyActive) finalizarSessaoEstudo() else iniciarSessaoEstudo()
                                },
                                onStartStudy = { iniciarSessaoEstudo() },
                                onUserUpdated = { updated ->
                                    user = updated
                                    sessionManager.saveUser(updated)
                                },
                                onRevisoesCountUpdated = { revisoesVencidasCount = it },
                                onGoQuestoes = { sigla ->
                                    concursoQuestoes = sigla
                                    activeTab = BatTab.QUESTOES
                                },
                                onGoSimulado = { sigla ->
                                    concursoSimulado = sigla
                                    activeTab = BatTab.SIMULADO
                                },
                                onGoRevisoes = { activeTab = BatTab.REVISOES },
                                onGoCaderno = { activeTab = BatTab.CADERNO },
                                onGoBizus = { sigla ->
                                    concursoBizus = sigla
                                    activeTab = BatTab.BIZUS
                                },
                                onGoConcursos = { activeTab = BatTab.CONCURSOS },
                                onOpenWebModule = { titulo, rota -> openRouteSmart(titulo, rota) }
                            )

                            BatTab.QUESTOES -> QuestoesScreen(
                                api = api,
                                concursoInicial = concursoQuestoes,
                                onXpChanged = { novoXp, novoNivel ->
                                    val updated = currentUser.copy(
                                        xp_total = novoXp,
                                        nivel_atual = novoNivel ?: currentUser.nivel_atual
                                    )
                                    user = updated
                                    sessionManager.saveUser(updated)
                                }
                            )

                            BatTab.SIMULADO -> SimuladoScreen(
                                api = api,
                                concursoInicial = concursoSimulado,
                                onXpChanged = { novoXp ->
                                    val updated = currentUser.copy(xp_total = novoXp)
                                    user = updated
                                    sessionManager.saveUser(updated)
                                },
                                onExamActiveChanged = { simuladoEmProva = it }
                            )

                            BatTab.REVISOES -> RevisoesScreen(
                                api = api,
                                onXpChanged = { novoXp, novoNivel ->
                                    val updated = currentUser.copy(
                                        xp_total = novoXp,
                                        nivel_atual = novoNivel ?: currentUser.nivel_atual
                                    )
                                    user = updated
                                    sessionManager.saveUser(updated)
                                },
                                onVencidasChanged = { revisoesVencidasCount = it }
                            )

                            BatTab.CADERNO -> CadernoErrosScreen(api = api)

                            BatTab.BIZUS -> BizusScreen(
                                api = api,
                                concursoInicial = concursoBizus
                            )

                            BatTab.RANKING -> RankingConcursosScreen(
                                api = api,
                                abaInicial = "ranking",
                                onTreinarConcurso = { sigla ->
                                    concursoQuestoes = sigla
                                    activeTab = BatTab.QUESTOES
                                },
                                onSimuladoConcurso = { sigla ->
                                    concursoSimulado = sigla
                                    activeTab = BatTab.SIMULADO
                                },
                                onBizusConcurso = { sigla ->
                                    concursoBizus = sigla
                                    activeTab = BatTab.BIZUS
                                },
                                onAbrirEditalWeb = { titulo, rota -> openRouteSmart(titulo, rota) }
                            )

                            BatTab.CONCURSOS -> RankingConcursosScreen(
                                api = api,
                                abaInicial = "concursos",
                                onTreinarConcurso = { sigla ->
                                    concursoQuestoes = sigla
                                    activeTab = BatTab.QUESTOES
                                },
                                onSimuladoConcurso = { sigla ->
                                    concursoSimulado = sigla
                                    activeTab = BatTab.SIMULADO
                                },
                                onBizusConcurso = { sigla ->
                                    concursoBizus = sigla
                                    activeTab = BatTab.BIZUS
                                },
                                onAbrirEditalWeb = { titulo, rota -> openRouteSmart(titulo, rota) }
                            )

                            BatTab.PERFIL -> PerfilScreen(
                                api = api,
                                sessionManager = sessionManager,
                                user = currentUser,
                                notificationsPermissionGranted = notifPermissionGranted,
                                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
                                onTestNotification = {
                                    if (!BatNotificationHelper.hasPermission(context)) {
                                        requestNotificationPermissionIfNeeded()
                                        globalFeedback = "Autorize as notificações primeiro e toque em Testar novamente."
                                    } else {
                                        val ok = BatNotificationHelper.sendTestNotification(context)
                                        globalFeedback = if (ok) {
                                            "Notificação enviada! Puxe a barra de status do Android."
                                        } else {
                                            "Verifique as permissões de notificação do app nas Configurações."
                                        }
                                    }
                                },
                                onUserUpdated = { updated ->
                                    user = updated
                                    sessionManager.saveUser(updated)
                                },
                                onGoRevisoes = { activeTab = BatTab.REVISOES },
                                onGoCaderno = { activeTab = BatTab.CADERNO },
                                onGoBizus = { activeTab = BatTab.BIZUS },
                                onOpenWebModule = { titulo, rota -> openRouteSmart(titulo, rota) },
                                onLogout = {
                                    NotificationSyncWorker.cancelPeriodicSync(context)
                                    BatNotificationHelper.clearHistory(context)
                                    ApiClient.reset()
                                    loggedIn = false
                                    user = null
                                }
                            )

                            else -> Unit
                        }
                    }
                }
            }
        }

        // Dock Flutuante em formato de pílula (Floating Pill Dock) com TODAS as abas + animação spring
        AnimatedVisibility(
            visible = mostrarCromo,
            enter = slideInVertically { it } + fadeIn(),
            exit = slideOutVertically { it } + fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            FloatingPillDock(
                activeTab = activeTab,
                isAdmin = isAdmin,
                userAvatarUrl = currentUser.avatar_url,
                userInitial = userInitial,
                revisoesBadge = revisoesVencidasCount,
                onSelectTab = { activeTab = it },
                onOpenExplorar = { showExplorarSheet = true }
            )
        }

        // Feedback global discreto acima do Dock Flutuante
        if (globalFeedback != null) {
            LaunchedEffect(globalFeedback) {
                delay(3200)
                globalFeedback = null
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(bottom = 92.dp, start = 18.dp, end = 18.dp),
                shape = RoundedCornerShape(14.dp),
                color = BatCardElevated,
                border = BorderStroke(1.dp, BatGold)
            ) {
                Text(
                    text = globalFeedback!!,
                    color = BatText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 11.dp)
                )
            }
        }
    }

    // Sheet "Explorar Plataforma" (botão Mais)
    if (showExplorarSheet) {
        ExplorarArsenalSheet(
            isAdmin = isAdmin,
            revisoesVencidas = revisoesVencidasCount,
            onDismiss = { showExplorarSheet = false },
            onSelectTab = { activeTab = it }
        )
    }

    // Sheet Central de Notificações
    if (showNotificacoesSheet) {
        NotificacoesSheet(
            api = api,
            notificacoes = notificacoes,
            onNotificacoesChanged = { lista, naoLidas ->
                notificacoes = lista
                unreadNotifCount = naoLidas
            },
            onEntrarEmCombate = {
                activeTab = BatTab.INICIO
                iniciarSessaoEstudo()
            },
            onTestarNotificacaoNativa = {
                if (!BatNotificationHelper.hasPermission(context)) {
                    requestNotificationPermissionIfNeeded()
                    globalFeedback = "Autorize as notificações primeiro e toque em Testar novamente."
                } else {
                    val ok = BatNotificationHelper.sendTestNotification(context)
                    globalFeedback = if (ok) {
                        "Notificação enviada! Veja na barra de notificações do celular."
                    } else {
                        "Ative as notificações nas Configurações do Android."
                    }
                }
            },
            onDismiss = { showNotificacoesSheet = false }
        )
    }
}
