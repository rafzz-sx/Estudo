package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Tela 100% Nativa do Caderno de Erros — Raio-X Diagnóstico, agrupamento por Assunto/Matéria,
 * gabarito comentado, anotações pessoais e marcação como resolvida.
 */
@Composable
fun CadernoErrosScreen(
    api: BatCavernaApi
) {
    val scope = rememberCoroutineScope()

    var dados by remember { mutableStateOf<CadernoErrosData?>(null) }
    var mostrarResolvidas by remember { mutableStateOf(false) }
    var agruparPor by remember { mutableStateOf("assunto") }
    var carregando by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf<String?>(null) }

    var expandidas by remember { mutableStateOf<Set<String>>(emptySet()) }
    var editandoNotaItem by remember { mutableStateOf<CadernoQuestaoItem?>(null) }
    var textoNota by remember { mutableStateOf("") }
    var salvandoNota by remember { mutableStateOf(false) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    fun carregar() {
        scope.launch {
            carregando = true
            erro = null
            try {
                val res = api.getCadernoErros(
                    resolvidas = if (mostrarResolvidas) "1" else "0",
                    agrupar = agruparPor
                )
                val body = res.body()
                if (res.isSuccessful && body?.success == true && body.data != null) {
                    dados = body.data
                } else {
                    erro = body?.error ?: "Erro ao carregar Caderno de Erros."
                }
            } catch (_: Exception) {
                erro = "Sem conexão para carregar o caderno."
            } finally {
                carregando = false
            }
        }
    }

    LaunchedEffect(mostrarResolvidas, agruparPor) { carregar() }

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
                        Text("RAIO-X DIAGNÓSTICO", style = MaterialTheme.typography.labelSmall, color = BatRed)
                        Text("Caderno de Erros", style = MaterialTheme.typography.headlineMedium)
                    }
                    IconButton(onClick = { carregar() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Atualizar", tint = BatGold)
                    }
                }
            }

            // Resumo Raio-X
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StatBadge("Em Aberto", "${dados?.total ?: 0}", BatRed, Modifier.weight(1f))
                    StatBadge("Recuperação", "${dados?.taxa_recuperacao?.toInt() ?: 0}%", BatGreen, Modifier.weight(1f))
                    StatBadge("Reincidentes", "${dados?.diagnostico?.reincidentes ?: 0}", BatAmber, Modifier.weight(1f))
                }
            }

            // Filtros Pendentes/Resolvidas & Agrupamento
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = !mostrarResolvidas,
                        onClick = { mostrarResolvidas = false },
                        label = { Text("Pendentes", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatRed,
                            selectedLabelColor = Color.White,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                    FilterChip(
                        selected = mostrarResolvidas,
                        onClick = { mostrarResolvidas = true },
                        label = { Text("Resolvidas (${dados?.resolvidas ?: 0})", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatGreen,
                            selectedLabelColor = BatBg,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    TextButton(onClick = {
                        agruparPor = if (agruparPor == "assunto") "materia" else "assunto"
                    }) {
                        Text(
                            text = if (agruparPor == "assunto") "Por Assunto" else "Por Matéria",
                            color = BatGold,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp
                        )
                    }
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
            } else if (!carregando && dados?.grupos.isNullOrEmpty()) {
                item {
                    BatSurfaceCard(borderColor = BatGreen.copy(alpha = 0.4f)) {
                        Text(
                            text = if (mostrarResolvidas) "Nenhuma questão marcada como resolvida ainda." else "Caderno limpo! Nenhum erro pendente.",
                            fontWeight = FontWeight.Bold,
                            color = BatText
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = "Questões erradas ou marcadas como Chute Consciente aparecem automaticamente aqui para você revisar com anotações.",
                            fontSize = 13.sp,
                            color = BatTextSecondary
                        )
                    }
                }
            }

            // Grupos de erros
            val grupos = dados?.grupos.orEmpty()
            grupos.forEach { grupo ->
                item(key = "header_${grupo.chave}") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 6.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "${grupo.emoji} ${grupo.chave}",
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 14.sp,
                            color = BatGold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(shape = RoundedCornerShape(8.dp), color = BatRedSoft) {
                            Text(
                                text = "${grupo.questoes.size} erro${if (grupo.questoes.size > 1) "s" else ""}",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold,
                                color = BatRed,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                    }
                }

                items(grupo.questoes, key = { it.id }) { q ->
                    val aberta = expandidas.contains(q.id)
                    BatSurfaceCard(
                        borderColor = if (q.erros >= 2) BatRed.copy(alpha = 0.55f) else BatBorder
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    expandidas = if (aberta) expandidas - q.id else expandidas + q.id
                                },
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                q.concursos?.sigla?.let { sigla ->
                                    Surface(shape = RoundedCornerShape(7.dp), color = BatGoldSoft) {
                                        Text(
                                            text = "$sigla${q.ano?.let { " $it" } ?: ""}",
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.Black,
                                            color = BatGold,
                                            modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(7.dp), color = BatRedSoft) {
                                    Text(
                                        text = if (q.chutou_consciente) "Chute" else "Errou ${q.erros}x",
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = BatRed,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                                    )
                                }
                            }
                            Icon(
                                imageVector = if (aberta) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = null,
                                tint = BatTextSecondary
                            )
                        }

                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = formatarMatematicaNativa(q.enunciado),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = BatText,
                            maxLines = if (aberta) Int.MAX_VALUE else 3,
                            overflow = TextOverflow.Ellipsis
                        )

                        if (aberta) {
                            if (!q.figura_url.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                FiguraQuestaoNativa(q.figura_url, q.figura_descricao)
                            }

                            Spacer(modifier = Modifier.height(10.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                if (!q.resposta_dada.isNullOrBlank()) {
                                    Surface(shape = RoundedCornerShape(8.dp), color = BatRedSoft) {
                                        Text(
                                            text = "Você marcou: ${q.resposta_dada}",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BatRed,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                                Surface(shape = RoundedCornerShape(8.dp), color = BatGreenSoft) {
                                    Text(
                                        text = "Gabarito: ${q.resposta_correta}",
                                        fontSize = 11.sp,
                                        fontWeight = FontWeight.Black,
                                        color = BatGreen,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            if (!q.explicacao.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(shape = RoundedCornerShape(12.dp), color = BatBgSecondary) {
                                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text("RESOLUÇÃO COMENTADA", fontSize = 10.sp, fontWeight = FontWeight.Black, color = BatGold)
                                        Text(
                                            text = formatarMatematicaNativa(q.explicacao),
                                            fontSize = 13.sp,
                                            lineHeight = 19.sp,
                                            color = BatTextSecondary
                                        )
                                    }
                                }
                            }

                            if (!q.anotacao.isNullOrBlank()) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = BatGoldSoft,
                                    border = BorderStroke(1.dp, BatGold.copy(alpha = 0.35f))
                                ) {
                                    Column(modifier = Modifier.fillMaxWidth().padding(10.dp)) {
                                        Text("MINHA ANOTAÇÃO", fontSize = 10.sp, fontWeight = FontWeight.Black, color = BatGold)
                                        Spacer(modifier = Modifier.height(2.dp))
                                        Text(q.anotacao, fontSize = 13.sp, color = BatText)
                                    }
                                }
                            }

                            Spacer(modifier = Modifier.height(12.dp))
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        editandoNotaItem = q
                                        textoNota = q.anotacao ?: ""
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    border = BorderStroke(1.dp, BatGold),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.EditNote, contentDescription = null, tint = BatGold, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Anotar", color = BatGold, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                                }

                                Button(
                                    onClick = {
                                        scope.launch {
                                            try {
                                                val res = api.patchCadernoErros(
                                                    PatchCadernoRequest(questao_id = q.id, resolvida = !q.resolvida)
                                                )
                                                if (res.isSuccessful) {
                                                    toastMsg = if (!q.resolvida) "Marcada como resolvida!" else "Devolvida para pendentes."
                                                    carregar()
                                                }
                                            } catch (_: Exception) {
                                                toastMsg = "Erro ao atualizar questão."
                                            }
                                        }
                                    },
                                    shape = RoundedCornerShape(10.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (q.resolvida) BatCardElevated else BatGreen,
                                        contentColor = if (q.resolvida) BatText else BatBg
                                    ),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text(
                                        if (q.resolvida) "Reabrir" else "Resolvi",
                                        fontWeight = FontWeight.Black,
                                        fontSize = 12.sp
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        if (toastMsg != null) {
            LaunchedEffect(toastMsg) {
                kotlinx.coroutines.delay(2800)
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

    val alvoNota = editandoNotaItem
    if (alvoNota != null) {
        AlertDialog(
            onDismissRequest = { editandoNotaItem = null },
            containerColor = BatCard,
            title = { Text("Anotação do Erro", color = BatText, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = textoNota,
                    onValueChange = { textoNota = it.take(1000) },
                    label = { Text("O que você errou e como evitar na prova?") },
                    minLines = 3,
                    maxLines = 6,
                    colors = batTextFieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        salvandoNota = true
                        scope.launch {
                            try {
                                val res = api.patchCadernoErros(
                                    PatchCadernoRequest(questao_id = alvoNota.id, anotacao = textoNota.trim())
                                )
                                if (res.isSuccessful) {
                                    toastMsg = "Anotação salva!"
                                    editandoNotaItem = null
                                    carregar()
                                }
                            } catch (_: Exception) {
                                toastMsg = "Erro ao salvar anotação."
                            } finally {
                                salvandoNota = false
                            }
                        }
                    },
                    enabled = !salvandoNota,
                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg)
                ) {
                    Text(if (salvandoNota) "Salvando..." else "Salvar", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { editandoNotaItem = null }) {
                    Text("Cancelar", color = BatTextSecondary)
                }
            }
        )
    }
}
