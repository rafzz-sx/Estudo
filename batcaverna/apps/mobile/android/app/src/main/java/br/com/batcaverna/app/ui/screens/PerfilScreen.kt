package br.com.batcaverna.app.ui.screens

import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.BuildConfig
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.BatOfficialLogo
import br.com.batcaverna.app.ui.components.BatSurfaceCard
import br.com.batcaverna.app.ui.components.StatBadge
import br.com.batcaverna.app.ui.components.formatarTempoEstudo
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

@Composable
fun PerfilScreen(
    api: BatCavernaApi,
    sessionManager: SessionManager,
    user: UserProfile,
    notificationsPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onTestNotification: () -> Unit,
    onUserUpdated: (UserProfile) -> Unit,
    onGoRevisoes: () -> Unit,
    onGoCaderno: () -> Unit,
    onGoBizus: () -> Unit,
    onOpenWebModule: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var editando by remember { mutableStateOf(false) }
    var nomeEdit by remember { mutableStateOf(user.nome) }
    var apelidoEdit by remember { mutableStateOf(user.apelido) }
    var bioEdit by remember { mutableStateOf(user.bio ?: "") }
    var salvando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BatBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho do Perfil
        item {
            BatSurfaceCard(borderColor = BatGold.copy(alpha = 0.45f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    if (!user.avatar_url.isNullOrBlank() && user.avatar_url.startsWith("https://")) {
                        AsyncImage(
                            model = user.avatar_url,
                            contentDescription = "Avatar",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(BatBgSecondary)
                        )
                    } else {
                        Box(
                            modifier = Modifier
                                .size(66.dp)
                                .clip(CircleShape)
                                .background(BatGoldSoft),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = (user.apelido.firstOrNull() ?: user.nome.firstOrNull() ?: 'B').uppercase(),
                                fontWeight = FontWeight.Black,
                                fontSize = 26.sp,
                                color = BatGold
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(user.apelido.ifBlank { user.nome }, style = MaterialTheme.typography.titleLarge)
                        Text(user.nome, fontSize = 13.sp, color = BatTextSecondary)
                        Text(user.email, fontSize = 11.sp, color = BatTextMuted)
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Nível ${user.nivel_info?.nivel ?: user.nivel_atual} • ${user.nivel_info?.titulo ?: "Recruta"} • ${user.xp_total} XP",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BatGold
                        )
                    }
                }

                if (!user.bio.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(user.bio, fontSize = 13.sp, color = BatTextSecondary)
                }

                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = {
                        nomeEdit = user.nome
                        apelidoEdit = user.apelido
                        bioEdit = user.bio ?: ""
                        editando = true
                    },
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, BatGold),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Editar Perfil", color = BatGold, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Estatísticas Gerais
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatBadge("Streak Atual", "🔥 ${user.streak_dias}d", BatAmber, Modifier.weight(1f))
                    StatBadge("Maior Combo", "⚡ ${user.maior_combo_pessoal}x", BatGold, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatBadge("Tempo Estudo", formatarTempoEstudo(user.tempoTotalEfetivo), BatBlue, Modifier.weight(1f))
                    StatBadge("Precisão", "${user.taxaAcertoEfetiva.toInt()}%", BatGreen, Modifier.weight(1f))
                }
            }
        }

        // Notificações no Dispositivo
        item {
            BatSurfaceCard(
                borderColor = if (notificationsPermissionGranted) BatGreen.copy(alpha = 0.45f) else BatAmber.copy(alpha = 0.5f)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = if (notificationsPermissionGranted) Icons.Rounded.NotificationsActive else Icons.Rounded.NotificationsOff,
                        contentDescription = null,
                        tint = if (notificationsPermissionGranted) BatGreen else BatAmber,
                        modifier = Modifier.size(22.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Notificações no Celular",
                            fontWeight = FontWeight.Bold,
                            fontSize = 15.sp,
                            color = BatText
                        )
                        Text(
                            text = if (notificationsPermissionGranted) {
                                "Ativas • Você receberá alertas quando amigos começarem a estudar"
                            } else {
                                "Desativadas • Ative para receber alertas do esquadrão"
                            },
                            fontSize = 12.sp,
                            color = BatTextSecondary
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    if (!notificationsPermissionGranted) {
                        Button(
                            onClick = onRequestNotificationPermission,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ativar Alertas", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    } else {
                        OutlinedButton(
                            onClick = {
                                val intent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                                }
                                runCatching { context.startActivity(intent) }
                            },
                            shape = RoundedCornerShape(10.dp),
                            border = BorderStroke(1.dp, BatBorder),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Canais Android", color = BatText, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        }
                    }

                    Button(
                        onClick = onTestNotification,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BatGoldSoft, contentColor = BatGold),
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Testar Alerta", fontWeight = FontWeight.Black, fontSize = 12.sp)
                    }
                }
            }
        }

        // Acesso Rápido à Plataforma Completa
        item {
            BatSurfaceCard {
                Text("FERRAMENTAS DA PLATAFORMA", style = MaterialTheme.typography.labelSmall, color = BatGold)
                Spacer(modifier = Modifier.height(10.dp))

                val atalhosNativos = listOf(
                    Triple("Revisões Espaçadas (SRS)", "Fila inteligente de memorização", onGoRevisoes),
                    Triple("Caderno de Erros", "Raio-X e anotações de estudo", onGoCaderno),
                    Triple("Bizus & Macetes", "Resumos rápidos de prova", onGoBizus)
                )

                atalhosNativos.forEach { (titulo, sub, acao) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BatBgSecondary,
                        border = BorderStroke(1.dp, BatBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        onClick = acao
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BatText)
                            Text(sub, fontSize = 11.sp, color = BatTextMuted)
                        }
                    }
                }

                val extras = buildList {
                    add(Triple("Chat & Grupos (Squad)", "/chat", "Conversas e estudo em grupo"))
                    add(Triple("Redação Multi-Banca", "/redacao", "ENEM e concursos militares"))
                    add(Triple("Cronograma", "/cronograma", "Plano semanal de estudos"))
                    add(Triple("Progresso & Estatísticas", "/progresso", "Gráficos detalhados de desempenho"))
                    add(Triple("Player de Música", "/musica", "Foco, Lo-Fi e playlists"))
                    add(Triple("Novidades da Plataforma", "/novidades", "Histórico de atualizações"))
                    add(Triple("Suporte / Tickets", "/tickets", "Falar com a equipe"))
                    if (user.role == "admin") {
                        add(Triple("Painel Admin", "/admin", "Moderação e gestão"))
                    }
                }

                extras.forEach { (titulo, rota, sub) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BatBgSecondary,
                        border = BorderStroke(1.dp, BatBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        onClick = { onOpenWebModule(titulo, rota) }
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BatText)
                            Text(sub, fontSize = 11.sp, color = BatTextMuted)
                        }
                    }
                }
            }
        }

        if (aviso != null) {
            item {
                Text(aviso!!, color = BatGold, fontSize = 13.sp, fontWeight = FontWeight.Bold)
            }
        }

        // Sair da Conta + Rodapé limpo com Logo Oficial
        item {
            Button(
                onClick = {
                    scope.launch {
                        try {
                            api.logout(LogoutRequest(sessionManager.getRefreshToken()))
                        } catch (_: Exception) {}
                        sessionManager.clearSession()
                        onLogout()
                    }
                },
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(containerColor = BatRedSoft, contentColor = BatRed),
                border = BorderStroke(1.dp, BatRed.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().height(48.dp)
            ) {
                Text("Sair da Conta", fontWeight = FontWeight.ExtraBold)
            }
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically
            ) {
                BatOfficialLogo(size = 18.dp, showGlow = false)
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                    text = "BatCaverna • v${BuildConfig.VERSION_NAME}",
                    fontSize = 11.sp,
                    color = BatTextMuted
                )
            }
        }
    }

    if (editando) {
        AlertDialog(
            onDismissRequest = { editando = false },
            containerColor = BatCard,
            title = { Text("Editar Perfil", color = BatText, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nomeEdit,
                        onValueChange = { nomeEdit = it },
                        label = { Text("Nome") },
                        singleLine = true,
                        colors = batTextFieldColors()
                    )
                    OutlinedTextField(
                        value = apelidoEdit,
                        onValueChange = { apelidoEdit = it },
                        label = { Text("Apelido") },
                        singleLine = true,
                        colors = batTextFieldColors()
                    )
                    OutlinedTextField(
                        value = bioEdit,
                        onValueChange = { bioEdit = it.take(150) },
                        label = { Text("Bio (até 150 caracteres)") },
                        maxLines = 3,
                        colors = batTextFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        salvando = true
                        scope.launch {
                            try {
                                val res = api.patchMe(
                                    PatchPerfilRequest(
                                        nome = nomeEdit.trim(),
                                        apelido = apelidoEdit.trim(),
                                        bio = bioEdit.trim()
                                    )
                                )
                                if (res.isSuccessful && res.body()?.data != null) {
                                    onUserUpdated(res.body()!!.data!!)
                                    aviso = "Perfil atualizado com sucesso!"
                                    editando = false
                                } else {
                                    aviso = res.body()?.error ?: "Erro ao atualizar perfil."
                                }
                            } catch (_: Exception) {
                                aviso = "Falha de rede ao salvar perfil."
                            } finally {
                                salvando = false
                            }
                        }
                    },
                    enabled = !salvando,
                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg)
                ) {
                    Text(if (salvando) "Salvando..." else "Salvar", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { editando = false }) {
                    Text("Cancelar", color = BatTextSecondary)
                }
            }
        )
    }
}
