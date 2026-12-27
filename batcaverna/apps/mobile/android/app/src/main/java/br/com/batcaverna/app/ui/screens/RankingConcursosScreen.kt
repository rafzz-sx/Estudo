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
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.BatSurfaceCard
import br.com.batcaverna.app.ui.components.MiniPerfilModal
import br.com.batcaverna.app.ui.components.formatarTempoEstudo
import br.com.batcaverna.app.ui.components.rememberBatImageModel
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage
import kotlinx.coroutines.launch

private val CONCURSOS_RANKING_CHIPS = listOf(
    "geral" to "Geral",
    "ESPCEX" to "EsPCEx",
    "ESA" to "ESA",
    "EEAR" to "EEAR",
    "EAM" to "EAM",
    "CN" to "CN",
    "EPCAR" to "EPCAR",
    "EFOMM" to "EFOMM",
    "IME" to "IME",
    "ENEM" to "ENEM"
)

@Composable
fun RankingConcursosScreen(
    api: BatCavernaApi,
    currentUserId: String = "",
    abaInicial: String = "ranking",
    onTreinarConcurso: (String) -> Unit,
    onSimuladoConcurso: (String) -> Unit = onTreinarConcurso,
    onBizusConcurso: (String) -> Unit = onTreinarConcurso,
    onAbrirEditalWeb: (String, String) -> Unit = { _, _ -> },
    onConversarAmigo: (String) -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var aba by remember { mutableStateOf(abaInicial) }
    var tipoRanking by remember { mutableStateOf("tempo_estudo") }
    var periodoRanking by remember { mutableStateOf("geral") }
    var concursoRanking by remember { mutableStateOf("geral") }

    var ranking by remember { mutableStateOf<List<RankingEntry>>(emptyList()) }
    var concursos by remember { mutableStateOf<List<ConcursoItem>>(emptyList()) }
    var concursosAlvo by remember { mutableStateOf<Set<String>>(emptySet()) }
    var carregando by remember { mutableStateOf(true) }

    // Mini-Perfil nativo ao clicar em qualquer estudante no Ranking
    var miniPerfilUserId by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(abaInicial) {
        aba = abaInicial
    }

    LaunchedEffect(aba, tipoRanking, periodoRanking, concursoRanking) {
        carregando = true
        try {
            if (aba == "ranking") {
                val res = api.getRanking(
                    tipo = tipoRanking,
                    periodo = periodoRanking,
                    concurso = if (concursoRanking == "geral") null else concursoRanking
                )
                if (res.isSuccessful && res.body()?.data != null) {
                    ranking = res.body()!!.data!!.ranking
                }
            } else {
                val res = api.getConcursos()
                if (res.isSuccessful && res.body()?.data != null) {
                    concursos = res.body()!!.data!!
                }
                val favRes = api.getConcursosFavoritos()
                if (favRes.isSuccessful && favRes.body()?.data != null) {
                    concursosAlvo = favRes.body()!!.data!!.map { it.uppercase() }.toSet()
                }
            }
        } catch (_: Exception) {
        } finally {
            carregando = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(BatBg)) {
        // Seletor Ranking / 9 Concursos
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BatCard,
            border = BorderStroke(1.dp, BatBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                listOf("ranking" to "Ranking", "concursos" to "9 Concursos").forEach { (id, label) ->
                    val ativo = aba == id
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (ativo) BatGold else Color.Transparent)
                            .clickable { aba = id }
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp,
                            color = if (ativo) BatBg else BatTextSecondary
                        )
                    }
                }
            }
        }

        if (aba == "ranking") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    FilterChip(
                        selected = tipoRanking == "tempo_estudo",
                        onClick = { tipoRanking = "tempo_estudo" },
                        label = { Text("Tempo de Estudo", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatGold,
                            selectedLabelColor = BatBg,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                    FilterChip(
                        selected = tipoRanking == "questoes",
                        onClick = { tipoRanking = "questoes" },
                        label = { Text("Questões", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatGold,
                            selectedLabelColor = BatBg,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        periodoRanking = when (periodoRanking) {
                            "geral" -> "mensal"
                            "mensal" -> "semanal"
                            else -> "geral"
                        }
                    }) {
                        Text(
                            text = periodoRanking.replaceFirstChar { it.uppercase() },
                            color = BatBlue,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
                }

                LazyRow(
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(CONCURSOS_RANKING_CHIPS) { (id, label) ->
                        FilterChip(
                            selected = concursoRanking == id,
                            onClick = { concursoRanking = id },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BatBlue,
                                selectedLabelColor = BatBg,
                                containerColor = BatBgSecondary,
                                labelColor = BatTextSecondary
                            )
                        )
                    }
                }

                Text(
                    text = "Toque em qualquer estudante para abrir o Mini-Perfil",
                    fontSize = 11.sp,
                    color = BatTextMuted,
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 2.dp)
                )
            }
        }

        if (carregando) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BatGold)
            }
        } else if (aba == "ranking") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ranking.isEmpty()) {
                    item {
                        BatSurfaceCard {
                            Text("Ainda não há estudantes pontuando neste recorte.", color = BatTextSecondary)
                        }
                    }
                }
                items(ranking, key = { it.user_id }) { item ->
                    val ehVoce = currentUserId.isNotBlank() && item.user_id == currentUserId
                    val medalha = when (item.posicao) {
                        1 -> "🥇"
                        2 -> "🥈"
                        3 -> "🥉"
                        else -> "#${item.posicao}"
                    }
                    val borda = when {
                        ehVoce -> BatGold
                        item.posicao == 1 -> BatGold
                        item.posicao == 2 -> Color(0xFFC0C0C0)
                        item.posicao == 3 -> Color(0xFFCD7F32)
                        else -> BatBorder
                    }
                    val avatarModel = rememberBatImageModel(item.avatar_url)

                    BatSurfaceCard(
                        borderColor = borda,
                        containerColor = if (ehVoce) Color(0xFF1D1A12) else BatCard,
                        onClick = { miniPerfilUserId = item.user_id }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(CircleShape)
                                    .background(BatBgSecondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    medalha,
                                    fontWeight = FontWeight.Black,
                                    fontSize = if (item.posicao <= 3) 18.sp else 12.sp,
                                    color = BatGold
                                )
                            }

                            // Foto real do estudante (suporta base64 e HTTPS!)
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .clip(CircleShape)
                                    .background(BatGoldSoft),
                                contentAlignment = Alignment.Center
                            ) {
                                if (avatarModel != null) {
                                    AsyncImage(
                                        model = avatarModel,
                                        contentDescription = item.apelido,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize().clip(CircleShape)
                                    )
                                } else {
                                    Text(
                                        text = item.apelido.take(1).uppercase(),
                                        fontWeight = FontWeight.Black,
                                        color = BatGold
                                    )
                                }
                            }

                            Column(modifier = Modifier.weight(1f)) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = item.apelido,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                        color = BatText,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (ehVoce) {
                                        Surface(shape = RoundedCornerShape(6.dp), color = BatGold) {
                                            Text(
                                                text = "Você",
                                                fontSize = 9.sp,
                                                fontWeight = FontWeight.Black,
                                                color = BatBg,
                                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp)
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = "Nv.${item.nivel_atual} • ${item.titulo_nivel}",
                                    fontSize = 12.sp,
                                    color = BatTextMuted
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = if (tipoRanking == "questoes") "${item.valor} Q" else formatarTempoEstudo(item.valor),
                                    fontWeight = FontWeight.Black,
                                    fontSize = 15.sp,
                                    color = BatGold
                                )
                                if (tipoRanking == "questoes" && item.percentual_acerto > 0) {
                                    Text("${item.percentual_acerto.toInt()}% acerto", fontSize = 11.sp, color = BatGreen)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 108.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(concursos, key = { it.id }) { c ->
                    val temQuestoes = c.total_questoes > 0
                    val ehAlvo = concursosAlvo.contains(c.sigla.uppercase())
                    val coverSlug = c.sigla.lowercase().trim()
                    val coverModel = rememberBatImageModel(
                        c.imagem_fundo_url?.takeIf { it.isNotBlank() }
                            ?: "https://estudo-tan.vercel.app/images/concursos/$coverSlug.jpg"
                    )

                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = BatCard,
                        border = BorderStroke(
                            1.dp,
                            when {
                                ehAlvo -> BatGold
                                temQuestoes -> BatGold.copy(alpha = 0.3f)
                                else -> BatBorder
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(128.dp)
                                    .background(BatBgSecondary)
                            ) {
                                if (coverModel != null) {
                                    AsyncImage(
                                        model = coverModel,
                                        contentDescription = c.sigla,
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .background(
                                            Brush.verticalGradient(
                                                colors = listOf(
                                                    Color(0x440B0B0F),
                                                    Color(0xDD16161E)
                                                )
                                            )
                                        )
                                )

                                Row(
                                    modifier = Modifier
                                        .align(Alignment.TopStart)
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (!c.forca.isNullOrBlank()) {
                                            Surface(shape = RoundedCornerShape(8.dp), color = Color(0xBB0B0B0F)) {
                                                Text(
                                                    text = c.forca.uppercase(),
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = BatTextSecondary,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                        if (ehAlvo) {
                                            Surface(shape = RoundedCornerShape(8.dp), color = BatGold) {
                                                Text(
                                                    text = "⭐ SEU ALVO",
                                                    fontSize = 10.sp,
                                                    fontWeight = FontWeight.Black,
                                                    color = BatBg,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                                )
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(10.dp),
                                        color = if (temQuestoes) Color(0xDD14141E) else Color(0xCC1E1E28),
                                        border = BorderStroke(1.dp, if (temQuestoes) BatGold.copy(alpha = 0.5f) else BatBorder)
                                    ) {
                                        Text(
                                            text = if (temQuestoes) "${c.total_questoes} questões" else "Em breve",
                                            fontWeight = FontWeight.Black,
                                            fontSize = 11.sp,
                                            color = if (temQuestoes) BatGold else BatTextSecondary,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        )
                                    }
                                }

                                Column(
                                    modifier = Modifier
                                        .align(Alignment.BottomStart)
                                        .padding(12.dp)
                                ) {
                                    Text(
                                        text = "${c.emoji ?: "🎯"} ${c.sigla}",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 20.sp,
                                        color = Color.White
                                    )
                                    Text(
                                        text = c.nome,
                                        fontSize = 12.sp,
                                        color = BatTextSecondary,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = { onTreinarConcurso(c.sigla) },
                                    enabled = temQuestoes,
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Questões", fontWeight = FontWeight.Black, fontSize = 12.sp, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { onSimuladoConcurso(c.sigla) },
                                    enabled = c.total_questoes >= 5,
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BatBorder),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Simulado", color = BatText, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = { onBizusConcurso(c.sigla) },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BatBorder),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(0.85f)
                                ) {
                                    Text("Bizus", color = BatGold, fontWeight = FontWeight.Bold, fontSize = 12.sp, maxLines = 1)
                                }

                                OutlinedButton(
                                    onClick = {
                                        if (!ehAlvo) {
                                            val novaLista = (listOf(c.sigla.uppercase()) + concursosAlvo).distinct()
                                            concursosAlvo = novaLista.toSet()
                                            scope.launch {
                                                try {
                                                    api.putConcursosFavoritos(ConcursosFavoritosRequest(novaLista))
                                                } catch (_: Exception) {}
                                            }
                                        } else {
                                            onAbrirEditalWeb("Guia ${c.sigla}", "/concursos/${c.sigla.lowercase()}")
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, if (ehAlvo) BatBlue.copy(alpha = 0.6f) else BatGold.copy(alpha = 0.5f)),
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 8.dp),
                                    modifier = Modifier.weight(0.95f)
                                ) {
                                    Text(
                                        text = if (ehAlvo) "Trilha" else "Alvo",
                                        color = if (ehAlvo) BatBlue else BatGold,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        maxLines = 1
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // Mini-Perfil nativo ao tocar em um estudante
    val alvoId = miniPerfilUserId
    if (alvoId != null) {
        MiniPerfilModal(
            api = api,
            targetUserId = alvoId,
            currentUserId = currentUserId,
            onConversar = onConversarAmigo,
            onDismiss = { miniPerfilUserId = null }
        )
    }
}
