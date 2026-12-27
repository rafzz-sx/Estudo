package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.BatSurfaceCard
import br.com.batcaverna.app.ui.components.formatarTempoEstudo
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun RankingConcursosScreen(
    api: BatCavernaApi,
    abaInicial: String = "ranking",
    onTreinarConcurso: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var aba by remember { mutableStateOf(abaInicial) } // "ranking" | "concursos"
    var tipoRanking by remember { mutableStateOf("questoes") }
    var periodoRanking by remember { mutableStateOf("geral") }

    var ranking by remember { mutableStateOf<List<RankingEntry>>(emptyList()) }
    var concursos by remember { mutableStateOf<List<ConcursoItem>>(emptyList()) }
    var carregando by remember { mutableStateOf(true) }

    LaunchedEffect(abaInicial) {
        aba = abaInicial
    }

    LaunchedEffect(aba, tipoRanking, periodoRanking) {
        carregando = true
        try {
            if (aba == "ranking") {
                val res = api.getRanking(tipo = tipoRanking, periodo = periodoRanking)
                if (res.isSuccessful && res.body()?.data != null) {
                    ranking = res.body()!!.data!!.ranking
                }
            } else {
                val res = api.getConcursos()
                if (res.isSuccessful && res.body()?.data != null) {
                    concursos = res.body()!!.data!!
                }
            }
        } catch (_: Exception) {
        } finally {
            carregando = false
        }
    }

    Column(modifier = Modifier.fillMaxSize().background(BatBg)) {
        // Seletor Ranking / Concursos
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = BatCard,
            border = BorderStroke(1.dp, BatBorder),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            Row(modifier = Modifier.padding(4.dp)) {
                listOf("ranking" to "🏆 Ranking", "concursos" to "🎯 9 Concursos").forEach { (id, label) ->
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
            // Filtros do Ranking
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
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
        }

        if (carregando) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = BatGold)
            }
        } else if (aba == "ranking") {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (ranking.isEmpty()) {
                    item {
                        BatSurfaceCard {
                            Text("Ainda não há soldados pontuando neste recorte.", color = BatTextSecondary)
                        }
                    }
                }
                items(ranking, key = { it.user_id }) { item ->
                    val medalha = when (item.posicao) {
                        1 -> "🥇"
                        2 -> "🥈"
                        3 -> "🥉"
                        else -> "#${item.posicao}"
                    }
                    val borda = when (item.posicao) {
                        1 -> BatGold
                        2 -> Color(0xFFC0C0C0)
                        3 -> Color(0xFFCD7F32)
                        else -> BatBorder
                    }
                    BatSurfaceCard(borderColor = borda) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(BatBgSecondary),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(medalha, fontWeight = FontWeight.Black, fontSize = if (item.posicao <= 3) 20.sp else 13.sp, color = BatGold)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.apelido,
                                    fontWeight = FontWeight.Bold,
                                    fontSize = 15.sp,
                                    color = BatText,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(concursos, key = { it.id }) { c ->
                    val temQuestoes = c.total_questoes > 0
                    BatSurfaceCard(
                        borderColor = if (temQuestoes) BatGold.copy(alpha = 0.35f) else BatBorder,
                        onClick = { if (temQuestoes) onTreinarConcurso(c.sigla) }
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(c.emoji ?: "🎯", fontSize = 26.sp)
                                Column {
                                    Text(c.sigla, fontWeight = FontWeight.Black, fontSize = 17.sp, color = BatText)
                                    Text(
                                        c.nome,
                                        fontSize = 12.sp,
                                        color = BatTextSecondary,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = if (temQuestoes) BatGoldSoft else BatBgSecondary
                            ) {
                                Text(
                                    text = if (temQuestoes) "${c.total_questoes} Q" else "Em breve",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = if (temQuestoes) BatGold else BatTextMuted,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
