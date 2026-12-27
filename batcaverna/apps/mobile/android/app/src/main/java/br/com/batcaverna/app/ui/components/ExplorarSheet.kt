package br.com.batcaverna.app.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.ui.theme.*

private data class ExplorarModuloItem(
    val titulo: String,
    val subtitulo: String,
    val icone: ImageVector,
    val cor: Color,
    val destinoTab: BatTab
)

/**
 * Menu expandido "Explorar Plataforma" aberto pelo botão "Mais" do Dock Flutuante.
 * Roteia cada ferramenta diretamente para sua aba correspondente (com o dock sempre sincronizado).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExplorarArsenalSheet(
    isAdmin: Boolean,
    revisoesVencidas: Int,
    onDismiss: () -> Unit,
    onSelectTab: (BatTab) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val estudoAtivo = listOf(
        ExplorarModuloItem("Plano de Hoje", "Painel e radar", Icons.Rounded.Home, BatGold, BatTab.INICIO),
        ExplorarModuloItem("Questões", "Banco oficial", Icons.Rounded.Quiz, BatGold, BatTab.QUESTOES),
        ExplorarModuloItem("Simulado", "Prova cronometrada", Icons.Rounded.Timer, BatAmber, BatTab.SIMULADO),
        ExplorarModuloItem(
            "Revisões (SRS)",
            if (revisoesVencidas > 0) "$revisoesVencidas vencidas hoje" else "Memória de longo prazo",
            Icons.Rounded.Replay,
            BatBlue,
            BatTab.REVISOES
        ),
        ExplorarModuloItem("Caderno de Erros", "Raio-X e anotações", Icons.AutoMirrored.Rounded.MenuBook, BatRed, BatTab.CADERNO),
        ExplorarModuloItem("Bizus & Macetes", "Atalhos de prova", Icons.Rounded.Bolt, BatGold, BatTab.BIZUS),
        ExplorarModuloItem("Redação", "ENEM e militares", Icons.Rounded.EditNote, BatGold, BatTab.REDACAO),
        ExplorarModuloItem("Cronograma", "Plano semanal", Icons.Rounded.CalendarMonth, BatGreen, BatTab.CRONOGRAMA)
    )

    val comunidadeEConta = buildList {
        add(ExplorarModuloItem("Chat & Squad", "Amigos e grupos", Icons.Rounded.Forum, BatBlue, BatTab.CHAT))
        add(ExplorarModuloItem("Ranking", "Classificação geral", Icons.Rounded.EmojiEvents, BatGold, BatTab.RANKING))
        add(ExplorarModuloItem("9 Concursos", "Editais e trilhas", Icons.Rounded.MilitaryTech, BatGreen, BatTab.CONCURSOS))
        add(ExplorarModuloItem("Progresso", "Gráficos e evolução", Icons.Rounded.BarChart, BatPurple, BatTab.PROGRESSO))
        add(ExplorarModuloItem("Música", "Lo-Fi e foco", Icons.Rounded.MusicNote, BatAmber, BatTab.MUSICA))
        add(ExplorarModuloItem("Novidades", "Histórico de releases", Icons.Rounded.NewReleases, BatGold, BatTab.NOVIDADES))
        add(ExplorarModuloItem("Configurações", "Conta e preferências", Icons.Rounded.Settings, BatTextSecondary, BatTab.CONFIG))
        add(ExplorarModuloItem("Suporte", "Tickets e ajuda", Icons.Rounded.SupportAgent, BatBlue, BatTab.SUPORTE))
        add(ExplorarModuloItem("Feedback", "Sugestões", Icons.Rounded.RateReview, BatGreen, BatTab.FEEDBACK))
        if (isAdmin) {
            add(ExplorarModuloItem("Painel Admin", "Gestão e moderação", Icons.Rounded.AdminPanelSettings, BatRed, BatTab.ADMIN))
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = BatBgSecondary,
        contentColor = BatText,
        dragHandle = { BottomSheetDefaults.DragHandle(color = BatBorder) }
    ) {
        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding(),
            contentPadding = PaddingValues(start = 18.dp, end = 18.dp, bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column {
                        Text(
                            text = "EXPLORAR PLATAFORMA",
                            style = MaterialTheme.typography.labelSmall,
                            color = BatGold
                        )
                        Text(
                            text = "Todas as ferramentas do BatCaverna",
                            style = MaterialTheme.typography.titleLarge
                        )
                    }
                    BatOfficialLogo(size = 26.dp, showGlow = false)
                }
            }

            item {
                Text("ESTUDO ATIVO & RETENÇÃO", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                ExplorarGrid(estudoAtivo) { tab ->
                    onDismiss()
                    onSelectTab(tab)
                }
            }

            item {
                Text("ESQUADRÃO, PROGRESSO & CONTA", style = MaterialTheme.typography.labelSmall, color = BatTextMuted)
                Spacer(modifier = Modifier.height(8.dp))
                ExplorarGrid(comunidadeEConta) { tab ->
                    onDismiss()
                    onSelectTab(tab)
                }
            }
        }
    }
}

@Composable
private fun ExplorarGrid(
    items: List<ExplorarModuloItem>,
    onSelect: (BatTab) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items.chunked(2).forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                rowItems.forEach { item ->
                    ExplorarTile(
                        item = item,
                        modifier = Modifier.weight(1f),
                        onClick = { onSelect(item.destinoTab) }
                    )
                }
                if (rowItems.size == 1) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun ExplorarTile(
    item: ExplorarModuloItem,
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
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(CircleShape)
                    .background(item.cor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = item.icone,
                    contentDescription = item.titulo,
                    tint = item.cor,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = item.titulo,
                    fontWeight = FontWeight.Bold,
                    fontSize = 13.sp,
                    color = BatText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = item.subtitulo,
                    fontSize = 11.sp,
                    color = BatTextMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
