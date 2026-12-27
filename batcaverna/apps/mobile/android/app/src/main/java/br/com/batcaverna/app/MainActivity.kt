package br.com.batcaverna.app

import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.ApiClient
import br.com.batcaverna.app.data.SessionManager
import br.com.batcaverna.app.data.UserProfile
import br.com.batcaverna.app.ui.screens.*
import br.com.batcaverna.app.ui.theme.*

private enum class BatTab(val label: String, val icon: ImageVector) {
    INICIO("Início", Icons.Rounded.Home),
    QUESTOES("Questões", Icons.Rounded.Quiz),
    SIMULADO("Simulado", Icons.Rounded.Timer),
    RANKING("Ranking", Icons.Rounded.EmojiEvents),
    PERFIL("Perfil", Icons.Rounded.Person)
}

class MainActivity : ComponentActivity() {

    private lateinit var sessionManager: SessionManager

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#0B0B0F")),
            navigationBarStyle = SystemBarStyle.dark(AndroidColor.parseColor("#111118"))
        )

        sessionManager = SessionManager(applicationContext)

        setContent {
            BatCavernaTheme {
                BatCavernaNativeRoot(sessionManager = sessionManager)
            }
        }
    }
}

@Composable
private fun BatCavernaNativeRoot(sessionManager: SessionManager) {
    var user by remember { mutableStateOf(sessionManager.getUser()) }
    var loggedIn by remember { mutableStateOf(sessionManager.isLoggedIn() && user != null) }

    var activeTab by remember { mutableStateOf(BatTab.INICIO) }
    var concursoQuestoes by remember { mutableStateOf<String?>(null) }
    var concursoSimulado by remember { mutableStateOf<String?>(null) }
    var rankingSubTab by remember { mutableStateOf("ranking") }
    var webModule by remember { mutableStateOf<Pair<String, String>?>(null) }

    val api = remember {
        ApiClient.getApi(sessionManager) {
            loggedIn = false
            user = null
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

    // Módulo extra secundário (Chat, Redação, Música, etc.)
    val currentWeb = webModule
    if (currentWeb != null) {
        WebModuleScreen(
            titulo = currentWeb.first,
            path = currentWeb.second,
            sessionManager = sessionManager,
            onBack = { webModule = null }
        )
        return
    }

    Scaffold(
        containerColor = BatBg,
        bottomBar = {
            NavigationBar(
                containerColor = BatBgSecondary,
                tonalElevation = 0.dp
            ) {
                BatTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    NavigationBarItem(
                        selected = selected,
                        onClick = {
                            if (tab == BatTab.RANKING) rankingSubTab = "ranking"
                            activeTab = tab
                        },
                        icon = {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = tab.label,
                                modifier = Modifier.size(22.dp)
                            )
                        },
                        label = {
                            Text(
                                text = tab.label,
                                fontSize = 11.sp,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        colors = NavigationBarItemDefaults.colors(
                            selectedIconColor = BatBg,
                            selectedTextColor = BatGold,
                            indicatorColor = BatGold,
                            unselectedIconColor = BatTextMuted,
                            unselectedTextColor = BatTextMuted
                        )
                    )
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val currentUser = user!!
            when (activeTab) {
                BatTab.INICIO -> DashboardScreen(
                    api = api,
                    user = currentUser,
                    onUserUpdated = { updated ->
                        user = updated
                        sessionManager.saveUser(updated)
                    },
                    onGoQuestoes = { sigla ->
                        concursoQuestoes = sigla
                        activeTab = BatTab.QUESTOES
                    },
                    onGoSimulado = { sigla ->
                        concursoSimulado = sigla
                        activeTab = BatTab.SIMULADO
                    },
                    onGoConcursos = {
                        rankingSubTab = "concursos"
                        activeTab = BatTab.RANKING
                    },
                    onOpenWebModule = { titulo, rota ->
                        webModule = titulo to rota
                    }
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
                    }
                )

                BatTab.RANKING -> RankingConcursosScreen(
                    api = api,
                    abaInicial = rankingSubTab,
                    onTreinarConcurso = { sigla ->
                        concursoQuestoes = sigla
                        activeTab = BatTab.QUESTOES
                    }
                )

                BatTab.PERFIL -> PerfilScreen(
                    api = api,
                    sessionManager = sessionManager,
                    user = currentUser,
                    onUserUpdated = { updated ->
                        user = updated
                        sessionManager.saveUser(updated)
                    },
                    onOpenWebModule = { titulo, rota ->
                        webModule = titulo to rota
                    },
                    onLogout = {
                        ApiClient.reset()
                        loggedIn = false
                        user = null
                    }
                )
            }
        }
    }
}
