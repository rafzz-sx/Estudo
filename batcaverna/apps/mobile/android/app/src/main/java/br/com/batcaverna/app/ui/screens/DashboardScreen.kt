package br.com.batcaverna.app.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    api: BatCavernaApi,
    user: UserProfile,
    studyActive: Boolean,
    studySeconds: Long,
    studyMultiplicador: Double,
    sincroniaAtiva: Boolean,
    onToggleStudy: () -> Unit,
    onStartStudy: () -> Unit,
    onUserUpdated: (UserProfile) -> Unit,
    onRevisoesCountUpdated: (Int) -> Unit,
    onGoQuestoes: (String?) -> Unit,
    onGoSimulado: (String?) -> Unit,
    onGoRevisoes: () -> Unit,
    onGoCaderno: () -> Unit,
    onGoBizus: (String?) -> Unit,
    onGoConcursos: () -> Unit,
    onOpenWebModule: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var painel by remember { mutableStateOf<PainelData?>(null) }
    var concursos by remember { mutableStateOf<List<ConcursoItem>>(emptyList()) }
    var amigosRadar by remember { mutableStateOf<AmigosEstudandoData?>(null) }
    var concursoFoco by remember { mutableStateOf<String?>(null) }
    var carregando by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf<String?>(null) }

    fun carregar(siglaAlvo: String? = concursoFoco) {
        scope.launch {
            carregando = true
            erro = null
            try {
                val meDef = async { api.getMe() }
                val painelDef = async { api.getPainel(siglaAlvo) }
                val concDef = async { api.getConcursos() }
                val amigosDef = async { api.getAmigosEstudando() }

                val meRes = meDef.await()
                if (meRes.isSuccessful && meRes.body()?.data != null) {
                    onUserUpdated(meRes.body()!!.data!!)
                }

                val pRes = painelDef.await()
                if (pRes.isSuccessful && pRes.body()?.data != null) {
                    val pData = pRes.body()!!.data!!
                    painel = pData
                    onRevisoesCountUpdated(pData.revisoes_hoje)
                    if (concursoFoco == null) {
                        concursoFoco = pData.concurso?.sigla
                    }
                }

                val cRes = concDef.await()
                if (cRes.isSuccessful && cRes.body()?.data != null) {
                    concursos = cRes.body()!!.data!!
                }

                val aRes = amigosDef.await()
                if (aRes.isSuccessful && aRes.body()?.data != null) {
                    amigosRadar = aRes.body()!!.data
                }
            } catch (_: Exception) {
                erro = "Não foi possível sincronizar o painel. Verifique sua internet."
            } finally {
                carregando = false
            }
        }
    }

    LaunchedEffect(Unit) { carregar() }

    val nivelInfo = user.nivel_info
    val progressoXp = ((nivelInfo?.progresso ?: 0.0) / 100.0).toFloat().coerceIn(0f, 1f)

    val pulse = rememberInfiniteTransition(label = "radar_pulse")
    val liveAlpha by pulse.animateFloat(
        initialValue = 0.35f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(800), RepeatMode.Reverse),
        label = "live_dot"
    )

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BatBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ─── Hero do Estudante ───────────────────────────────
        item {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = BatCard,
                border = BorderStroke(1.dp, BatGold.copy(alpha = 0.28f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF1A1812), BatCard)
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "CENTRAL DE OPERAÇÕES",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                                letterSpacing = 1.4.sp,
                                color = BatGold
                            )
                            Text(
                                text = "Olá, ${user.apelido.ifBlank { user.nome.substringBefore(" ") }}",
                                style = MaterialTheme.typography.headlineMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Nível ${nivelInfo?.nivel ?: user.nivel_atual} • ${nivelInfo?.titulo ?: "Recruta"}",
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = BatTextSecondary
                            )
                        }

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = Color(0x28F59E0B),
                                border = BorderStroke(1.dp, BatAmber.copy(alpha = 0.5f))
                            ) {
                                Text(
                                    text = "🔥 ${user.streak_dias}d",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 13.sp,
                                    color = BatAmber,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                            IconButton(
                                onClick = { carregar() },
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(BatCardElevated)
                            ) {
                                Icon(
                                    Icons.Rounded.Refresh,
                                    contentDescription = "Atualizar",
                                    tint = BatGold,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }

                    // Barra de XP
                    Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${user.xp_total} XP total",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BatGold
                            )
                            Text(
                                text = "${(progressoXp * 100).toInt()}% p/ próximo nível",
                                fontSize = 11.sp,
                                color = BatTextMuted
                            )
                        }
                        LinearProgressIndicator(
                            progress = { progressoXp },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(99.dp)),
                            color = BatGold,
                            trackColor = BatBgSecondary
                        )
                    }
                }
            }
        }

        // ─── Sessão de Estudo Ao Vivo (Sincronizada com a Web + Notificação p/ Amigos) ─
        item {
            BatSurfaceCard(
                borderColor = if (studyActive) {
                    if (sincroniaAtiva) BatGold.copy(alpha = 0.65f) else BatGreen.copy(alpha = 0.55f)
                } else BatBorder,
                containerColor = if (studyActive) Color(0xFF141B16) else BatCard
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .alpha(if (studyActive) liveAlpha else 0.45f)
                                    .clip(CircleShape)
                                    .background(if (studyActive) BatGreen else BatTextMuted)
                            )
                            Text(
                                text = if (studyActive) {
                                    if (sincroniaAtiva) "EM COMBATE • SINCRONIA +20% XP" else "SESSÃO DE ESTUDO ATIVA"
                                } else "CRONÔMETRO DE ESTUDO",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                letterSpacing = 0.8.sp,
                                color = if (studyActive) {
                                    if (sincroniaAtiva) BatGold else BatGreen
                                } else BatTextMuted
                            )
                        }

                        if (studyActive) {
                            Text(
                                text = "${formatarCronometro(studySeconds)}  •  ${"%.1f".format(studyMultiplicador)}x XP",
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Black,
                                color = BatText
                            )
                        } else {
                            Text(
                                text = "Ative para registrar horas, ganhar XP e avisar seu esquadrão",
                                fontSize = 12.sp,
                                color = BatTextSecondary
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(10.dp))

                    Button(
                        onClick = onToggleStudy,
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (studyActive) BatRedSoft else BatGold,
                            contentColor = if (studyActive) BatRed else BatBg
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Icon(
                            imageVector = if (studyActive) Icons.Rounded.Stop else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (studyActive) "Parar" else "Iniciar",
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp
                        )
                    }
                }
            }
        }

        // ─── Radar: Amigos Estudando Ao Vivo ─────────────────
        val amigosOnline = amigosRadar?.amigos.orEmpty()
        if (amigosOnline.isNotEmpty()) {
            item {
                BatSurfaceCard(borderColor = BatGreen.copy(alpha = 0.45f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .alpha(liveAlpha)
                                    .clip(CircleShape)
                                    .background(BatGreen)
                            )
                            Text(
                                text = "ESQUADRÃO ESTUDANDO AGORA (${amigosOnline.size})",
                                style = MaterialTheme.typography.labelSmall,
                                color = BatGreen
                            )
                        }
                        if (!studyActive) {
                            TextButton(
                                onClick = onStartStudy,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Text("Entrar (+20% XP)", color = BatGold, fontSize = 11.sp, fontWeight = FontWeight.Black)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(amigosOnline, key = { it.id }) { amigo ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = BatBgSecondary,
                                border = BorderStroke(1.dp, BatBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(34.dp)
                                            .clip(CircleShape)
                                            .background(BatGoldSoft),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (!amigo.avatar_url.isNullOrBlank() && amigo.avatar_url.startsWith("https://")) {
                                            AsyncImage(
                                                model = amigo.avatar_url,
                                                contentDescription = amigo.apelido,
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize().clip(CircleShape)
                                            )
                                        } else {
                                            Text(
                                                text = amigo.apelido.take(1).uppercase(),
                                                fontWeight = FontWeight.Black,
                                                color = BatGold
                                            )
                                        }
                                    }
                                    Column {
                                        Text(
                                            text = amigo.apelido,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 13.sp,
                                            color = BatText,
                                            maxLines = 1
                                        )
                                        Text(
                                            text = "${amigo.concurso ?: "Foco"} • ${amigo.minutos_estudo} min",
                                            fontSize = 11.sp,
                                            color = BatGreen
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // ─── Seletor Rápido de Concurso Foco ─────────────────
        if (concursos.isNotEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "CONCURSO EM FOCO",
                        style = MaterialTheme.typography.labelSmall,
                        color = BatTextMuted
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(concursos) { c ->
                            val selecionado = c.sigla.equals(concursoFoco, ignoreCase = true)
                            FilterChip(
                                selected = selecionado,
                                onClick = {
                                    concursoFoco = c.sigla
                                    carregar(c.sigla)
                                },
                                label = {
                                    Text(
                                        text = "${c.emoji ?: "🎯"} ${c.sigla}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BatGold,
                                    selectedLabelColor = BatBg,
                                    containerColor = BatCard,
                                    labelColor = BatTextSecondary
                                )
                            )
                        }
                    }
                }
            }
        }

        // ─── Métricas Principais ─────────────────────────────
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBadge(
                        label = "Questões",
                        value = "${user.totalQuestoesEfetivo}",
                        accent = BatGold,
                        modifier = Modifier.weight(1f)
                    )
                    StatBadge(
                        label = "Precisão",
                        value = "${user.taxaAcertoEfetiva.toInt()}%",
                        accent = BatGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBadge(
                        label = "Revisões Hoje",
                        value = "${painel?.revisoes_hoje ?: 0}",
                        accent = BatBlue,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onGoRevisoes)
                    )
                    StatBadge(
                        label = "Erros Abertos",
                        value = "${painel?.erros_abertos ?: 0}",
                        accent = BatRed,
                        modifier = Modifier
                            .weight(1f)
                            .clickable(onClick = onGoCaderno)
                    )
                }
            }
        }

        // ─── Projeção de Nota (se disponível) ────────────────
        val projecao = painel?.projecao
        if (projecao?.disponivel == true && projecao.nota_projetada != null) {
            item {
                BatSurfaceCard(borderColor = BatBlue.copy(alpha = 0.45f)) {
                    Text(
                        text = "PROJEÇÃO DE DESEMPENHO (${painel?.concurso?.sigla ?: ""})",
                        style = MaterialTheme.typography.labelSmall,
                        color = BatBlue
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text(
                            text = "${"%.1f".format(projecao.nota_projetada)} ${projecao.escala ?: "%"}",
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = BatGold
                        )
                        projecao.nota_corte?.let { corte ->
                            Text(
                                text = "Corte ref.: ${"%.1f".format(corte)}",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BatTextSecondary
                            )
                        }
                    }
                    if (!projecao.mensagem.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(projecao.mensagem, fontSize = 12.sp, color = BatTextSecondary)
                    }
                }
            }
        }

        if (carregando && painel == null) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CircularProgressIndicator(color = BatGold)
                }
            }
        }

        if (erro != null) {
            item {
                BatSurfaceCard(borderColor = BatRed.copy(alpha = 0.5f), containerColor = BatRedSoft) {
                    Text(text = erro!!, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                }
            }
        }

        // ─── Ações Táticas Recomendadas ──────────────────────
        val acoes = painel?.acoes.orEmpty()
        if (acoes.isNotEmpty()) {
            item {
                Text(
                    text = "O QUE ESTUDAR AGORA",
                    style = MaterialTheme.typography.labelSmall,
                    color = BatGold
                )
            }
            items(acoes) { acao ->
                val borda = when (acao.urgencia) {
                    "alta" -> BatGold.copy(alpha = 0.55f)
                    "media" -> BatBlue.copy(alpha = 0.4f)
                    else -> BatBorder
                }
                BatSurfaceCard(
                    borderColor = borda,
                    onClick = {
                        when {
                            acao.href.startsWith("/questoes") -> onGoQuestoes(concursoFoco)
                            acao.href.startsWith("/simulado") -> onGoSimulado(concursoFoco)
                            acao.href.startsWith("/revisoes") -> onGoRevisoes()
                            acao.href.startsWith("/caderno") -> onGoCaderno()
                            acao.href.startsWith("/bizus") -> onGoBizus(concursoFoco)
                            acao.href == "/concursos" -> onGoConcursos()
                            else -> onOpenWebModule(acao.titulo, acao.href)
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = acao.emoji.ifBlank { "⚡" }, fontSize = 22.sp)
                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text(
                                text = acao.titulo,
                                style = MaterialTheme.typography.titleMedium,
                                color = BatText
                            )
                            Text(
                                text = acao.descricao,
                                style = MaterialTheme.typography.bodyMedium,
                                color = BatTextSecondary
                            )
                        }
                    }
                }
            }
        }

        // ─── Radar de Pontos Fracos ──────────────────────────
        val fracos = painel?.radar?.fracos.orEmpty()
        if (fracos.isNotEmpty()) {
            item {
                BatSurfaceCard {
                    Text(
                        text = "RADAR DE FRAQUEZAS (${painel?.concurso?.sigla ?: ""})",
                        style = MaterialTheme.typography.labelSmall,
                        color = BatGold
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    fracos.take(4).forEach { r ->
                        val taxa = (r.taxa ?: 0).coerceIn(0, 100)
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = r.assunto,
                                    fontSize = 13.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    color = BatText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = "$taxa% (${r.acertos}/${r.respondidas})",
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (taxa < 50) BatRed else BatAmber
                                )
                            }
                            LinearProgressIndicator(
                                progress = { taxa / 100f },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(6.dp)
                                    .clip(RoundedCornerShape(99.dp)),
                                color = if (taxa < 50) BatRed else BatAmber,
                                trackColor = BatBgSecondary
                            )
                        }
                    }
                }
            }
        }

        // ─── Arsenal Completo ────────────────────────────────
        item {
            Text(
                text = "ARSENAL COMPLETO",
                style = MaterialTheme.typography.labelSmall,
                color = BatTextMuted
            )
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArsenalButton(Icons.Rounded.Replay, BatBlue, "Revisões", "Fila SRS", Modifier.weight(1f), onGoRevisoes)
                    ArsenalButton(Icons.AutoMirrored.Rounded.MenuBook, BatRed, "Caderno", "Seus erros", Modifier.weight(1f), onGoCaderno)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArsenalButton(Icons.Rounded.Bolt, BatGold, "Bizus", "Macetes", Modifier.weight(1f)) {
                        onGoBizus(concursoFoco)
                    }
                    ArsenalButton(Icons.Rounded.Forum, BatGreen, "Chat Squad", "Amigos", Modifier.weight(1f)) {
                        onOpenWebModule("Chat & Squad", "/chat")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArsenalButton(Icons.Rounded.EditNote, BatGold, "Redação", "Multi-banca", Modifier.weight(1f)) {
                        onOpenWebModule("Redação", "/redacao")
                    }
                    ArsenalButton(Icons.Rounded.CalendarMonth, BatPurple, "Cronograma", "Plano semanal", Modifier.weight(1f)) {
                        onOpenWebModule("Cronograma", "/cronograma")
                    }
                }
            }
        }
    }
}

@Composable
private fun ArsenalButton(
    icon: ImageVector,
    accent: Color,
    titulo: String,
    sub: String,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = BatCard,
        border = BorderStroke(1.dp, BatBorder)
    ) {
        Row(
            modifier = Modifier.padding(13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(imageVector = icon, contentDescription = titulo, tint = accent, modifier = Modifier.size(19.dp))
            }
            Column {
                Text(text = titulo, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BatText, maxLines = 1)
                Text(text = sub, fontSize = 11.sp, color = BatTextMuted, maxLines = 1)
            }
        }
    }
}
