package br.com.batcaverna.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Paleta Oficial BatCaverna — alinhada 1:1 ao Design System Web (globals.css)
val BatBg = Color(0xFF0B0B0F)
val BatBgSecondary = Color(0xFF121218)
val BatCard = Color(0xFF16161E)
val BatCardElevated = Color(0xFF1E1E28)
val BatBorder = Color(0xFF2A2A35)
val BatDockSurface = Color(0xF014141E)
val BatDockBorder = Color(0xFF2F2F42)
val BatGold = Color(0xFFF5C518)
val BatGoldSoft = Color(0x22F5C518)
val BatGoldDark = Color(0xFFEAB308)
val BatText = Color(0xFFF5F5F7)
val BatTextSecondary = Color(0xFFA1A1B5)
val BatTextMuted = Color(0xFF6B7280)
val BatGreen = Color(0xFF22C55E)
val BatGreenSoft = Color(0x2222C55E)
val BatRed = Color(0xFFEF4444)
val BatRedSoft = Color(0x22EF4444)
val BatBlue = Color(0xFF38BDF8)
val BatBlueSoft = Color(0x2238BDF8)
val BatAmber = Color(0xFFF59E0B)
val BatAmberSoft = Color(0x22F59E0B)
val BatPurple = Color(0xFFA855F7)
val BatPurpleSoft = Color(0x22A855F7)

private val BatDarkColorScheme = darkColorScheme(
    primary = BatGold,
    onPrimary = Color(0xFF0B0B0F),
    primaryContainer = BatGoldSoft,
    onPrimaryContainer = BatGold,
    secondary = BatBlue,
    onSecondary = Color(0xFF0B0B0F),
    background = BatBg,
    onBackground = BatText,
    surface = BatCard,
    onSurface = BatText,
    surfaceVariant = BatCardElevated,
    onSurfaceVariant = BatTextSecondary,
    outline = BatBorder,
    error = BatRed,
    onError = Color.White,
)

private val BatTypography = Typography(
    headlineLarge = TextStyle(
        fontWeight = FontWeight.Black,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.5).sp,
        color = BatText
    ),
    headlineMedium = TextStyle(
        fontWeight = FontWeight.ExtraBold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.3).sp,
        color = BatText
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
        color = BatText
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        color = BatText
    ),
    bodyLarge = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        color = BatText
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
        color = BatTextSecondary
    ),
    labelLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        color = BatText
    ),
    labelSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.5.sp,
        color = BatTextMuted
    )
)

private val BatShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp)
)

@Composable
fun BatCavernaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = BatDarkColorScheme,
        typography = BatTypography,
        shapes = BatShapes,
        content = content
    )
}
