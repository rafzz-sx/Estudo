package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Tela 100% Nativa de Revisões Espaçadas (SRS).
 * Revisa automaticamente questões erradas nos intervalos ideais de retenção (1, 3, 7, 15, 30 dias).
 */
@Composable
fun RevisoesScreen(
    api: BatCavernaApi,
    onXpChanged: (Int, Int?) -> Unit,
    onVencidasChanged: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var dados by remember { mutableStateOf<RevisoesData?>(null) }
    var incluirFuturas by remember { mutableStateOf(false) }
    var carregando by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf<String?>(null) }

    var selecionadas by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var chutes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var resultados by remember { mutableStateOf<Map<String, ResponderResult>>(emptyMap()) }
    var respondendoId by remember { mutableStateOf<String?>(null) }
    var removidasIds by remember { mutableStateOf<Set<String>>(emptySet()) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    fun carregar() {
        scope.launch {
            carregando = true
            erro = null
            try {
                val res = api.getRevisoes(limite = 25, futuras = if (incluirFuturas) "1" else null)
                val body = res.body()
                if (res.isSuccessful && body?.success == true && body.data != null) {
                    dados = body.data
                    onVencidasChanged(body.data.vencidas)
                } else {
                    erro = body?.error ?: "Não foi possível carregar sua fila de revisões."
                }
            } catch (_: Exception) {
                erro = "Sem conexão para carregar as revisões."
            } finally {
                carregando = false
            }
        }
    }

    LaunchedEffect(incluirFuturas) { carregar() }

    val itensVisiveis = (dados?.itens.orEmpty()).filterNot { it.id in removidasIds }

    Box(modifier = Modifier.fillMaxSize().background(BatBg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("REPETIÇÃO ESPAÇADA (SRS)", style = MaterialTheme.typography.labelSmall, color = BatBlue)
                        Text("Revisões Inteligentes", style = MaterialTheme.typography.headlineMedium)
                    }
                    IconButton(onClick = { carregar() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Atualizar", tint = BatGold)
                    }
                }
            }

            // Contadores SRS
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBadge("Para Hoje", "${dados?.vencidas ?: 0}", BatGold, Modifier.weight(1f))
                    StatBadge("Agenda", "${dados?.agendadas_futuras ?: 0}", BatBlue, Modifier.weight(1f))
                    StatBadge("Dominadas", "${dados?.aprendidas ?: 0}", BatGreen, Modifier.weight(1f))
                }
            }

            item {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !incluirFuturas,
                        onClick = { incluirFuturas = false },
                        label = { Text("Vencidas Hoje", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatGold,
                            selectedLabelColor = BatBg,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                    FilterChip(
                        selected = incluirFuturas,
                        onClick = { incluirFuturas = true },
                        label = { Text("Ver Agenda Completa", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatBlue,
                            selectedLabelColor = BatBg,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                }
            }

            if (erro != null) {
                item {
                    BatSurfaceCard(borderColor = BatRed.copy(alpha = 0.5f), containerColor = BatRedSoft) {
                        Text(erro!!, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                    }
                }
            }

            if (carregando && dados == null) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BatGold)
                    }
                }
            } else if (!carregando && itensVisiveis.isEmpty()) {
                item {
                    BatSurfaceCard(borderColor = BatGreen.copy(alpha = 0.4f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Icon(
                                Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = BatGreen,
                                modifier = Modifier.size(32.dp)
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "Fila de revisões zerada!",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = BatGreen
                                )
                                Text(
                                    text = "Excelente disciplina. Sempre que errar uma questão no treino ou simulado, ela entra automaticamente aqui.",
                                    fontSize = 13.sp,
                                    color = BatTextSecondary
                                )
                            }
                        }
                    }
                }
            }

            items(itensVisiveis, key = { it.id }) { q ->
                val revMeta = q.revisao
                val sel = selecionadas[q.id]
                val res = resultados[q.id]
                val chutou = chutes.contains(q.id)

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    // Faixa de status da revisão SRS
                    if (revMeta != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = if (revMeta.vencida) BatAmberSoft else BatBlueSoft
                            ) {
                                Text(
                                    text = if (revMeta.vencida) {
                                        "Etapa ${revMeta.etapa + 1} • Errou ${revMeta.total_erros}x • Revisar hoje"
                                    } else {
                                        "Agendada p/ ${revMeta.agendada_para ?: "em breve"}"
                                    },
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (revMeta.vencida) BatAmber else BatBlue,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }

                            TextButton(
                                onClick = {
                                    scope.launch {
                                        try {
                                            val del = api.removerDaRevisao(q.id)
                                            if (del.isSuccessful) {
                                                removidasIds = removidasIds + q.id
                                                toastMsg = "Questão marcada como dominada!"
                                                val novasVencidas = ((dados?.vencidas ?: 1) - 1).coerceAtLeast(0)
                                                onVencidasChanged(novasVencidas)
                                            }
                                        } catch (_: Exception) {
                                            toastMsg = "Falha ao atualizar revisão."
                                        }
                                    }
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.DoneAll, contentDescription = null, tint = BatGreen, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Já domino", color = BatGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    QuestaoCardNativo(
                        questao = q,
                        selecionada = sel,
                        chutou = chutou,
                        resultado = res,
                        enviando = respondendoId == q.id,
                        onSelecionar = { letra -> if (res == null) selecionadas = selecionadas + (q.id to letra) },
                        onToggleChute = { if (res == null) chutes = if (chutou) chutes - q.id else chutes + q.id },
                        onResponder = {
                            val letra = sel ?: return@QuestaoCardNativo
                            respondendoId = q.id
                            scope.launch {
                                try {
                                    val r = api.responderQuestao(
                                        q.id,
                                        ResponderRequest(resposta_dada = letra, tempo_gasto_segundos = 30, chutou = chutou)
                                    )
                                    val rBody = r.body()
                                    if (r.isSuccessful && rBody?.success == true && rBody.data != null) {
                                        val data = rBody.data
                                        resultados = resultados + (q.id to data)
                                        vibrarTatil(context, data.correta)
                                        onXpChanged(data.xp_total, data.nivel?.nivel)
                                        if (data.correta) {
                                            val novasVencidas = ((dados?.vencidas ?: 1) - 1).coerceAtLeast(0)
                                            onVencidasChanged(novasVencidas)
                                        }
                                        toastMsg = if (data.correta) {
                                            "Revisão concluída! +${data.xp_ganho} XP"
                                        } else {
                                            "Gabarito: ${data.resposta_correta} • Voltará amanhã para reforço"
                                        }
                                    }
                                } catch (_: Exception) {
                                    toastMsg = "Falha de rede ao responder revisão."
                                } finally {
                                    respondendoId = null
                                }
                            }
                        }
                    )
                }
            }
        }

        if (toastMsg != null) {
            LaunchedEffect(toastMsg) {
                kotlinx.coroutines.delay(3000)
                toastMsg = null
            }
            Surface(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 96.dp, start = 16.dp, end = 16.dp),
                shape = RoundedCornerShape(14.dp),
                color = BatCardElevated,
                border = BorderStroke(1.dp, BatGold)
            ) {
                Text(
                    text = toastMsg!!,
                    color = BatText,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }
    }
}
