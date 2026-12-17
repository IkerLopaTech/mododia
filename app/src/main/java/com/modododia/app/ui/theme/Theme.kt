package com.modododia.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.modododia.app.EstadoDia

// Paleta Kawaii Pastel Aconchegante (Flat / Limpo)
val CreamBackground = Color(0xFFFDF7F2)
val CardSurface = Color(0xFFFFFDFB)
val CardSurfaceMuted = Color(0xFFF8F1EB)
val CardBorder = Color(0xFFE7D9CE)
val CardBorderStrong = Color(0xFFD9C6B8)

val CoralPrimary = Color(0xFFF08A82)
val CoralSoft = Color(0xFFFDECEC)
val CoralBorder = Color(0xFFEFA9A3)

val LavenderSoft = Color(0xFFEFEAF9)
val LavenderBorder = Color(0xFFC9BEE8)
val LavenderAccent = Color(0xFF7D70B2)

val MintSoft = Color(0xFFE7F4EE)
val MintBorder = Color(0xFFB3DAC8)
val MintAccent = Color(0xFF4F8E74)

val ButterSoft = Color(0xFFFFF4D8)
val ButterBorder = Color(0xFFECD193)

val TextPrimary = Color(0xFF4A3831)
val TextSecondary = Color(0xFF8B746A)
val TextMuted = Color(0xFFB29E95)

// Paleta dos Estados de Humor (alinhada às ilustrações)
val NaoSilabicoBg = Color(0xFFEDEAF8)
val NaoSilabicoBorder = Color(0xFFB7AFE0)
val NaoSilabicoAccent = Color(0xFF6F63A8)

val MonossilabicoBg = Color(0xFFFFF3D6)
val MonossilabicoBorder = Color(0xFFE5C37A)
val MonossilabicoAccent = Color(0xFFA87828)

val TagarelaBg = Color(0xFFFCE6E6)
val TagarelaBorder = Color(0xFFEA9F9C)
val TagarelaAccent = Color(0xFFC8615C)

data class MoodPalette(
    val bg: Color,
    val border: Color,
    val pillBg: Color,
    val accent: Color
)

fun moodPalette(estado: EstadoDia?): MoodPalette = when (estado) {
    EstadoDia.NAO_SILABICO -> MoodPalette(
        bg = NaoSilabicoBg,
        border = NaoSilabicoBorder,
        pillBg = Color(0xFFE2DDF5),
        accent = NaoSilabicoAccent
    )
    EstadoDia.MONOSSILABICO -> MoodPalette(
        bg = MonossilabicoBg,
        border = MonossilabicoBorder,
        pillBg = Color(0xFFFCE9BF),
        accent = MonossilabicoAccent
    )
    EstadoDia.TAGARELA -> MoodPalette(
        bg = TagarelaBg,
        border = TagarelaBorder,
        pillBg = Color(0xFFFAD7D7),
        accent = TagarelaAccent
    )
    null -> MoodPalette(
        bg = CardSurface,
        border = CardBorder,
        pillBg = CardSurfaceMuted,
        accent = TextSecondary
    )
}

private val PastelColorScheme = lightColorScheme(
    primary = CoralPrimary,
    onPrimary = Color.White,
    primaryContainer = CoralSoft,
    onPrimaryContainer = TextPrimary,
    secondary = LavenderAccent,
    onSecondary = Color.White,
    secondaryContainer = LavenderSoft,
    onSecondaryContainer = TextPrimary,
    tertiary = MintAccent,
    tertiaryContainer = MintSoft,
    background = CreamBackground,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    surfaceVariant = CardSurfaceMuted,
    onSurfaceVariant = TextSecondary,
    outline = CardBorder,
    outlineVariant = CardBorder
)

val PastelTypography = Typography(
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp,
        color = TextPrimary
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
        letterSpacing = (-0.2).sp,
        color = TextPrimary
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        color = TextPrimary
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        color = TextPrimary
    ),
    bodySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        color = TextSecondary
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        letterSpacing = 0.1.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        letterSpacing = 0.1.sp
    )
)

@Composable
fun ModoDoDiaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = PastelColorScheme,
        typography = PastelTypography,
        content = content
    )
}
