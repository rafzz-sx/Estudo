package br.com.batcaverna.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.util.Base64
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.batcaverna.app.R
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage

/**
 * Logo oficial do BatCaverna (mesmo asset oficial da versão Web) com halo dourado sutil.
 */
@Composable
fun BatOfficialLogo(
    size: Dp = 36.dp,
    showGlow: Boolean = true,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.size(width = size * 1.45f, height = size),
        contentAlignment = Alignment.Center
    ) {
        if (showGlow) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                BatGold.copy(alpha = 0.28f),
                                BatGold.copy(alpha = 0.08f),
                                Color.Transparent
                            )
                        )
                    )
            )
        }
        Image(
            painter = painterResource(id = R.drawable.bat_logo),
            contentDescription = "BatCaverna",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 2.dp)
        )
    }
}

/**
 * Marca oficial BatCaverna alinhada ao BatBrand da versão Web.
 */
@Composable
fun BatBrandWordmark(
    logoSize: Dp = 28.dp,
    fontSize: TextUnit = 20.sp,
    showSubtitle: Boolean = false,
    verticalLayout: Boolean = false,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = if (verticalLayout) Alignment.CenterHorizontally else Alignment.Start
    ) {
        if (verticalLayout) {
            BatOfficialLogo(size = logoSize, showGlow = true)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Black)) {
                        append("Bat")
                    }
                    withStyle(SpanStyle(color = BatGold, fontWeight = FontWeight.Black)) {
                        append("Caverna")
                    }
                },
                fontSize = fontSize,
                letterSpacing = (-0.4).sp,
                maxLines = 1,
                softWrap = false
            )
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BatOfficialLogo(size = logoSize, showGlow = true)
                Text(
                    text = buildAnnotatedString {
                        withStyle(SpanStyle(color = Color.White, fontWeight = FontWeight.Black)) {
                            append("Bat")
                        }
                        withStyle(SpanStyle(color = BatGold, fontWeight = FontWeight.Black)) {
                            append("Caverna")
                        }
                    },
                    fontSize = fontSize,
                    letterSpacing = (-0.4).sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }

        if (showSubtitle) {
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "CENTRAL DE CONCURSOS MILITARES & ENEM",
                fontSize = 10.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.6.sp,
                color = BatTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Resolve com segurança qualquer URL de mídia da plataforma BatCaverna para o Coil:
 * - Suporta `data:image/...;base64,...` (decodificando em ByteArray memoizado para Coil 2.6)
 * - Suporta caminhos relativos `/images/...` (prefixando a origem oficial)
 * - Suporta URLs completas `https://` / `http://`
 */
@Composable
fun rememberBatImageModel(rawUrl: String?): Any? {
    return remember(rawUrl) {
        val url = rawUrl?.trim()
        if (url.isNullOrBlank()) {
            null
        } else if (url.startsWith("data:image/", ignoreCase = true)) {
            val commaIdx = url.indexOf(',')
            if (commaIdx > 0 && commaIdx < url.length - 1) {
                runCatching {
                    Base64.decode(url.substring(commaIdx + 1), Base64.DEFAULT)
                }.getOrNull()
            } else {
                null
            }
        } else if (url.startsWith("https://", ignoreCase = true) || url.startsWith("http://", ignoreCase = true)) {
            url
        } else if (url.startsWith("/")) {
            "https://estudo-tan.vercel.app$url"
        } else {
            null
        }
    }
}

/**
 * Barra superior unificada do aplicativo: Logo Oficial BatCaverna + Indicador Anti-Farm de Estudo + Sino.
 *
 * Assim como no site (StudySessionWidget.tsx), NÃO existe botão manual para "farmar" minutos
 * sem estudar: o cronômetro só ativa automaticamente em telas de estudo reais e pausa ao sair
 * da tela, ficar 2 min ocioso ou minimizar o app.
 */
@Composable
fun BatAppTopBar(
    unreadNotifications: Int,
    studySessionActive: Boolean,
    studyPaused: Boolean,
    isInStudyRoute: Boolean,
    studySeconds: Long,
    sincroniaAtiva: Boolean = false,
    onStudyBadgeClick: () -> Unit,
    onOpenNotifications: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "study_pulse")
    val pulseAlpha by pulseTransition.animateFloat(
        initialValue = 0.4f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(850), RepeatMode.Reverse),
        label = "pulse_alpha"
    )

    val contandoAgora = studySessionActive && !studyPaused && isInStudyRoute

    Surface(
        color = BatBg.copy(alpha = 0.96f),
        border = BorderStroke(0.5.dp, BatBorder.copy(alpha = 0.55f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .statusBarsPadding()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            BatBrandWordmark(logoSize = 24.dp, fontSize = 19.sp)

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Badge fiel ao StudySessionBadge da Web (sem botão manual de farm)
                Surface(
                    shape = CircleShape,
                    color = when {
                        contandoAgora && sincroniaAtiva -> BatGoldSoft
                        contandoAgora -> BatGreenSoft
                        studySessionActive -> BatAmberSoft
                        else -> BatCard
                    },
                    border = BorderStroke(
                        1.dp,
                        when {
                            contandoAgora && sincroniaAtiva -> BatGold.copy(alpha = 0.7f)
                            contandoAgora -> BatGreen.copy(alpha = 0.65f)
                            studySessionActive -> BatAmber.copy(alpha = 0.55f)
                            else -> BatBorder
                        }
                    ),
                    modifier = Modifier.clickable(onClick = onStudyBadgeClick)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        when {
                            contandoAgora -> {
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .alpha(pulseAlpha)
                                        .clip(CircleShape)
                                        .background(if (sincroniaAtiva) BatGold else BatGreen)
                                )
                                Text(
                                    text = formatarCronometro(studySeconds),
                                    fontSize = 12.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (sincroniaAtiva) BatGold else BatGreen,
                                    maxLines = 1,
                                    softWrap = false
                                )
                                Icon(
                                    imageVector = Icons.Rounded.Pause,
                                    contentDescription = "Pausar estudo",
                                    tint = BatTextSecondary,
                                    modifier = Modifier.size(13.dp)
                                )
                            }
                            studySessionActive -> {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Retomar em tela de estudo",
                                    tint = BatAmber,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (isInStudyRoute) "Pausado" else "Fora da Trilha",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BatAmber,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            else -> {
                                Icon(
                                    imageVector = Icons.Rounded.Explore,
                                    contentDescription = "Ir para Trilhas",
                                    tint = BatGold,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Trilhas",
                                    fontSize = 11.5.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = BatText,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Sino de Notificações com badge numérico
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(BatCard)
                        .clickable(onClick = onOpenNotifications),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (unreadNotifications > 0) {
                            Icons.Rounded.Notifications
                        } else {
                            Icons.Rounded.NotificationsNone
                        },
                        contentDescription = "Notificações",
                        tint = if (unreadNotifications > 0) BatGold else BatTextSecondary,
                        modifier = Modifier.size(21.dp)
                    )
                    if (unreadNotifications > 0) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(top = 4.dp, end = 4.dp)
                                .defaultMinSize(minWidth = 17.dp, minHeight = 17.dp)
                                .clip(CircleShape)
                                .background(BatRed)
                                .padding(horizontal = 4.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (unreadNotifications > 99) "99+" else "$unreadNotifications",
                                color = Color.White,
                                fontSize = 9.sp,
                                fontWeight = FontWeight.Black,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

fun formatarCronometro(segundos: Long): String {
    val h = segundos / 3600
    val m = (segundos % 3600) / 60
    val s = segundos % 60
    return if (h > 0) {
        "%d:%02d:%02d".format(h, m, s)
    } else {
        "%02d:%02d".format(m, s)
    }
}

/**
 * Converte notação LaTeX comum em provas militares/ENEM para texto Unicode limpo e nativo
 * (renderização instantânea a 60/120fps sem WebView).
 */
fun formatarMatematicaNativa(bruto: String?): String {
    if (bruto.isNullOrBlank()) return ""
    var s = bruto
        .replace("\\\\", "\\")
        .replace("\\left", "")
        .replace("\\right", "")
        .replace("\\displaystyle", "")
        .replace("\\,", " ")
        .replace("\\;", " ")
        .replace("\\quad", "  ")

    // Frações simples \frac{a}{b} -> (a)/(b) ou a/b
    val fracRegex = Regex("""\\frac\{([^{}]+)\}\{([^{}]+)\}""")
    repeat(3) {
        s = fracRegex.replace(s) { m ->
            val num = m.groupValues[1].trim()
            val den = m.groupValues[2].trim()
            if (num.length <= 3 && den.length <= 3) "$num/$den" else "($num)/($den)"
        }
    }

    // Raízes \sqrt[n]{x} e \sqrt{x}
    s = Regex("""\\sqrt\[3\]\{([^{}]+)\}""").replace(s) { "∛(${it.groupValues[1]})" }
    s = Regex("""\\sqrt\{([^{}]+)\}""").replace(s) { m ->
        val inner = m.groupValues[1].trim()
        if (inner.length <= 3) "√$inner" else "√($inner)"
    }

    // Texto dentro de math \text{...} / \mathrm{...} / \operatorname{...}
    s = Regex("""\\(?:text|mathrm|mathbf|mathit|operatorname)\{([^{}]+)\}""").replace(s) { it.groupValues[1] }

    // Símbolos gregos e operadores
    val substituicoes = listOf(
        "\\cdot" to "·",
        "\\times" to "×",
        "\\div" to "÷",
        "\\pm" to "±",
        "\\mp" to "∓",
        "\\leq" to "≤",
        "\\le" to "≤",
        "\\geq" to "≥",
        "\\ge" to "≥",
        "\\neq" to "≠",
        "\\approx" to "≈",
        "\\equiv" to "≡",
        "\\infty" to "∞",
        "\\Rightarrow" to "⇒",
        "\\implies" to "⇒",
        "\\Leftrightarrow" to "⇔",
        "\\iff" to "⇔",
        "\\rightarrow" to "→",
        "\\to" to "→",
        "\\degree" to "°",
        "\\circ" to "°",
        "\\alpha" to "α",
        "\\beta" to "β",
        "\\gamma" to "γ",
        "\\delta" to "δ",
        "\\Delta" to "Δ",
        "\\theta" to "θ",
        "\\lambda" to "λ",
        "\\mu" to "μ",
        "\\pi" to "π",
        "\\rho" to "ρ",
        "\\sigma" to "σ",
        "\\Sigma" to "Σ",
        "\\phi" to "φ",
        "\\omega" to "ω",
        "\\Omega" to "Ω",
        "\\in" to "∈",
        "\\notin" to "∉",
        "\\subset" to "⊂",
        "\\cup" to "∪",
        "\\cap" to "∩",
        "\\forall" to "∀",
        "\\exists" to "∃",
        "\\sen" to "sen",
        "\\sin" to "sen",
        "\\cos" to "cos",
        "\\tan" to "tg",
        "\\tg" to "tg",
        "\\log" to "log",
        "\\ln" to "ln"
    )
    for ((k, v) in substituicoes) {
        s = s.replace(k, v)
    }

    // Potências comuns ^{2}, ^2, ^{3}, ^3, ^{-1}
    s = s.replace("^{2}", "²").replace("^2", "²")
        .replace("^{3}", "³").replace("^3", "³")
        .replace("^{0}", "⁰").replace("^{1}", "¹")
        .replace("^{-1}", "⁻¹").replace("^{-2}", "⁻²")
        .replace("^{\\circ}", "°").replace("^\\circ", "°")

    // Remove delimitadores $ e $$ sem destruir R$ / US$
    s = s.replace("$$", "")
    s = Regex("""(?<![RUru])\$([^$]+)\$""").replace(s) { it.groupValues[1] }

    return s.trim()
}

/**
 * Feedback tátil real do Android ao responder questões ou ganhar XP.
 */
fun vibrarTatil(context: Context, sucesso: Boolean) {
    try {
        val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val vm = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            vm?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        } ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val effect = if (sucesso) {
                VibrationEffect.createOneShot(32, VibrationEffect.DEFAULT_AMPLITUDE)
            } else {
                VibrationEffect.createWaveform(longArrayOf(0, 40, 45, 55), -1)
            }
            vibrator.vibrate(effect)
        } else {
            @Suppress("DEPRECATION")
            vibrator.vibrate(if (sucesso) 30L else 90L)
        }
    } catch (_: Exception) {
        // Silencioso se o aparelho não possuir motor de vibração
    }
}

fun formatarTempoEstudo(segundos: Long): String {
    val totalMin = segundos / 60
    val horas = totalMin / 60
    val mins = totalMin % 60
    return when {
        horas > 0 -> "${horas}h ${mins}m"
        totalMin > 0 -> "${totalMin}min"
        else -> "0min"
    }
}

@Composable
fun BatSurfaceCard(
    modifier: Modifier = Modifier,
    borderColor: Color = BatBorder,
    containerColor: Color = BatCard,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val baseModifier = if (onClick != null) modifier.clickable(onClick = onClick) else modifier
    Surface(
        modifier = baseModifier,
        shape = RoundedCornerShape(18.dp),
        color = containerColor,
        border = BorderStroke(1.dp, borderColor)
    ) {
        Column(modifier = Modifier.padding(16.dp), content = content)
    }
}

@Composable
fun StatBadge(
    label: String,
    value: String,
    accent: Color = BatGold,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        color = BatCard,
        border = BorderStroke(1.dp, BatBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = BatTextMuted,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
fun FiguraQuestaoNativa(
    imageUrl: String?,
    descricao: String?
) {
    val imageModel = rememberBatImageModel(imageUrl)
    if (imageModel == null) {
        if (!descricao.isNullOrBlank()) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                color = BatBgSecondary,
                border = BorderStroke(1.dp, BatBorder)
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = "DESCRIÇÃO DA FIGURA DA PROVA",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Black,
                        color = BatGold
                    )
                    Text(
                        text = formatarMatematicaNativa(descricao),
                        fontSize = 12.sp,
                        lineHeight = 18.sp,
                        color = BatTextSecondary
                    )
                }
            }
        }
        return
    }
    var ampliada by remember { mutableStateOf(false) }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = BatBgSecondary,
        border = BorderStroke(1.dp, BatBorder)
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(BatCard)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "FIGURA OFICIAL DA PROVA",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = BatGold
                )
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(BatGoldSoft)
                        .clickable { ampliada = true }
                        .padding(horizontal = 8.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ZoomIn,
                        contentDescription = "Ampliar",
                        tint = BatGold,
                        modifier = Modifier.size(14.dp)
                    )
                    Text("Ampliar", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = BatGold)
                }
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.White)
                    .clickable { ampliada = true }
                    .padding(10.dp),
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = descricao ?: "Figura da questão",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 120.dp, max = 300.dp)
                )
            }
        }
    }

    if (ampliada) {
        FullScreenZoomImageDialog(
            imageModel = imageModel,
            descricao = descricao,
            onDismiss = { ampliada = false }
        )
    }
}

@Composable
fun FullScreenZoomImageDialog(
    imageModel: Any,
    descricao: String?,
    onDismiss: () -> Unit
) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xEE050508))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 4f)
                            offset = if (scale > 1f) {
                                Offset(
                                    (offset.x + pan.x).coerceIn(-600f, 600f),
                                    (offset.y + pan.y).coerceIn(-600f, 600f)
                                )
                            } else {
                                Offset.Zero
                            }
                        }
                    },
                contentAlignment = Alignment.Center
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = descricao ?: "Figura ampliada",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color.White)
                        .graphicsLayer(
                            scaleX = scale,
                            scaleY = scale,
                            translationX = offset.x,
                            translationY = offset.y
                        )
                )
            }

            IconButton(
                onClick = onDismiss,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(18.dp)
                    .clip(CircleShape)
                    .background(BatCard)
            ) {
                Icon(Icons.Rounded.Close, contentDescription = "Fechar", tint = BatGold)
            }

            Text(
                text = "Faça pinça com dois dedos para dar zoom",
                fontSize = 12.sp,
                color = BatTextSecondary,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 24.dp)
            )
        }
    }
}
