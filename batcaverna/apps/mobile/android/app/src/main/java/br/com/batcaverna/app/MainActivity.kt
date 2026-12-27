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
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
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

private const val IDLE_TIMEOUT_MS = 120_000L // 2 minutos de ociosidade — mesma regra anti-farm da Web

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

    // ─── Motor Anti-Farm de Estudo (paridade 1:1 com StudySessionWidget.tsx) ──
    // Só conta tempo em telas de estudo reais + interação real + app em primeiro plano + <2min ocioso.
    var studySessionActive by remember { mutableStateOf(false) }
    var studyPaused by remember { mutableStateOf(true) }
    var studyManuallyPaused by remember { mutableStateOf(false) }
    var studySeconds by remember { mutableLongStateOf(0L) }
    var sincroniaAtiva by remember { mutableStateOf(false) }
    var boosterSegundosUsados by remember { mutableIntStateOf(0) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var appInForeground by remember { mutableStateOf(true) }
    var startEmAndamento by remember { mutableStateOf(false) }
    var ultimaDuracaoSincronizada by remember { mutableLongStateOf(0L) }

    val isInStudyRoute = remember(activeTab, subPageWeb) {
        val sub = subPageWeb?.second
        if (sub != null) {
            sub.contains("/trilha") || sub.contains("/teoria") || sub.contains("/assuntos")
        } else {
            activeTab.isStudyRoute
        }
    }

    // Permissão de notificações Android 13+
    var notifPermissionGranted by remember { mutableStateOf(BatNotificationHelper.hasPermission(context)) }
    var globalFeedback by remember { mutableStateOf<String?>(null) }

    val api = remember {
        ApiClient.getApi(sessionManager) {
            loggedIn = false
            user = null
        }
    }

    fun flushHeartbeatSilencioso() {
        if (!loggedIn || !studySessionActive || studySeconds <= ultimaDuracaoSincronizada) return
        val durAtual = studySeconds
        scope.launch {
            try {
                val hb = api.heartbeatStudySession(
                    StudyHeartbeatRequest(
                        duracao_segundos = durAtual,
                        dispositivo = "app",
                        booster_segundos_usados = boosterSegundosUsados
                    )
                )
                val hbData = hb.body()?.data
                if (hb.isSuccessful && hbData != null) {
                    ultimaDuracaoSincronizada = durAtual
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

    // Chamado APENAS por atividade real de estudo dentro de uma tela de estudo
    fun registrarAtividadeRealDeEstudo() {
        if (!loggedIn || !appInForeground || !isInStudyRoute) return
        lastInteractionMs = System.currentTimeMillis()

        if (!studySessionActive && !startEmAndamento) {
            startEmAndamento = true
            scope.launch {
                try {
                    val res = api.startStudySession(StudyStartRequest(dispositivo = "app"))
                    val data = res.body()?.data
                    if (res.isSuccessful && data != null) {
                        studySessionActive = true
                        studySeconds = maxOf(studySeconds, data.duracao_segundos)
                        ultimaDuracaoSincronizada = studySeconds
                        studyPaused = false
                        studyManuallyPaused = false
                    }
                } catch (_: Exception) {
                } finally {
                    startEmAndamento = false
                }
            }
        } else if (studySessionActive && studyPaused && !studyManuallyPaused) {
            studyPaused = false
        }
    }

    // Lifecycle: pausa imediatamente ao minimizar/bloquear tela e atualiza status de notificações ao voltar
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    appInForeground = true
                    lastInteractionMs = System.currentTimeMillis()
                    notifPermissionGranted = BatNotificationHelper.hasPermission(context)
                }
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    appInForeground = false
                    if (studySessionActive && !studyPaused) {
                        studyPaused = true
                        flushHeartbeatSilencioso()
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    // Saiu de tela de estudo -> pausa imediatamente (regra anti-farm da Web)
    LaunchedEffect(isInStudyRoute) {
        if (!isInStudyRoute && studySessionActive && !studyPaused) {
            studyPaused = true
            flushHeartbeatSilencioso()
        }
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
        // Se houver query string (ex.: /chat?amigo=UUID), preserva a URL exata em subPageWeb
        val temQueryCustom = rota.contains("?") && rota != "/perfil?tab=config"
        val matchingTab = if (!temQueryCustom) BatTab.fromWebPath(rota) else null
        if (matchingTab != null) {
            subPageWeb = null
            activeTab = matchingTab
        } else {
            subPageWeb = titulo to rota
        }
    }

    // Ao logar: solicita permissão Android 13+, agenda WorkManager e recupera duração da sessão ativa (em PAUSA até estudar!)
    LaunchedEffect(loggedIn) {
        if (loggedIn) {
            requestNotificationPermissionIfNeeded()
            NotificationSyncWorker.schedulePeriodicSync(context)
            try {
                val statusRes = api.getStudyStatus()
                val ativa = statusRes.body()?.data?.sessao_ativa
                if (statusRes.isSuccessful && ativa != null) {
                    studySessionActive = true
                    studySeconds = ativa.duracao_segundos
                    ultimaDuracaoSincronizada = ativa.duracao_segundos
                    studyPaused = true // Nunca conta na Dashboard — só retoma em tela de estudo!
                }
            } catch (_: Exception) {}
        } else {
            studySessionActive = false
            studyPaused = true
            studySeconds = 0L
            NotificationSyncWorker.cancelPeriodicSync(context)
        }
    }

    // Deep link ao tocar em uma notificação nativa
    LaunchedEffect(deepLink, loggedIn) {
        if (loggedIn && deepLink != null) {
            subPageWeb = null
            if (deepLink.autoStartStudy) {
                // Direciona para tela de estudo real (Questões) em vez de farmar na Dashboard
                activeTab = BatTab.QUESTOES
            } else {
                deepLink.targetTab?.let { activeTab = it }
            }
            if (deepLink.openNotifications) showNotificacoesSheet = true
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

    // Ticker Anti-Farm (1s) + Detecção de Ociosidade (2 min) + Heartbeat (30s)
    LaunchedEffect(loggedIn, studySessionActive, studyPaused, isInStudyRoute, appInForeground) {
        if (!loggedIn || !studySessionActive || studyPaused || !isInStudyRoute || !appInForeground) {
            return@LaunchedEffect
        }
        var segundosDesdeHeartbeat = 0
        while (studySessionActive && !studyPaused && isInStudyRoute && appInForeground) {
            delay(1000L)

            // Pausa automaticamente após 2 minutos sem toque/interação
            if (System.currentTimeMillis() - lastInteractionMs >= IDLE_TIMEOUT_MS) {
                studyPaused = true
                flushHeartbeatSilencioso()
                break
            }

            studySeconds += 1L
            segundosDesdeHeartbeat += 1
            if (sincroniaAtiva) boosterSegundosUsados += 1

            if (segundosDesdeHeartbeat >= 30) {
                segundosDesdeHeartbeat = 0
                flushHeartbeatSilencioso()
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

    // Subpáginas específicas fora do dock principal (ex.: Trilha/Edital ou DM direta /chat?amigo=...)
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
            // Detecta toques reais apenas em telas de estudo para o timer anti-farm
            .pointerInput(isInStudyRoute) {
                awaitPointerEventScope {
                    while (true) {
                        awaitPointerEvent(PointerEventPass.Initial)
                        if (isInStudyRoute) {
                            lastInteractionMs = System.currentTimeMillis()
                            if (studySessionActive && studyPaused && !studyManuallyPaused) {
                                studyPaused = false
                            }
                        }
                    }
                }
            }
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Top Bar Oficial BatCaverna (logo oficial + badge anti-farm + sino com badge)
            AnimatedVisibility(visible = mostrarCromo) {
                BatAppTopBar(
                    unreadNotifications = unreadNotifCount,
                    studySessionActive = studySessionActive,
                    studyPaused = studyPaused,
                    isInStudyRoute = isInStudyRoute,
                    studySeconds = studySeconds,
                    sincroniaAtiva = sincroniaAtiva,
                    onStudyBadgeClick = {
                        when {
                            !studySessionActive -> activeTab = BatTab.CONCURSOS
                            !isInStudyRoute -> activeTab = BatTab.QUESTOES
                            studyPaused -> {
                                studyManuallyPaused = false
                                studyPaused = false
                                lastInteractionMs = System.currentTimeMillis()
                            }
                            else -> {
                                studyManuallyPaused = true
                                studyPaused = true
                                flushHeartbeatSilencioso()
                            }
                        }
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
                        LaunchedEffect(tab) {
                            if (tab.isStudyRoute) registrarAtividadeRealDeEstudo()
                        }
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
                                onConversarAmigo = { amigoId ->
                                    openRouteSmart("Chat & Squad", "/chat?amigo=$amigoId")
                                },
                                onOpenWebModule = { titulo, rota -> openRouteSmart(titulo, rota) }
                            )

                            BatTab.QUESTOES -> {
                                LaunchedEffect(Unit) { registrarAtividadeRealDeEstudo() }
                                QuestoesScreen(
                                    api = api,
                                    concursoInicial = concursoQuestoes,
                                    onXpChanged = { novoXp, novoNivel ->
                                        registrarAtividadeRealDeEstudo()
                                        val updated = currentUser.copy(
                                            xp_total = novoXp,
                                            nivel_atual = novoNivel ?: currentUser.nivel_atual
                                        )
                                        user = updated
                                        sessionManager.saveUser(updated)
                                    }
                                )
                            }

                            BatTab.SIMULADO -> SimuladoScreen(
                                api = api,
                                concursoInicial = concursoSimulado,
                                onXpChanged = { novoXp ->
                                    registrarAtividadeRealDeEstudo()
                                    val updated = currentUser.copy(xp_total = novoXp)
                                    user = updated
                                    sessionManager.saveUser(updated)
                                },
                                onExamActiveChanged = { ativo ->
                                    simuladoEmProva = ativo
                                    if (ativo) registrarAtividadeRealDeEstudo()
                                }
                            )

                            BatTab.REVISOES -> {
                                LaunchedEffect(Unit) { registrarAtividadeRealDeEstudo() }
                                RevisoesScreen(
                                    api = api,
                                    onXpChanged = { novoXp, novoNivel ->
                                        registrarAtividadeRealDeEstudo()
                                        val updated = currentUser.copy(
                                            xp_total = novoXp,
                                            nivel_atual = novoNivel ?: currentUser.nivel_atual
                                        )
                                        user = updated
                                        sessionManager.saveUser(updated)
                                    },
                                    onVencidasChanged = { revisoesVencidasCount = it }
                                )
                            }

                            BatTab.CADERNO -> {
                                LaunchedEffect(Unit) { registrarAtividadeRealDeEstudo() }
                                CadernoErrosScreen(api = api)
                            }

                            BatTab.BIZUS -> BizusScreen(
                                api = api,
                                concursoInicial = concursoBizus
                            )

                            BatTab.RANKING -> RankingConcursosScreen(
                                api = api,
                                currentUserId = currentUser.id,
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
                                onAbrirEditalWeb = { titulo, rota -> openRouteSmart(titulo, rota) },
                                onConversarAmigo = { amigoId ->
                                    openRouteSmart("Chat & Squad", "/chat?amigo=$amigoId")
                                }
                            )

                            BatTab.CONCURSOS -> RankingConcursosScreen(
                                api = api,
                                currentUserId = currentUser.id,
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
                                onAbrirEditalWeb = { titulo, rota -> openRouteSmart(titulo, rota) },
                                onConversarAmigo = { amigoId ->
                                    openRouteSmart("Chat & Squad", "/chat?amigo=$amigoId")
                                }
                            )

                            BatTab.PERFIL -> PerfilScreen(
                                api = api,
                                sessionManager = sessionManager,
                                user = currentUser,
                                notificationsPermissionGranted = notifPermissionGranted,
                                onRequestNotificationPermission = { requestNotificationPermissionIfNeeded() },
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
            onEntrarEmCombate = { sigla ->
                concursoQuestoes = sigla
                activeTab = BatTab.QUESTOES
            },
            onDismiss = { showNotificacoesSheet = false }
        )
    }
}
