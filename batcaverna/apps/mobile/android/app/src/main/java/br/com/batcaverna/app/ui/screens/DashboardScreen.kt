package br.com.batcaverna.app.ui.screens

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
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.BatSurfaceCard
import br.com.batcaverna.app.ui.components.StatBadge
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

@Composable
fun DashboardScreen(
    api: BatCavernaApi,
    user: UserProfile,
    onUserUpdated: (UserProfile) -> Unit,
    onGoQuestoes: (String?) -> Unit,
    onGoSimulado: (String?) -> Unit,
    onGoConcursos: () -> Unit,
    onOpenWebModule: (String, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var painel by remember { mutableStateOf<PainelData?>(null) }
    var concursos by remember { mutableStateOf<List<ConcursoItem>>(emptyList()) }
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

                val meRes = meDef.await()
                if (meRes.isSuccessful && meRes.body()?.data != null) {
                    onUserUpdated(meRes.body()!!.data!!)
                }

                val pRes = painelDef.await()
                if (pRes.isSuccessful && pRes.body()?.data != null) {
                    painel = pRes.body()!!.data
                    if (concursoFoco == null) {
                        concursoFoco = painel?.concurso?.sigla
                    }
                }

                val cRes = concDef.await()
                if (cRes.isSuccessful && cRes.body()?.data != null) {
                    concursos = cRes.body()!!.data!!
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

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(BatBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // ─── Hero do Soldado ─────────────────────────────────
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
                                text = "CENTRAL DE OPERAÇÕES 🦇",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                letterSpacing = 1.1.sp,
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
                        modifier = Modifier.weight(1f)
                    )
                    StatBadge(
                        label = "Erros Abertos",
                        value = "${painel?.erros_abertos ?: 0}",
                        accent = BatRed,
                        modifier = Modifier.weight(1f)
                    )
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
                            acao.href.startsWith("/concursos") && acao.href == "/concursos" -> onGoConcursos()
                            else -> onOpenWebModule(acao.titulo, acao.href)
                        }
                    }
                ) {
                    Row(
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(text = acao.emoji.ifBlank { "⚡" }, fontSize = 24.sp)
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
                        text = "🎯 RADAR DE FRAQUEZAS (${painel?.concurso?.sigla ?: ""})",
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

        // ─── Atalhos Rápidos (Nativos + Módulos Extras) ──────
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
                    ArsenalButton("⚔️", "Questões", "Treinar agora", Modifier.weight(1f)) {
                        onGoQuestoes(concursoFoco)
                    }
                    ArsenalButton("⏱️", "Simulado", "Prova real", Modifier.weight(1f)) {
                        onGoSimulado(concursoFoco)
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArsenalButton("📓", "Caderno", "Seus erros", Modifier.weight(1f)) {
                        onOpenWebModule("Caderno de Erros", "/caderno")
                    }
                    ArsenalButton("💬", "Chat Squad", "Amigos e grupos", Modifier.weight(1f)) {
                        onOpenWebModule("Chat & Squad", "/chat")
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ArsenalButton("✍️", "Redação", "Temas & Matriz", Modifier.weight(1f)) {
                        onOpenWebModule("Redação", "/redacao")
                    }
                    ArsenalButton("🎵", "Música", "Foco & Lo-Fi", Modifier.weight(1f)) {
                        onOpenWebModule("Player de Música", "/musica")
                    }
                }
            }
        }
    }
}

@Composable
private fun ArsenalButton(
    emoji: String,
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
            modifier = Modifier.padding(14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(text = emoji, fontSize = 22.sp)
            Column {
                Text(text = titulo, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = BatText)
                Text(text = sub, fontSize = 11.sp, color = BatTextMuted)
            }
        }
    }
}
