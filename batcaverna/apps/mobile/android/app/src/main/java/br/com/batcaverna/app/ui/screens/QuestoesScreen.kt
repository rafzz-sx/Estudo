package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

@Composable
fun QuestoesScreen(
    api: BatCavernaApi,
    concursoInicial: String? = null,
    onXpChanged: (Int, Int?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var filtros by remember { mutableStateOf<FiltrosData?>(null) }
    var concursoSel by remember { mutableStateOf(concursoInicial ?: "todos") }
    var materiaSel by remember { mutableStateOf("todas") }
    var anoSel by remember { mutableStateOf("todos") }
    var dificuldadeSel by remember { mutableStateOf("todas") }
    var busca by remember { mutableStateOf("") }
    var apenasIneditas by remember { mutableStateOf(false) }
    var mostrarFiltrosExtras by remember { mutableStateOf(false) }

    var questoes by remember { mutableStateOf<List<QuestaoItem>>(emptyList()) }
    var paginaAtual by remember { mutableIntStateOf(1) }
    var totalPages by remember { mutableIntStateOf(1) }
    var totalQuestoes by remember { mutableIntStateOf(0) }
    var carregando by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf<String?>(null) }

    var selecionadas by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var chutes by remember { mutableStateOf<Set<String>>(emptySet()) }
    var resultados by remember { mutableStateOf<Map<String, ResponderResult>>(emptyMap()) }
    var respondendoId by remember { mutableStateOf<String?>(null) }
    var toastMsg by remember { mutableStateOf<String?>(null) }

    // Estado do diálogo de Contestar Gabarito
    var contestarQuestaoAlvo by remember { mutableStateOf<QuestaoItem?>(null) }
    var contestarTipo by remember { mutableStateOf("gabarito") }
    var contestarMotivo by remember { mutableStateOf("") }
    var contestarSugestao by remember { mutableStateOf("") }
    var enviandoContestacao by remember { mutableStateOf(false) }

    LaunchedEffect(concursoInicial) {
        if (!concursoInicial.isNullOrBlank()) {
            concursoSel = concursoInicial
            materiaSel = "todas"
            anoSel = "todos"
        }
    }

    fun carregarFiltros(sigla: String) {
        scope.launch {
            try {
                val res = api.getFiltros(concurso = sigla)
                if (res.isSuccessful && res.body()?.data != null) {
                    filtros = res.body()!!.data
                }
            } catch (_: Exception) {}
        }
    }

    fun carregarQuestoes(page: Int, anexar: Boolean = false) {
        scope.launch {
            carregando = true
            erro = null
            try {
                val res = api.getQuestoes(
                    page = page,
                    perPage = 10,
                    concurso = if (concursoSel == "todos") null else concursoSel,
                    materia = if (materiaSel == "todas") null else materiaSel,
                    ano = if (anoSel == "todos") null else anoSel,
                    dificuldade = if (dificuldadeSel == "todas") null else dificuldadeSel,
                    busca = busca.trim().takeIf { it.length >= 3 },
                    naoRespondidas = if (apenasIneditas) "1" else null
                )
                val body = res.body()
                if (res.isSuccessful && body?.success == true && body.data != null) {
                    val novos = body.data.items
                    questoes = if (anexar) questoes + novos else novos
                    paginaAtual = body.data.page
                    totalPages = body.data.total_pages
                    totalQuestoes = body.data.total
                } else {
                    erro = body?.error ?: "Erro ao carregar questões."
                }
            } catch (_: Exception) {
                erro = "Sem conexão com o banco de questões."
            } finally {
                carregando = false
            }
        }
    }

    LaunchedEffect(concursoSel) {
        carregarFiltros(concursoSel)
        carregarQuestoes(1, anexar = false)
    }

    LaunchedEffect(materiaSel, anoSel, dificuldadeSel, apenasIneditas) {
        carregarQuestoes(1, anexar = false)
    }

    Box(modifier = Modifier.fillMaxSize().background(BatBg)) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("BANCO DE QUESTÕES", style = MaterialTheme.typography.labelSmall, color = BatGold)
                            Text(
                                text = "$totalQuestoes questões encontradas",
                                style = MaterialTheme.typography.titleLarge
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            FilterChip(
                                selected = apenasIneditas,
                                onClick = { apenasIneditas = !apenasIneditas },
                                label = { Text("Inéditas", fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BatGold,
                                    selectedLabelColor = BatBg,
                                    containerColor = BatCard,
                                    labelColor = BatTextSecondary
                                )
                            )
                            FilterChip(
                                selected = mostrarFiltrosExtras || anoSel != "todos" || dificuldadeSel != "todas",
                                onClick = { mostrarFiltrosExtras = !mostrarFiltrosExtras },
                                label = {
                                    Icon(
                                        Icons.Rounded.Tune,
                                        contentDescription = "Filtros avançados",
                                        modifier = Modifier.size(16.dp)
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BatBlue,
                                    selectedLabelColor = BatBg,
                                    containerColor = BatCard,
                                    labelColor = BatTextSecondary
                                )
                            )
                        }
                    }

                    OutlinedTextField(
                        value = busca,
                        onValueChange = { busca = it },
                        placeholder = { Text("Buscar no enunciado (mín. 3 letras)...", fontSize = 13.sp) },
                        singleLine = true,
                        leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = BatTextMuted) },
                        trailingIcon = {
                            if (busca.isNotEmpty()) {
                                IconButton(onClick = {
                                    busca = ""
                                    carregarQuestoes(1, false)
                                }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "Limpar", tint = BatTextMuted)
                                }
                            } else {
                                TextButton(onClick = { carregarQuestoes(1, false) }) {
                                    Text("Ir", color = BatGold, fontWeight = FontWeight.Bold)
                                }
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        colors = batTextFieldColors()
                    )

                    // Chips de Concursos
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = concursoSel == "todos",
                                onClick = {
                                    concursoSel = "todos"
                                    materiaSel = "todas"
                                    anoSel = "todos"
                                },
                                label = { Text("Todos", fontWeight = FontWeight.Bold, fontSize = 12.sp) },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = BatGold,
                                    selectedLabelColor = BatBg,
                                    containerColor = BatCard,
                                    labelColor = BatTextSecondary
                                )
                            )
                        }
                        items(filtros?.concursos.orEmpty()) { c ->
                            FilterChip(
                                selected = concursoSel.equals(c.sigla, ignoreCase = true),
                                onClick = {
                                    concursoSel = c.sigla
                                    materiaSel = "todas"
                                    anoSel = "todos"
                                },
                                label = {
                                    Text(
                                        "${c.emoji ?: "🎯"} ${c.sigla} (${c.total_questoes})",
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

                    // Chips de Matérias
                    val materias = filtros?.materias.orEmpty()
                    if (materias.isNotEmpty()) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            item {
                                FilterChip(
                                    selected = materiaSel == "todas",
                                    onClick = { materiaSel = "todas" },
                                    label = { Text("Todas matérias", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BatBlue,
                                        selectedLabelColor = BatBg,
                                        containerColor = BatBgSecondary,
                                        labelColor = BatTextSecondary
                                    )
                                )
                            }
                            items(materias) { m ->
                                FilterChip(
                                    selected = materiaSel.equals(m.nome, ignoreCase = true),
                                    onClick = { materiaSel = m.nome },
                                    label = { Text("${m.icone_emoji ?: "📚"} ${m.nome}", fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BatBlue,
                                        selectedLabelColor = BatBg,
                                        containerColor = BatBgSecondary,
                                        labelColor = BatTextSecondary
                                    )
                                )
                            }
                        }
                    }

                    // Filtros Avançados retráteis (Ano + Dificuldade)
                    if (mostrarFiltrosExtras) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = BatCard,
                            border = BorderStroke(1.dp, BatBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("DIFICULDADE", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    listOf("todas" to "Todas", "facil" to "Fácil", "medio" to "Médio", "dificil" to "Difícil").forEach { (id, label) ->
                                        item {
                                            FilterChip(
                                                selected = dificuldadeSel == id,
                                                onClick = { dificuldadeSel = id },
                                                label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BatGold,
                                                    selectedLabelColor = BatBg,
                                                    containerColor = BatBgSecondary,
                                                    labelColor = BatTextSecondary
                                                )
                                            )
                                        }
                                    }
                                }

                                val anos = filtros?.anos.orEmpty()
                                if (anos.isNotEmpty()) {
                                    Text("ANO DA PROVA", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        item {
                                            FilterChip(
                                                selected = anoSel == "todos",
                                                onClick = { anoSel = "todos" },
                                                label = { Text("Todos", fontSize = 11.sp) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BatBlue,
                                                    selectedLabelColor = BatBg,
                                                    containerColor = BatBgSecondary,
                                                    labelColor = BatTextSecondary
                                                )
                                            )
                                        }
                                        items(anos.take(15)) { ano ->
                                            val anoStr = ano.toString()
                                            FilterChip(
                                                selected = anoSel == anoStr,
                                                onClick = { anoSel = anoStr },
                                                label = { Text(anoStr, fontSize = 11.sp, fontWeight = FontWeight.Bold) },
                                                colors = FilterChipDefaults.filterChipColors(
                                                    selectedContainerColor = BatBlue,
                                                    selectedLabelColor = BatBg,
                                                    containerColor = BatBgSecondary,
                                                    labelColor = BatTextSecondary
                                                )
                                            )
                                        }
                                    }
                                }
                            }
                        }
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

            if (carregando && questoes.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BatGold)
                    }
                }
            } else if (!carregando && questoes.isEmpty()) {
                item {
                    BatSurfaceCard {
                        Text("Nenhuma questão encontrada com esses filtros", fontWeight = FontWeight.Bold, color = BatText)
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            "Tente limpar os filtros acima ou selecionar outro concurso.",
                            fontSize = 13.sp,
                            color = BatTextSecondary
                        )
                    }
                }
            }

            items(questoes, key = { it.id }) { q ->
                val sel = selecionadas[q.id]
                val res = resultados[q.id]
                val chutou = chutes.contains(q.id)

                QuestaoCardNativo(
                    questao = q,
                    selecionada = sel,
                    chutou = chutou,
                    resultado = res,
                    enviando = respondendoId == q.id,
                    onSelecionar = { letra -> if (res == null) selecionadas = selecionadas + (q.id to letra) },
                    onToggleChute = { if (res == null) chutes = if (chutou) chutes - q.id else chutes + q.id },
                    onContestar = {
                        contestarQuestaoAlvo = q
                        contestarTipo = "gabarito"
                        contestarMotivo = ""
                        contestarSugestao = ""
                    },
                    onResponder = {
                        val letra = sel ?: return@QuestaoCardNativo
                        respondendoId = q.id
                        scope.launch {
                            try {
                                val r = api.responderQuestao(
                                    q.id,
                                    ResponderRequest(
                                        resposta_dada = letra,
                                        tempo_gasto_segundos = 35,
                                        chutou = chutou
                                    )
                                )
                                val rBody = r.body()
                                if (r.isSuccessful && rBody?.success == true && rBody.data != null) {
                                    val data = rBody.data
                                    resultados = resultados + (q.id to data)
                                    vibrarTatil(context, data.correta)
                                    onXpChanged(data.xp_total, data.nivel?.nivel)
                                    toastMsg = if (data.correta) {
                                        "Na mosca! +${data.xp_ganho} XP • Combo ${data.novo_combo}x"
                                    } else {
                                        "Gabarito: ${data.resposta_correta} • Enviada para Revisão Espaçada"
                                    }
                                } else {
                                    toastMsg = rBody?.error ?: "Erro ao enviar resposta."
                                }
                            } catch (_: Exception) {
                                toastMsg = "Falha de rede ao registrar resposta."
                            } finally {
                                respondendoId = null
                            }
                        }
                    }
                )
            }

            if (paginaAtual < totalPages) {
                item {
                    OutlinedButton(
                        onClick = { carregarQuestoes(paginaAtual + 1, anexar = true) },
                        enabled = !carregando,
                        shape = RoundedCornerShape(14.dp),
                        border = BorderStroke(1.dp, BatGold),
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        if (carregando) {
                            CircularProgressIndicator(color = BatGold, strokeWidth = 2.dp, modifier = Modifier.size(18.dp))
                        } else {
                            Text(
                                "Carregar mais questões (pág. ${paginaAtual + 1}/$totalPages)",
                                color = BatGold,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        if (toastMsg != null) {
            LaunchedEffect(toastMsg) {
                kotlinx.coroutines.delay(3200)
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

    // Diálogo nativo de Contestar Gabarito
    val alvoCont = contestarQuestaoAlvo
    if (alvoCont != null) {
        AlertDialog(
            onDismissRequest = { contestarQuestaoAlvo = null },
            containerColor = BatCard,
            title = { Text("Contestar Questão", color = BatText, fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "gabarito" to "Gabarito",
                            "enunciado" to "Enunciado",
                            "alternativa" to "Alternativa",
                            "figura" to "Figura"
                        ).forEach { (id, label) ->
                            item {
                                FilterChip(
                                    selected = contestarTipo == id,
                                    onClick = { contestarTipo = id },
                                    label = { Text(label, fontSize = 11.sp) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = BatGold,
                                        selectedLabelColor = BatBg,
                                        containerColor = BatBgSecondary,
                                        labelColor = BatTextSecondary
                                    )
                                )
                            }
                        }
                    }
                    if (contestarTipo == "gabarito") {
                        OutlinedTextField(
                            value = contestarSugestao,
                            onValueChange = { contestarSugestao = it.take(1).uppercase() },
                            label = { Text("Alternativa correta sugerida (A-E)") },
                            singleLine = true,
                            colors = batTextFieldColors()
                        )
                    }
                    OutlinedTextField(
                        value = contestarMotivo,
                        onValueChange = { contestarMotivo = it.take(1000) },
                        label = { Text("Explique o erro (mín. 15 caracteres)") },
                        minLines = 3,
                        maxLines = 5,
                        colors = batTextFieldColors()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (contestarMotivo.trim().length < 15) {
                            toastMsg = "Descreva o motivo com pelo menos 15 caracteres."
                            return@Button
                        }
                        enviandoContestacao = true
                        scope.launch {
                            try {
                                val r = api.contestarQuestao(
                                    alvoCont.id,
                                    ContestarQuestaoRequest(
                                        tipo = contestarTipo,
                                        motivo = contestarMotivo.trim(),
                                        alternativa_sugerida = contestarSugestao.takeIf { it.matches(Regex("^[A-E]$")) }
                                    )
                                )
                                if (r.isSuccessful && r.body()?.success == true) {
                                    toastMsg = "Contestação enviada para revisão!"
                                    contestarQuestaoAlvo = null
                                } else {
                                    toastMsg = r.body()?.error ?: ApiClient.parseError(r.errorBody()?.string(), "Não foi possível contestar.")
                                }
                            } catch (_: Exception) {
                                toastMsg = "Falha de rede ao enviar contestação."
                            } finally {
                                enviandoContestacao = false
                            }
                        }
                    },
                    enabled = !enviandoContestacao,
                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg)
                ) {
                    Text(if (enviandoContestacao) "Enviando..." else "Enviar", fontWeight = FontWeight.Black)
                }
            },
            dismissButton = {
                TextButton(onClick = { contestarQuestaoAlvo = null }) {
                    Text("Cancelar", color = BatTextSecondary)
                }
            }
        )
    }
}

@Composable
fun QuestaoCardNativo(
    questao: QuestaoItem,
    selecionada: String?,
    chutou: Boolean,
    resultado: ResponderResult?,
    enviando: Boolean,
    onSelecionar: (String) -> Unit,
    onToggleChute: () -> Unit,
    onResponder: () -> Unit,
    onContestar: (() -> Unit)? = null
) {
    var mostrarTextoBase by remember { mutableStateOf(false) }
    var mostrarResolucao by remember { mutableStateOf(true) }

    BatSurfaceCard {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val concursoRef = questao.concursos
            val sigla = concursoRef?.sigla
            if (!sigla.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = BatGoldSoft) {
                    Text(
                        text = "${concursoRef.emoji ?: "🎯"} $sigla${questao.ano?.let { " $it" } ?: ""}",
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = BatGold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            val mat = questao.materias?.nome
            if (!mat.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(8.dp), color = BatBlueSoft) {
                    Text(
                        text = mat,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BatBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.weight(1f))
            questao.dificuldade?.let { dif ->
                val corDif = when (dif.lowercase()) {
                    "facil" -> BatGreen
                    "dificil" -> BatRed
                    else -> BatAmber
                }
                Text(
                    text = dif.uppercase(),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Black,
                    color = corDif
                )
            }
        }

        if (!questao.assuntos?.nome.isNullOrBlank()) {
            Text(
                text = "Assunto: ${questao.assuntos?.nome}",
                fontSize = 11.sp,
                color = BatTextMuted,
                modifier = Modifier.padding(top = 6.dp)
            )
        }

        if (!questao.texto_base.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = BatBgSecondary,
                border = BorderStroke(1.dp, BatBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { mostrarTextoBase = !mostrarTextoBase }
            ) {
                Column(modifier = Modifier.padding(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Texto de apoio da prova",
                            fontSize = 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = BatGold
                        )
                        Icon(
                            imageVector = if (mostrarTextoBase) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = null,
                            tint = BatTextSecondary
                        )
                    }
                    if (mostrarTextoBase) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = formatarMatematicaNativa(questao.texto_base),
                            fontSize = 13.sp,
                            lineHeight = 20.sp,
                            color = BatTextSecondary
                        )
                    }
                }
            }
        }

        if (!questao.figura_url.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(12.dp))
            FiguraQuestaoNativa(imageUrl = questao.figura_url, descricao = questao.figura_descricao)
        }

        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = formatarMatematicaNativa(questao.enunciado),
            fontSize = 15.sp,
            lineHeight = 23.sp,
            color = BatText
        )

        Spacer(modifier = Modifier.height(14.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            questao.alternativas.forEach { alt ->
                val letra = alt.letra.trim().uppercase()
                val ehSel = selecionada == letra
                val ehCorreta = resultado != null && resultado.resposta_correta.equals(letra, ignoreCase = true)
                val ehErroUsuario = resultado != null && ehSel && !resultado.correta

                val bg = when {
                    ehCorreta -> BatGreenSoft
                    ehErroUsuario -> BatRedSoft
                    ehSel -> BatGoldSoft
                    else -> BatBgSecondary
                }
                val borda = when {
                    ehCorreta -> BatGreen
                    ehErroUsuario -> BatRed
                    ehSel -> BatGold
                    else -> BatBorder
                }
                val badgeBg = when {
                    ehCorreta -> BatGreen
                    ehErroUsuario -> BatRed
                    ehSel -> BatGold
                    else -> BatCardElevated
                }
                val badgeTxt = if (ehCorreta || ehErroUsuario || ehSel) BatBg else BatText

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = bg,
                    border = BorderStroke(1.dp, borda),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(enabled = resultado == null) { onSelecionar(letra) }
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(28.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = letra,
                                fontWeight = FontWeight.Black,
                                fontSize = 13.sp,
                                color = badgeTxt
                            )
                        }
                        Text(
                            text = formatarMatematicaNativa(alt.texto),
                            fontSize = 14.sp,
                            lineHeight = 20.sp,
                            color = BatText,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }

        if (resultado == null) {
            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onToggleChute)
                        .padding(end = 8.dp)
                ) {
                    Checkbox(
                        checked = chutou,
                        onCheckedChange = { onToggleChute() },
                        colors = CheckboxDefaults.colors(checkedColor = BatAmber, checkmarkColor = BatBg)
                    )
                    Text("Chute consciente", fontSize = 12.sp, color = BatTextSecondary)
                }

                Button(
                    onClick = onResponder,
                    enabled = selecionada != null && !enviando,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg)
                ) {
                    if (enviando) {
                        CircularProgressIndicator(color = BatBg, strokeWidth = 2.dp, modifier = Modifier.size(16.dp))
                    } else {
                        Text("Responder", fontWeight = FontWeight.Black)
                    }
                }
            }
        } else {
            Spacer(modifier = Modifier.height(14.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = if (resultado.correta) BatGreenSoft else BatRedSoft,
                border = BorderStroke(1.dp, if (resultado.correta) BatGreen else BatRed),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = if (resultado.correta) Icons.Rounded.CheckCircle else Icons.Rounded.Close,
                            contentDescription = null,
                            tint = if (resultado.correta) BatGreen else BatRed
                        )
                        Text(
                            text = if (resultado.correta) {
                                "ACERTOU! +${resultado.xp_ganho} XP • Combo ${resultado.novo_combo}x"
                            } else {
                                "ERROU • Gabarito oficial: ${resultado.resposta_correta}"
                            },
                            fontWeight = FontWeight.Black,
                            fontSize = 13.sp,
                            color = if (resultado.correta) BatGreen else BatRed
                        )
                    }

                    if (!resultado.explicacao.isNullOrBlank()) {
                        TextButton(
                            onClick = { mostrarResolucao = !mostrarResolucao },
                            contentPadding = PaddingValues(0.dp)
                        ) {
                            Text(
                                text = if (mostrarResolucao) "Ocultar resolução ▲" else "Ver resolução comentada ▼",
                                color = BatGold,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp
                            )
                        }
                        if (mostrarResolucao) {
                            Text(
                                text = formatarMatematicaNativa(resultado.explicacao),
                                fontSize = 13.sp,
                                lineHeight = 20.sp,
                                color = BatText
                            )
                        }
                    }

                    val passos = resultado.resolucao_passos.orEmpty()
                    if (mostrarResolucao && passos.isNotEmpty()) {
                        passos.forEachIndexed { idx, p ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = BatBgSecondary,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(
                                        text = "${idx + 1}. ${p.titulo ?: "Passo"}",
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 12.sp,
                                        color = BatGold
                                    )
                                    if (!p.conteudo.isNullOrBlank()) {
                                        Text(
                                            text = formatarMatematicaNativa(p.conteudo),
                                            fontSize = 12.sp,
                                            color = BatTextSecondary
                                        )
                                    }
                                    if (!p.formula.isNullOrBlank()) {
                                        Text(
                                            text = formatarMatematicaNativa(p.formula),
                                            fontSize = 13.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = BatBlue
                                        )
                                    }
                                }
                            }
                        }
                    }

                    if (onContestar != null) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.End
                        ) {
                            TextButton(
                                onClick = onContestar,
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp)
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null, tint = BatTextMuted, modifier = Modifier.size(14.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Contestar gabarito", color = BatTextMuted, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }
        }
    }
}
