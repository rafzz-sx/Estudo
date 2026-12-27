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
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Search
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
import br.com.batcaverna.app.ui.components.BatSurfaceCard
import br.com.batcaverna.app.ui.components.formatarMatematicaNativa
import br.com.batcaverna.app.ui.theme.*
import kotlinx.coroutines.launch

/**
 * Tela 100% Nativa de Bizus & Macetes de Prova com filtros por concurso, impacto,
 * favoritos e busca instantânea.
 */
@Composable
fun BizusScreen(
    api: BatCavernaApi,
    concursoInicial: String? = null
) {
    val scope = rememberCoroutineScope()

    var concursos by remember { mutableStateOf<List<ConcursoItem>>(emptyList()) }
    var concursoSel by remember { mutableStateOf(concursoInicial ?: "todos") }
    var impactoSel by remember { mutableStateOf("todos") }
    var apenasFavoritos by remember { mutableStateOf(false) }
    var busca by remember { mutableStateOf("") }

    var bizus by remember { mutableStateOf<List<BizuItem>>(emptyList()) }
    var total by remember { mutableIntStateOf(0) }
    var carregando by remember { mutableStateOf(true) }
    var erro by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        try {
            val res = api.getConcursos()
            if (res.isSuccessful && res.body()?.data != null) {
                concursos = res.body()!!.data!!
            }
        } catch (_: Exception) {}
    }

    LaunchedEffect(concursoInicial) {
        if (!concursoInicial.isNullOrBlank()) {
            concursoSel = concursoInicial
        }
    }

    fun carregar() {
        scope.launch {
            carregando = true
            erro = null
            try {
                val res = api.getBizus(
                    concurso = if (concursoSel == "todos") null else concursoSel,
                    impacto = if (impactoSel == "todos") null else impactoSel,
                    favoritos = if (apenasFavoritos) "1" else null,
                    busca = busca.trim().takeIf { it.length >= 3 }
                )
                val body = res.body()
                if (res.isSuccessful && body?.success == true && body.data != null) {
                    bizus = body.data.items
                    total = body.data.total
                } else {
                    erro = body?.error ?: "Erro ao carregar bizus."
                }
            } catch (_: Exception) {
                erro = "Sem conexão para carregar os bizus."
            } finally {
                carregando = false
            }
        }
    }

    LaunchedEffect(concursoSel, impactoSel, apenasFavoritos) { carregar() }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(BatBg),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 108.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("ATALHOS DE PROVA", style = MaterialTheme.typography.labelSmall, color = BatGold)
                        Text("Bizus & Macetes ($total)", style = MaterialTheme.typography.headlineMedium)
                    }
                    FilterChip(
                        selected = apenasFavoritos,
                        onClick = { apenasFavoritos = !apenasFavoritos },
                        label = { Text("Favoritos", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = BatRed,
                            selectedLabelColor = Color.White,
                            containerColor = BatCard,
                            labelColor = BatTextSecondary
                        )
                    )
                }

                OutlinedTextField(
                    value = busca,
                    onValueChange = { busca = it },
                    placeholder = { Text("Buscar macete ou fórmula (mín. 3 letras)...", fontSize = 13.sp) },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = BatTextMuted) },
                    trailingIcon = {
                        if (busca.isNotEmpty()) {
                            IconButton(onClick = { busca = ""; carregar() }) {
                                Icon(Icons.Rounded.Close, contentDescription = "Limpar", tint = BatTextMuted)
                            }
                        } else {
                            TextButton(onClick = { carregar() }) {
                                Text("Ir", color = BatGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    colors = batTextFieldColors()
                )

                // Filtro de Concursos
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = concursoSel == "todos",
                            onClick = { concursoSel = "todos" },
                            label = { Text("Todos", fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BatGold,
                                selectedLabelColor = BatBg,
                                containerColor = BatCard,
                                labelColor = BatTextSecondary
                            )
                        )
                    }
                    items(concursos) { c ->
                        FilterChip(
                            selected = concursoSel.equals(c.sigla, ignoreCase = true),
                            onClick = { concursoSel = c.sigla },
                            label = { Text(c.sigla, fontSize = 12.sp, fontWeight = FontWeight.Bold) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = BatGold,
                                selectedLabelColor = BatBg,
                                containerColor = BatCard,
                                labelColor = BatTextSecondary
                            )
                        )
                    }
                }

                // Filtro de Impacto
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        listOf(
                            "todos" to "Todos níveis",
                            "alto" to "Alto Impacto",
                            "util" to "Útil",
                            "avancado" to "Avançado"
                        )
                    ) { (id, label) ->
                        FilterChip(
                            selected = impactoSel == id,
                            onClick = { impactoSel = id },
                            label = { Text(label, fontSize = 11.sp, fontWeight = FontWeight.SemiBold) },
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

        if (erro != null) {
            item {
                BatSurfaceCard(borderColor = BatRed.copy(alpha = 0.5f), containerColor = BatRedSoft) {
                    Text(erro!!, color = Color(0xFFFCA5A5), fontSize = 13.sp)
                }
            }
        }

        if (carregando && bizus.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = BatGold)
                }
            }
        } else if (!carregando && bizus.isEmpty()) {
            item {
                BatSurfaceCard {
                    Text("Nenhum bizu encontrado com esses filtros.", fontWeight = FontWeight.Bold, color = BatText)
                    Spacer(modifier = Modifier.height(4.dp))
                    Text("Tente limpar a busca ou selecionar outro concurso.", fontSize = 13.sp, color = BatTextSecondary)
                }
            }
        }

        items(bizus, key = { it.id }) { bizu ->
            var exemploAberto by remember(bizu.id) { mutableStateOf(false) }
            val corImpacto = when (bizu.nivel_impacto.lowercase()) {
                "alto" -> BatGold
                "avancado" -> BatPurple
                else -> BatBlue
            }

            BatSurfaceCard(borderColor = if (bizu.nivel_impacto.equals("alto", true)) BatGold.copy(alpha = 0.4f) else BatBorder) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(shape = RoundedCornerShape(7.dp), color = corImpacto.copy(alpha = 0.16f)) {
                            Text(
                                text = bizu.nivel_impacto.uppercase(),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Black,
                                color = corImpacto,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp)
                            )
                        }
                        val mat = bizu.assuntos?.materias?.nome
                        if (!mat.isNullOrBlank()) {
                            Text(
                                text = mat,
                                fontSize = 11.sp,
                                color = BatTextMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    IconButton(
                        onClick = {
                            scope.launch {
                                try {
                                    val r = api.favoritarBizu(bizu.id)
                                    val novoEstado = r.body()?.data?.favoritado ?: !bizu.favoritado
                                    bizus = bizus.map {
                                        if (it.id == bizu.id) it.copy(favoritado = novoEstado) else it
                                    }
                                } catch (_: Exception) {}
                            }
                        },
                        modifier = Modifier.size(34.dp)
                    ) {
                        Icon(
                            imageVector = if (bizu.favoritado) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Favoritar",
                            tint = if (bizu.favoritado) BatRed else BatTextMuted,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                Text(
                    text = bizu.titulo,
                    style = MaterialTheme.typography.titleMedium,
                    color = BatText
                )
                if (!bizu.assuntos?.nome.isNullOrBlank()) {
                    Text(
                        text = bizu.assuntos?.nome ?: "",
                        fontSize = 11.sp,
                        color = BatGold,
                        modifier = Modifier.padding(top = 2.dp)
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = formatarMatematicaNativa(bizu.conteudo),
                    fontSize = 14.sp,
                    lineHeight = 20.sp,
                    color = BatTextSecondary
                )

                if (!bizu.exemplo_pratico.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = BatBgSecondary,
                        border = BorderStroke(1.dp, BatBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { exemploAberto = !exemploAberto }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = if (exemploAberto) "Ocultar exemplo prático ▲" else "Ver exemplo prático ▼",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Bold,
                                color = BatGold
                            )
                            if (exemploAberto) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = formatarMatematicaNativa(bizu.exemplo_pratico),
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp,
                                    color = BatText
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
