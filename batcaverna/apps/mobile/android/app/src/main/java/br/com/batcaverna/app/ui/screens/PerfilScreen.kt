package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.BuildConfig
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PerfilScreen(
    api: BatCavernaApi,
    sessionManager: SessionManager,
    user: UserProfile,
    notificationsPermissionGranted: Boolean,
    onRequestNotificationPermission: () -> Unit,
    onUserUpdated: (UserProfile) -> Unit,
    onGoRevisoes: () -> Unit,
    onGoCaderno: () -> Unit,
    onGoBizus: () -> Unit,
    onOpenWebModule: (String, String) -> Unit,
    onLogout: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var perfilCompleto by remember { mutableStateOf(user) }
    var concursosFavoritos by remember { mutableStateOf<List<String>>(emptyList()) }
    var badgesConquistadas by remember { mutableStateOf<List<MinhaBadgeItem>>(emptyList()) }

    var editando by remember { mutableStateOf(false) }
    var nomeEdit by remember { mutableStateOf(user.nome) }
    var apelidoEdit by remember { mutableStateOf(user.apelido) }
    var bioEdit by remember { mutableStateOf(user.bio ?: "") }
    var salvando by remember { mutableStateOf(false) }
    var aviso by remember { mutableStateOf<String?>(null) }

    // Busca perfil completo (?completo=1 inclui banner_url + avatar_url reais), concursos alvo e insígnias
    LaunchedEffect(Unit) {
        try {
            val meDef = async { api.getMe(completo = 1) }
            val favDef = async { api.getConcursosFavoritos() }
            val badDef = async { api.getMinhasBadges() }

            val meRes = meDef.await()
            if (meRes.isSuccessful && meRes.body()?.data != null) {
                val full = meRes.body()!!.data!!
                perfilCompleto = full
                onUserUpdated(full)
            }

            val favRes = favDef.await()
            if (favRes.isSuccessful && favRes.body()?.data != null) {
                concursosFavoritos = favRes.body()!!.data!!
            }

            val badRes = badDef.await()
            if (badRes.isSuccessful && badRes.body()?.data != null) {
                badgesConquistadas = badRes.body()!!.data!!.badges.filter { it.conquistada }
            }
        } catch (_: Exception) {}
    }

    val bannerModel = rememberBatImageModel(perfilCompleto.banner_url)
    val avatarModel = rememberBatImageModel(perfilCompleto.avatar_url)
    val progressoXp = ((perfilCompleto.nivel_info?.progressoPercentual ?: 0.0) / 100.0)
        .toFloat()
        .coerceIn(0f, 1f)

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BatBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Cabeçalho realista com Banner + Avatar (suporta base64 e HTTPS como no site!)
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BatCard,
                border = BorderStroke(1.dp, BatGold.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    // Banner real do usuário
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(136.dp)
                            .background(
                                Brush.horizontalGradient(
                                    listOf(Color(0xFF211B10), Color(0xFF141422))
                                )
                            )
                    ) {
                        if (bannerModel != null) {
                            AsyncImage(
                                model = bannerModel,
                                contentDescription = "Banner do perfil",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.verticalGradient(
                                        listOf(Color(0x22000000), Color(0xCC16161E))
                                    )
                                )
                        )
                        if (perfilCompleto.role == "admin") {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = Color(0xCC1E1B12),
                                border = BorderStroke(1.dp, BatGold.copy(alpha = 0.7f)),
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .padding(12.dp)
                            ) {
                                Text(
                                    text = "ADMIN",
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.Black,
                                    color = BatGold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }

                    // Avatar sobreposto + Botão Editar Perfil / Foto e Banner
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .offset(y = (-34).dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(RoundedCornerShape(20.dp))
                                .background(BatBgSecondary)
                                .border(3.dp, BatCard, RoundedCornerShape(20.dp)),
                            contentAlignment = Alignment.Center
                        ) {
                            if (avatarModel != null) {
                                AsyncImage(
                                    model = avatarModel,
                                    contentDescription = "Avatar",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize().clip(RoundedCornerShape(18.dp))
                                )
                            } else {
                                Text(
                                    text = (perfilCompleto.apelido.firstOrNull() ?: perfilCompleto.nome.firstOrNull() ?: 'B').uppercase(),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 28.sp,
                                    color = BatGold
                                )
                            }
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = { onOpenWebModule("Configurações", "/perfil?tab=config") },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BatBorder),
                                contentPadding = PaddingValues(horizontal = 11.dp, vertical = 6.dp)
                            ) {
                                Text("Foto/Banner", color = BatTextSecondary, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                            OutlinedButton(
                                onClick = {
                                    nomeEdit = perfilCompleto.nome
                                    apelidoEdit = perfilCompleto.apelido
                                    bioEdit = perfilCompleto.bio ?: ""
                                    editando = true
                                },
                                shape = RoundedCornerShape(10.dp),
                                border = BorderStroke(1.dp, BatGold),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                            ) {
                                Text("Editar", color = BatGold, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                            }
                        }
                    }

                    // Dados do perfil
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 16.dp, end = 16.dp, bottom = 16.dp)
                            .offset(y = (-18).dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = perfilCompleto.apelido.ifBlank { perfilCompleto.nome },
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(perfilCompleto.nome, fontSize = 13.sp, color = BatTextSecondary)
                            Text(perfilCompleto.email, fontSize = 11.sp, color = BatTextMuted)
                        }

                        if (!perfilCompleto.bio.isNullOrBlank()) {
                            Text(
                                text = perfilCompleto.bio!!,
                                fontSize = 13.sp,
                                color = BatTextSecondary
                            )
                        }

                        // Barra de Patente e XP
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Nível ${perfilCompleto.nivel_info?.nivel ?: perfilCompleto.nivel_atual} • ${perfilCompleto.nivel_info?.titulo ?: "Recruta"}",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BatGold
                                )
                                Text(
                                    text = "${perfilCompleto.xp_total} XP (${(progressoXp * 100).toInt()}%)",
                                    fontSize = 11.sp,
                                    color = BatTextMuted
                                )
                            }
                            LinearProgressIndicator(
                                progress = { progressoXp },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = BatGold,
                                trackColor = BatBgSecondary
                            )
                        }

                        if (concursosFavoritos.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                concursosFavoritos.forEach { sigla ->
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = BatGoldSoft,
                                        border = BorderStroke(1.dp, BatGold.copy(alpha = 0.35f))
                                    ) {
                                        Text(
                                            text = "🎯 $sigla",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BatGold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }

                        if (badgesConquistadas.isNotEmpty()) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                badgesConquistadas.take(6).forEach { b ->
                                    val cor = runCatching {
                                        Color(android.graphics.Color.parseColor(b.cor_hex ?: "#F5C518"))
                                    }.getOrDefault(BatGold)
                                    Surface(
                                        shape = RoundedCornerShape(8.dp),
                                        color = cor.copy(alpha = 0.14f),
                                        border = BorderStroke(1.dp, cor.copy(alpha = 0.4f))
                                    ) {
                                        Text(
                                            text = "${b.icone ?: "🏅"} ${b.nome}",
                                            fontSize = 10.5.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = cor,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Estatísticas Gerais
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatBadge("Streak Atual", "🔥 ${perfilCompleto.streak_dias}d", BatAmber, Modifier.weight(1f))
                    StatBadge("Maior Combo", "⚡ ${perfilCompleto.maior_combo_pessoal}x", BatGold, Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                    StatBadge("Tempo Estudo", formatarTempoEstudo(perfilCompleto.tempoTotalEfetivo), BatBlue, Modifier.weight(1f))
                    StatBadge("Precisão", "${perfilCompleto.taxaAcertoEfetiva.toInt()}%", BatGreen, Modifier.weight(1f))
                }
            }
        }

        // Status Limpo de Notificações (sem botões técnicos/de teste)
        item {
            BatSurfaceCard(
                borderColor = if (notificationsPermissionGranted) BatGreen.copy(alpha = 0.45f) else BatAmber.copy(alpha = 0.5f),
                containerColor = if (notificationsPermissionGranted) Color(0xFF101C15) else BatCard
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
                            text = if (notificationsPermissionGranted) "Notificações no celular ativas" else "Notificações desativadas",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            color = if (notificationsPermissionGranted) BatGreen else BatText
                        )
                        Text(
                            text = if (notificationsPermissionGranted) {
                                "Você receberá alertas quando amigos começarem a estudar e quando houver novidades importantes."
                            } else {
                                "Ative para receber alertas do seu esquadrão diretamente na barra do celular."
                            },
                            fontSize = 12.sp,
                            color = BatTextSecondary
                        )
                    }
                }
                if (!notificationsPermissionGranted) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = onRequestNotificationPermission,
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Ativar Notificações", fontWeight = FontWeight.Black, fontSize = 12.sp)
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
                    add(Triple("Configurações da Conta", "/perfil?tab=config", "Foto, banner, privacidade e senha"))
                    add(Triple("Suporte / Tickets", "/tickets", "Falar com a equipe"))
                    if (perfilCompleto.role == "admin") {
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
                                val patched = res.body()?.data
                                if (res.isSuccessful && patched != null) {
                                    // Preserva estatísticas completas (nivel_info, tempo, precisão) que o PATCH não devolve
                                    val mesclado = perfilCompleto.copy(
                                        nome = patched.nome.ifBlank { perfilCompleto.nome },
                                        apelido = patched.apelido.ifBlank { perfilCompleto.apelido },
                                        bio = patched.bio
                                    )
                                    perfilCompleto = mesclado
                                    onUserUpdated(mesclado)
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
