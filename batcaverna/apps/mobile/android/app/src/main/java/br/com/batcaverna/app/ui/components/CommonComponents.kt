package br.com.batcaverna.app.ui.components

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ZoomIn
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import br.com.batcaverna.app.ui.theme.*
import coil.compose.AsyncImage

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
        shape = RoundedCornerShape(14.dp),
        color = BatCard,
        border = BorderStroke(1.dp, BatBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = label.uppercase(),
                style = MaterialTheme.typography.labelSmall,
                color = BatTextMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = value,
                fontSize = 20.sp,
                fontWeight = FontWeight.Black,
                color = accent,
                maxLines = 1
            )
        }
    }
}

@Composable
fun FiguraQuestaoNativa(
    imageUrl: String?,
    descricao: String?
) {
    if (imageUrl.isNullOrBlank()) return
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
                    text = "🖼️ FIGURA OFICIAL DA PROVA",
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
                    model = imageUrl,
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
            imageUrl = imageUrl,
            descricao = descricao,
            onDismiss = { ampliada = false }
        )
    }
}

@Composable
fun FullScreenZoomImageDialog(
    imageUrl: String,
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
                    model = imageUrl,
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
