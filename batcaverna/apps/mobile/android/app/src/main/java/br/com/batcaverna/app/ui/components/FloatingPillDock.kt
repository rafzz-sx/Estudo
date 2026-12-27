package br.com.batcaverna.app.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage

/**
 * TODAS as seções da plataforma BatCaverna (paridade 1:1 com a versão Web AppShell.tsx),
 * acessíveis diretamente no Dock Flutuante com rolagem horizontal suave e animação spring.
 *
 * Se `webPath == null`, a tela é 100% Compose nativo.
 * Se `webPath != null`, renderiza o módulo integrado dentro da área principal sem perder
 * o Dock Flutuante nem duplicar o cabeçalho/rodapé da Web.
 */
enum class BatTab(
    val id: String,
    val label: String,
    val fullTitle: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val webPath: String? = null,
    val adminOnly: Boolean = false,
    val isStudyRoute: Boolean = false
) {
    INICIO("inicio", "Início", "Plano de Hoje", Icons.Rounded.Home, Icons.Outlined.Home),
    QUESTOES("questoes", "Questões", "Banco de Questões", Icons.Rounded.Quiz, Icons.Outlined.Quiz, isStudyRoute = true),
    SIMULADO("simulado", "Simulado", "Simulados", Icons.Rounded.Timer, Icons.Outlined.Timer, isStudyRoute = true),
    REVISOES("revisoes", "Revisões", "Revisões Espaçadas", Icons.Rounded.Replay, Icons.Outlined.Replay, isStudyRoute = true),
    CADERNO("caderno", "Caderno", "Caderno de Erros", Icons.AutoMirrored.Rounded.MenuBook, Icons.AutoMirrored.Outlined.MenuBook, isStudyRoute = true),
    BIZUS("bizus", "Bizus", "Bizus & Macetes", Icons.Rounded.Bolt, Icons.Outlined.Bolt),
    REDACAO("redacao", "Redação", "Redação Multi-Banca", Icons.Rounded.EditNote, Icons.Outlined.EditNote, webPath = "/redacao", isStudyRoute = true),
    CRONOGRAMA("cronograma", "Cronog.", "Cronograma", Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth, webPath = "/cronograma"),
    CHAT("chat", "Chat", "Chat & Squad", Icons.Rounded.Forum, Icons.Outlined.Forum, webPath = "/chat"),
    RANKING("ranking", "Ranking", "Ranking", Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents),
    MUSICA("musica", "Música", "Player de Música", Icons.Rounded.MusicNote, Icons.Outlined.MusicNote, webPath = "/musica"),
    PROGRESSO("progresso", "Progresso", "Meu Progresso", Icons.Rounded.BarChart, Icons.Outlined.BarChart, webPath = "/progresso"),
    CONCURSOS("concursos", "Concursos", "9 Concursos", Icons.Rounded.MilitaryTech, Icons.Outlined.MilitaryTech),
    NOVIDADES("novidades", "Novidades", "Novidades", Icons.Rounded.NewReleases, Icons.Outlined.NewReleases, webPath = "/novidades"),
    PERFIL("perfil", "Perfil", "Meu Perfil", Icons.Rounded.Person, Icons.Outlined.Person),
    CONFIG("config", "Config", "Configurações", Icons.Rounded.Settings, Icons.Outlined.Settings, webPath = "/perfil?tab=config"),
    SUPORTE("suporte", "Suporte", "Suporte / Tickets", Icons.Rounded.SupportAgent, Icons.Outlined.SupportAgent, webPath = "/tickets"),
    FEEDBACK("feedback", "Feedback", "Feedback", Icons.Rounded.RateReview, Icons.Outlined.RateReview, webPath = "/feedback"),
    ADMIN("admin", "Admin", "Painel Admin", Icons.Rounded.AdminPanelSettings, Icons.Outlined.AdminPanelSettings, webPath = "/admin", adminOnly = true);

    companion object {
        fun visibleTabs(isAdmin: Boolean): List<BatTab> =
            entries.filter { !it.adminOnly || isAdmin }

        fun fromId(raw: String?): BatTab? =
            entries.firstOrNull { it.id.equals(raw, ignoreCase = true) }

        fun fromWebPath(path: String): BatTab? =
            entries.firstOrNull { it.webPath != null && path.startsWith(it.webPath) }
    }
}

private val SLOT_WIDTH = 74.dp
private val SLOT_HEIGHT = 54.dp

/**
 * Barra de navegação inferior flutuante em formato de cápsula (Floating Pill Dock).
 *
 * Recursos auditados:
 * - Formato cápsula (`CircleShape`) flutuando acima da barra do sistema via `navigationBarsPadding()`.
 * - Indicador ativo deslizante (Sliding Pill) com física `spring` (offset horizontal animado a 60/120fps).
 * - Centralização automática responsiva via `BoxWithConstraints` ao trocar de aba.
 * - Largura e altura fixas (`74.dp x 54.dp`) + `maxLines = 1, softWrap = false, TextOverflow.Ellipsis`
 *   eliminando definitivamente o bug `"Questõe / s"`.
 * - Rolagem horizontal fluida com TODAS as seções do site + indicadores sutis de borda + botão fixo "Mais".
 */
@Composable
fun FloatingPillDock(
    activeTab: BatTab,
    isAdmin: Boolean,
    userAvatarUrl: String?,
    userInitial: String,
    revisoesBadge: Int,
    onSelectTab: (BatTab) -> Unit,
    onOpenExplorar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tabs = remember(isAdmin) { BatTab.visibleTabs(isAdmin) }
    val selectedIndex = tabs.indexOf(activeTab).coerceAtLeast(0)
    val scrollState = rememberScrollState()
    val density = LocalDensity.current
    val haptic = LocalHapticFeedback.current

    // Indicador deslizante com física spring suave (60/120fps)
    val indicatorOffsetX by animateDpAsState(
        targetValue = SLOT_WIDTH * selectedIndex,
        animationSpec = spring(
            dampingRatio = 0.74f,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "floating_dock_indicator_x"
    )

    Box(
        modifier = modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 12.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = CircleShape,
            color = BatDockSurface,
            border = BorderStroke(1.dp, BatDockBorder),
            shadowElevation = 22.dp,
            tonalElevation = 0.dp,
            modifier = Modifier
                .fillMaxWidth()
                .height(66.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Área rolável horizontal com TODAS as opções da plataforma + centralização real
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.CenterStart
                ) {
                    val viewportPx = constraints.maxWidth.toFloat()

                    LaunchedEffect(selectedIndex, viewportPx) {
                        val slotPx = with(density) { SLOT_WIDTH.toPx() }
                        val itemCenterPx = selectedIndex * slotPx + (slotPx / 2f)
                        val targetScroll = (itemCenterPx - viewportPx / 2f).toInt()
                            .coerceIn(0, scrollState.maxValue)
                        scrollState.animateScrollTo(targetScroll)
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .horizontalScroll(scrollState),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // Pílula dourada deslizante (Spring Sliding Indicator) atrás do item ativo
                        Box(
                            modifier = Modifier
                                .offset(x = indicatorOffsetX)
                                .width(SLOT_WIDTH)
                                .height(SLOT_HEIGHT)
                                .padding(horizontal = 3.dp, vertical = 2.dp)
                                .clip(RoundedCornerShape(26.dp))
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            BatGold,
                                            Color(0xFFE7B30B)
                                        )
                                    )
                                )
                        )

                        // Itens de navegação com largura e altura fixas (sem desalinhamento)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.height(SLOT_HEIGHT)
                        ) {
                            tabs.forEach { tab ->
                                val selected = tab == activeTab
                                val badgeCount = if (tab == BatTab.REVISOES) revisoesBadge else 0

                                DockTabItem(
                                    tab = tab,
                                    selected = selected,
                                    badgeCount = badgeCount,
                                    userAvatarUrl = if (tab == BatTab.PERFIL) userAvatarUrl else null,
                                    userInitial = userInitial,
                                    onClick = {
                                        if (!selected) {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            onSelectTab(tab)
                                        }
                                    }
                                )
                            }
                        }
                    }

                    // Gradiente + seta à esquerda quando rolado
                    if (scrollState.canScrollBackward) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterStart)
                                .width(20.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(BatDockSurface, Color.Transparent)
                                    )
                                ),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronLeft,
                                contentDescription = null,
                                tint = BatGold.copy(alpha = 0.65f),
                                modifier = Modifier.size(13.dp)
                            )
                        }
                    }

                    // Gradiente + seta discreta à direita indicando mais itens para o lado
                    if (scrollState.canScrollForward) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(24.dp)
                                .fillMaxHeight()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(Color.Transparent, BatDockSurface)
                                    )
                                ),
                            contentAlignment = Alignment.CenterEnd
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.ChevronRight,
                                contentDescription = null,
                                tint = BatGold.copy(alpha = 0.78f),
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }

                // Divisor vertical fino
                Box(
                    modifier = Modifier
                        .padding(horizontal = 4.dp)
                        .width(1.dp)
                        .height(30.dp)
                        .background(BatBorder.copy(alpha = 0.85f))
                )

                // Botão fixo "Mais" para visão em grade de todas as seções em 1 toque
                Column(
                    modifier = Modifier
                        .size(width = 52.dp, height = SLOT_HEIGHT)
                        .clip(RoundedCornerShape(24.dp))
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenExplorar()
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.GridView,
                        contentDescription = "Ver todas as seções",
                        tint = BatGold,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Mais",
                        fontSize = 10.sp,
                        lineHeight = 11.sp,
                        fontWeight = FontWeight.Bold,
                        color = BatTextSecondary,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}

@Composable
private fun DockTabItem(
    tab: BatTab,
    selected: Boolean,
    badgeCount: Int,
    userAvatarUrl: String?,
    userInitial: String,
    onClick: () -> Unit
) {
    val iconScale by animateFloatAsState(
        targetValue = if (selected) 1.1f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "dock_icon_scale_${tab.id}"
    )

    val contentColor by animateColorAsState(
        targetValue = if (selected) BatBg else BatTextSecondary,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "dock_color_${tab.id}"
    )

    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = Modifier
            .width(SLOT_WIDTH)
            .height(SLOT_HEIGHT)
            .clip(RoundedCornerShape(24.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (tab == BatTab.PERFIL) {
                Box(
                    modifier = Modifier
                        .size(23.dp)
                        .scale(iconScale)
                        .clip(CircleShape)
                        .background(if (selected) BatBg else BatCardElevated)
                        .border(
                            width = 1.5.dp,
                            color = if (selected) BatBg else BatGold.copy(alpha = 0.6f),
                            shape = CircleShape
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    val avatarModel = rememberBatImageModel(userAvatarUrl)
                    if (avatarModel != null) {
                        AsyncImage(
                            model = avatarModel,
                            contentDescription = "Perfil",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize().clip(CircleShape)
                        )
                    } else {
                        Text(
                            text = userInitial,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Black,
                            color = if (selected) BatGold else BatText,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                    contentDescription = tab.label,
                    tint = contentColor,
                    modifier = Modifier
                        .size(21.dp)
                        .scale(iconScale)
                )
            }

            if (badgeCount > 0) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = 8.dp, y = (-4).dp)
                        .defaultMinSize(minWidth = 15.dp, minHeight = 15.dp)
                        .clip(CircleShape)
                        .background(if (selected) BatBg else BatRed)
                        .padding(horizontal = 3.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (badgeCount > 99) "99+" else "$badgeCount",
                        fontSize = 8.5.sp,
                        fontWeight = FontWeight.Black,
                        color = if (selected) BatGold else Color.White,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(2.dp))

        // Garantia absoluta anti-quebra de linha ("Questõe / s" eliminado)
        Text(
            text = tab.label,
            fontSize = 10.sp,
            lineHeight = 11.sp,
            letterSpacing = (-0.2).sp,
            fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium,
            color = contentColor,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Ellipsis
        )
    }
}
