package br.com.batcaverna.app.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.data.*
import br.com.batcaverna.app.ui.components.*
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private data class ModoSimuladoOpcao(
    val id: String,
    val emoji: String,
    val titulo: String,
    val desc: String
)

private val MODOS_SIMULADO = listOf(
    ModoSimuladoOpcao("sprint", "⚡", "Sprint Tático", "5 questões • 10 min • Aquecimento rápido"),
    ModoSimuladoOpcao("rapido", "🔥", "Treino Rápido", "10 questões • 20 min • Ritmo de prova"),
    ModoSimuladoOpcao("personalizado", "🎯", "Bloco Tático", "20 questões • 45 min • Balanceado"),
    ModoSimuladoOpcao("erros", "📓", "Refazer Meus Erros", "Montado só com o que você errou"),
    ModoSimuladoOpcao("oficial", "🎖️", "Prova Oficial", "Formato e tempo reais da banca")
)

@Composable
fun SimuladoScreen(
    api: BatCavernaApi,
    concursoInicial: String? = null,
    onXpChanged: (Int) -> Unit,
    onExamActiveChanged: (Boolean) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var subAba by remember { mutableStateOf("novo") } // "novo" | "historico"
    var concursos by remember { mutableStateOf<List<ConcursoItem>>(emptyList()) }
    var concursoSel by remember { mutableStateOf(concursoInicial ?: "ESPCEX") }
    var modoSel by remember { mutableStateOf("sprint") }

    var simuladoAtivo by remember { mutableStateOf<SimuladoStartData?>(null) }
    var indiceAtual by remember { mutableIntStateOf(0) }
    var respostas by remember { mutableStateOf<Map<String, String>>(emptyMap()) }
    var segundosRestantes by remember { mutableIntStateOf(0) }
    var segundosDecorridos by remember { mutableIntStateOf(0) }

    var resultadoFinal by remember { mutableStateOf<SimuladoFinalizarData?>(null) }
    var historico by remember { mutableStateOf<SimuladoHistoricoData?>(null) }
    var carregandoHistorico by remember { mutableStateOf(false) }
    var carregando by remember { mutableStateOf(false) }
    var erro by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(simuladoAtivo != null) {
        onExamActiveChanged(simuladoAtivo != null)
    }

    DisposableEffect(Unit) {
        onDispose { onExamActiveChanged(false) }
    }

    LaunchedEffect(Unit) {
        try {
            val res = api.getConcursos()
            if (res.isSuccessful && res.body()?.data != null) {
                concursos = res.body()!!.data!!.filter { it.total_questoes >= 5 }
                if (concursos.isNotEmpty() && concursos.none { it.sigla.equals(concursoSel, true) }) {
                    concursoSel = concursos.first().sigla
                }
            }
        } catch (_: Exception) {}
    }

    LaunchedEffect(subAba) {
        if (subAba == "historico") {
            carregandoHistorico = true
            try {
                val res = api.getSimuladosHistorico()
                if (res.isSuccessful && res.body()?.data != null) {
                    historico = res.body()!!.data
                }
            } catch (_: Exception) {
            } finally {
                carregandoHistorico = false
            }
        }
    }

    fun finalizarProva() {
        val sim = simuladoAtivo ?: return
        carregando = true
        erro = null
        scope.launch {
            try {
                val res = api.finalizarSimulado(
                    sim.simulado_id,
                    SimuladoFinalizarRequest(
                        respostas = respostas,
                        tempo_gasto_segundos = segundosDecorridos
                    )
                )
                val body = res.body()
                if (res.isSuccessful && body?.success == true && body.data != null) {
                    resultadoFinal = body.data
                    simuladoAtivo = null
                    vibrarTatil(context, body.data.pontuacao >= 60.0)
                    onXpChanged(body.data.xp_total)
                } else {
                    erro = body?.error ?: ApiClient.parseError(res.errorBody()?.string(), "Erro ao finalizar simulado.")
                }
            } catch (_: Exception) {
                erro = "Falha de conexão ao entregar o simulado."
            } finally {
                carregando = false
            }
        }
    }

    LaunchedEffect(simuladoAtivo?.simulado_id) {
        val sim = simuladoAtivo ?: return@LaunchedEffect
        segundosRestantes = sim.duracao_minutos * 60
        segundosDecorridos = 0
        while (simuladoAtivo != null && segundosRestantes > 0) {
            delay(1000L)
            segundosRestantes -= 1
            segundosDecorridos += 1
        }
        if (simuladoAtivo != null && segundosRestantes == 0) {
            finalizarProva()
        }
    }

    // ─── TELA 3: RESULTADO DO SIMULADO ───────────────────────
    val resultado = resultadoFinal
    if (resultado != null) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().background(BatBg),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 108.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                BatSurfaceCard(borderColor = BatGold.copy(alpha = 0.6f)) {
                    Text("BOLETIM DO SIMULADO", style = MaterialTheme.typography.labelSmall, color = BatGold)
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = "${resultado.pontuacao}% de aproveitamento",
                        style = MaterialTheme.typography.headlineMedium,
                        color = if (resultado.pontuacao >= 60.0) BatGreen else BatAmber
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        StatBadge("Acertos", "${resultado.acertos}/${resultado.total_questoes}", BatGreen, Modifier.weight(1f))
                        StatBadge("XP Ganho", "+${resultado.xp_ganho}", BatGold, Modifier.weight(1f))
                    }
                    resultado.resultado_tri?.nota_final?.let { tri ->
                        Spacer(modifier = Modifier.height(10.dp))
                        Surface(shape = RoundedCornerShape(12.dp), color = BatBlueSoft, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = "Nota TRI estimada (ENEM): ${"%.1f".format(tri)}",
                                fontWeight = FontWeight.Black,
                                color = BatBlue,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            resultadoFinal = null
                            respostas = emptyMap()
                        },
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Fazer Novo Simulado", fontWeight = FontWeight.Black)
                    }
                }
            }

            if (resultado.desempenho_materias.isNotEmpty()) {
                item {
                    BatSurfaceCard {
                        Text("DESEMPENHO POR MATÉRIA", style = MaterialTheme.typography.labelSmall, color = BatGold)
                        Spacer(modifier = Modifier.height(8.dp))
                        resultado.desempenho_materias.forEach { m ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("${m.emoji ?: "📚"} ${m.nome}", color = BatText, fontSize = 13.sp)
                                Text(
                                    "${m.acertos}/${m.total} (${m.taxa}%)",
                                    fontWeight = FontWeight.Bold,
                                    color = if (m.taxa >= 60) BatGreen else BatRed,
                                    fontSize = 13.sp
                                )
                            }
                        }
                    }
                }
            }

            item {
                Text("REVISÃO DO GABARITO", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
            }
            itemsIndexed(resultado.detalhes) { i, d ->
                BatSurfaceCard(borderColor = if (d.correta) BatGreen.copy(alpha = 0.5f) else BatRed.copy(alpha = 0.5f)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text(
                            "Questão ${i + 1} • ${d.materia_nome ?: ""}",
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = BatGold
                        )
                        Text(
                            text = if (d.correta) "Acertou (${d.resposta_correta})" else "Marcou ${d.resposta_dada ?: "—"} | Gab: ${d.resposta_correta}",
                            fontWeight = FontWeight.Black,
                            fontSize = 12.sp,
                            color = if (d.correta) BatGreen else BatRed
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(formatarMatematicaNativa(d.enunciado), fontSize = 13.sp, color = BatText)
                    if (!d.explicacao.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = formatarMatematicaNativa(d.explicacao),
                            fontSize = 12.sp,
                            color = BatTextSecondary
                        )
                    }
                }
            }
        }
        return
    }

    // ─── TELA 2: PROVA EM ANDAMENTO (Tela cheia, dock oculto) ──
    val sim = simuladoAtivo
    if (sim != null && sim.questoes.isNotEmpty()) {
        val q = sim.questoes[indiceAtual.coerceIn(0, sim.questoes.lastIndex)]
        val min = segundosRestantes / 60
        val seg = segundosRestantes % 60
        val tempoTxt = "%02d:%02d".format(min, seg)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(BatBg)
                .navigationBarsPadding()
        ) {
            Surface(color = BatCard, border = BorderStroke(1.dp, BatBorder)) {
                Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⏱ $tempoTxt",
                            fontWeight = FontWeight.Black,
                            fontSize = 16.sp,
                            color = if (segundosRestantes < 120) BatRed else BatGold
                        )
                        Text(
                            text = "${respostas.size}/${sim.questoes.size} marcadas",
                            fontSize = 12.sp,
                            color = BatTextSecondary
                        )
                        Button(
                            onClick = { finalizarProva() },
                            enabled = !carregando,
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(if (carregando) "..." else "Entregar", fontWeight = FontWeight.Black, fontSize = 12.sp)
                        }
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        itemsIndexed(sim.questoes) { idx, item ->
                            val respondida = respostas.containsKey(item.id)
                            val atual = idx == indiceAtual
                            Box(
                                modifier = Modifier
                                    .size(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        when {
                                            atual -> BatGold
                                            respondida -> BatGreenSoft
                                            else -> BatBgSecondary
                                        }
                                    )
                                    .clickable { indiceAtual = idx },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${idx + 1}",
                                    fontWeight = FontWeight.Black,
                                    fontSize = 12.sp,
                                    color = when {
                                        atual -> BatBg
                                        respondida -> BatGreen
                                        else -> BatTextSecondary
                                    }
                                )
                            }
                        }
                    }
                }
            }

            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                item {
                    BatSurfaceCard {
                        Text(
                            text = "QUESTÃO ${indiceAtual + 1} DE ${sim.questoes.size} • ${q.materias?.nome ?: ""}",
                            style = MaterialTheme.typography.labelSmall,
                            color = BatGold
                        )
                        if (!q.texto_base.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(formatarMatematicaNativa(q.texto_base), fontSize = 13.sp, color = BatTextSecondary)
                        }
                        if (!q.figura_url.isNullOrBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            FiguraQuestaoNativa(q.figura_url, q.figura_descricao)
                        }
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(formatarMatematicaNativa(q.enunciado), fontSize = 15.sp, lineHeight = 22.sp, color = BatText)
                        Spacer(modifier = Modifier.height(14.dp))

                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            q.alternativas.forEach { alt ->
                                val letra = alt.letra.trim().uppercase()
                                val sel = respostas[q.id] == letra
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = if (sel) BatGoldSoft else BatBgSecondary,
                                    border = BorderStroke(1.dp, if (sel) BatGold else BatBorder),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            val novas = respostas + (q.id to letra)
                                            respostas = novas
                                            scope.launch {
                                                try {
                                                    api.salvarProgressoSimulado(sim.simulado_id, SimuladoProgressoRequest(novas))
                                                } catch (_: Exception) {}
                                            }
                                        }
                                ) {
                                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(28.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(if (sel) BatGold else BatCardElevated),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(letra, fontWeight = FontWeight.Black, color = if (sel) BatBg else BatText)
                                        }
                                        Text(
                                            formatarMatematicaNativa(alt.texto),
                                            fontSize = 14.sp,
                                            color = BatText,
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BatCard)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                OutlinedButton(
                    onClick = { if (indiceAtual > 0) indiceAtual -= 1 },
                    enabled = indiceAtual > 0,
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Text("Anterior", color = BatText)
                }
                Button(
                    onClick = {
                        if (indiceAtual < sim.questoes.lastIndex) indiceAtual += 1 else finalizarProva()
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg)
                ) {
                    Text(
                        if (indiceAtual < sim.questoes.lastIndex) "Próxima" else "Entregar Prova",
                        fontWeight = FontWeight.Black
                    )
                }
            }
        }
        return
    }

    // ─── TELA 1: CONFIGURAÇÃO + HISTÓRICO ────────────────────
    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BatBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = BatCard,
                border = BorderStroke(1.dp, BatBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    listOf("novo" to "Nova Prova", "historico" to "Histórico & Evolução").forEach { (id, label) ->
                        val ativo = subAba == id
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (ativo) BatGold else Color.Transparent)
                                .clickable { subAba = id }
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
        }

        if (subAba == "historico") {
            if (carregandoHistorico && historico == null) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = BatGold)
                    }
                }
            } else {
                val res = historico?.resumo
                if (res != null) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                StatBadge("Provas", "${res.total}", BatGold, Modifier.weight(1f))
                                StatBadge("Melhor", "${res.melhor}%", BatGreen, Modifier.weight(1f))
                                StatBadge("Média", "${res.media}%", BatBlue, Modifier.weight(1f))
                            }
                            if (res.evolucao != 0) {
                                BatSurfaceCard(borderColor = if (res.evolucao > 0) BatGreen.copy(alpha = 0.45f) else BatAmber.copy(alpha = 0.45f)) {
                                    Text(
                                        text = if (res.evolucao > 0) {
                                            "Evolução de +${res.evolucao}% desde sua primeira prova (${res.primeira}% → ${res.ultima}%)"
                                        } else {
                                            "Última nota: ${res.ultima}% (primeira: ${res.primeira}%)"
                                        },
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 13.sp,
                                        color = if (res.evolucao > 0) BatGreen else BatAmber
                                    )
                                }
                            }
                        }
                    }
                }

                val provas = historico?.provas.orEmpty()
                if (provas.isEmpty()) {
                    item {
                        BatSurfaceCard {
                            Text("Nenhum simulado finalizado ainda.", fontWeight = FontWeight.Bold, color = BatText)
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                "Complete sua primeira prova na aba Nova Prova para acompanhar sua evolução contra a nota de corte.",
                                fontSize = 13.sp,
                                color = BatTextSecondary
                            )
                        }
                    }
                } else {
                    items(provas, key = { it.id }) { p ->
                        BatSurfaceCard(
                            borderColor = when (p.passaria) {
                                true -> BatGreen.copy(alpha = 0.5f)
                                false -> BatRed.copy(alpha = 0.4f)
                                null -> BatBorder
                            }
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${p.emoji ?: "🎯"} ${p.sigla ?: "Simulado"} • ${p.tipo.replaceFirstChar { it.uppercase() }}",
                                        fontWeight = FontWeight.ExtraBold,
                                        fontSize = 14.sp,
                                        color = BatText
                                    )
                                    Text(
                                        text = "${p.acertos}/${p.total_questoes} acertos${p.tempo_gasto_segundos?.let { " • ${formatarTempoEstudo(it.toLong())}" } ?: ""}",
                                        fontSize = 12.sp,
                                        color = BatTextSecondary
                                    )
                                    p.referencia?.let { ref ->
                                        Text(
                                            text = if (p.passaria == true) "Acima do corte ($ref%)" else "Corte ref.: $ref%",
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold,
                                            color = if (p.passaria == true) BatGreen else BatAmber
                                        )
                                    }
                                }
                                Text(
                                    text = "${p.taxa}%",
                                    fontSize = 22.sp,
                                    fontWeight = FontWeight.Black,
                                    color = if (p.taxa >= 60) BatGreen else BatAmber
                                )
                            }
                        }
                    }
                }
            }
        } else {
            item {
                Text("SIMULADOS CRONOMETRADOS", style = MaterialTheme.typography.labelSmall, color = BatGold)
                Text("Monte sua prova real", style = MaterialTheme.typography.headlineMedium)
                Text(
                    "Sem gabarito durante a prova, cronômetro real, salvamento automático na nuvem e correção detalhada ao entregar.",
                    style = MaterialTheme.typography.bodyMedium
                )
            }

            if (erro != null) {
                item {
                    BatSurfaceCard(borderColor = BatRed.copy(alpha = 0.5f), containerColor = BatRedSoft) {
                        Text(erro!!, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                    }
                }
            }

            item {
                Text("1. ESCOLHA O CONCURSO", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(concursos) { c ->
                        FilterChip(
                            selected = concursoSel.equals(c.sigla, true),
                            onClick = { concursoSel = c.sigla },
                            label = { Text("${c.emoji ?: "🎯"} ${c.sigla} (${c.total_questoes})", fontWeight = FontWeight.Bold) },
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

            item {
                Text("2. ESCOLHA O FORMATO", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
            }
            items(MODOS_SIMULADO) { m ->
                val ativo = modoSel == m.id
                BatSurfaceCard(
                    borderColor = if (ativo) BatGold else BatBorder,
                    containerColor = if (ativo) Color(0xFF1E1B12) else BatCard,
                    onClick = { modoSel = m.id }
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(m.emoji, fontSize = 24.sp)
                        Column {
                            Text(m.titulo, fontWeight = FontWeight.Bold, color = if (ativo) BatGold else BatText)
                            Text(m.desc, fontSize = 12.sp, color = BatTextSecondary)
                        }
                    }
                }
            }

            item {
                Button(
                    onClick = {
                        carregando = true
                        erro = null
                        scope.launch {
                            try {
                                val res = api.startSimulado(
                                    SimuladoStartRequest(concurso = concursoSel, tipo = modoSel)
                                )
                                val body = res.body()
                                if (res.isSuccessful && body?.success == true && body.data != null && body.data.questoes.isNotEmpty()) {
                                    simuladoAtivo = body.data
                                    indiceAtual = 0
                                    respostas = emptyMap()
                                } else {
                                    erro = body?.error ?: ApiClient.parseError(res.errorBody()?.string(), "Não foi possível gerar o simulado.")
                                }
                            } catch (_: Exception) {
                                erro = "Falha de conexão ao iniciar o simulado."
                            } finally {
                                carregando = false
                            }
                        }
                    },
                    enabled = !carregando,
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(containerColor = BatGold, contentColor = BatBg),
                    modifier = Modifier.fillMaxWidth().height(54.dp)
                ) {
                    if (carregando) {
                        CircularProgressIndicator(color = BatBg, strokeWidth = 2.5.dp, modifier = Modifier.size(22.dp))
                    } else {
                        Text("INICIAR SIMULADO AGORA", fontWeight = FontWeight.Black, fontSize = 15.sp)
                    }
                }
            }
        }
    }
}
