package ru.chitatelsky.dnevnik.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ru.chitatelsky.dnevnik.R
import ru.chitatelsky.dnevnik.data.model.ThemeMode

val Lora = FontFamily(
    Font(R.font.lora_regular, FontWeight.Normal),
    Font(R.font.lora_semibold, FontWeight.SemiBold),
    Font(R.font.lora_bold, FontWeight.Bold),
)

val Manrope = FontFamily(
    Font(R.font.manrope_regular, FontWeight.Normal),
    Font(R.font.manrope_medium, FontWeight.Medium),
    Font(R.font.manrope_semibold, FontWeight.SemiBold),
    Font(R.font.manrope_bold, FontWeight.Bold),
)

@Immutable
data class DiaryPalette(
    val background: Color,
    val backgroundWarm: Color,
    val card: Color,
    val cardWarm: Color,
    val ink: Color,
    val inkSoft: Color,
    val inkFaint: Color,
    val green: Color,
    val greenDeep: Color,
    val greenSoft: Color,
    val greenPale: Color,
    val gold: Color,
    val goldSoft: Color,
    val lavender: Color,
    val lavenderSoft: Color,
    val orange: Color,
    val terracotta: Color,
    val border: Color,
    val divider: Color,
    val danger: Color,
    val dangerSoft: Color,
    val shadow: Color,
    val heroCream: Color,
    val onGreen: Color,
    val starEmpty: Color,
)

private val LightPalette = DiaryPalette(
    background = Color(0xFFF7F1E4),
    backgroundWarm = Color(0xFFF1E7D6),
    card = Color(0xFFFFFCF6),
    cardWarm = Color(0xFFFBF3E5),
    ink = Color(0xFF2E2924),
    inkSoft = Color(0xFF6D6259),
    inkFaint = Color(0xFF9A8E82),
    green = Color(0xFF2D6843),
    greenDeep = Color(0xFF1F4D33),
    greenSoft = Color(0xFFB7D3B2),
    greenPale = Color(0xFFE3EEE0),
    gold = Color(0xFFD5A146),
    goldSoft = Color(0xFFF5E5BE),
    lavender = Color(0xFF7B7FAE),
    lavenderSoft = Color(0xFFE8E8F4),
    orange = Color(0xFFD28758),
    terracotta = Color(0xFFB76552),
    border = Color(0xFFE5DAC8),
    divider = Color(0xFFECE2D3),
    danger = Color(0xFFB3453E),
    dangerSoft = Color(0xFFF8E0DC),
    shadow = Color(0x1A423120),
    heroCream = Color(0xFFF0DFC1),
    onGreen = Color(0xFFFFFFFF),
    starEmpty = Color(0xFFD9CEBD),
)

private val DarkPalette = DiaryPalette(
    background = Color(0xFF111713),
    backgroundWarm = Color(0xFF18201A),
    card = Color(0xFF1B241E),
    cardWarm = Color(0xFF202921),
    ink = Color(0xFFF3EBDD),
    inkSoft = Color(0xFFB9B3A6),
    inkFaint = Color(0xFF8B9188),
    green = Color(0xFF9CCEA6),
    greenDeep = Color(0xFFC1E3C7),
    greenSoft = Color(0xFF365642),
    greenPale = Color(0xFF263B2E),
    gold = Color(0xFFE4B55F),
    goldSoft = Color(0xFF493C27),
    lavender = Color(0xFFB6B8E1),
    lavenderSoft = Color(0xFF32344A),
    orange = Color(0xFFE3A077),
    terracotta = Color(0xFFD98E7D),
    border = Color(0xFF334038),
    divider = Color(0xFF2C3831),
    danger = Color(0xFFF09990),
    dangerSoft = Color(0xFF492B29),
    shadow = Color(0x40000000),
    heroCream = Color(0xFF2A2F25),
    onGreen = Color(0xFF0F2F1D),
    starEmpty = Color(0xFF4B554E),
)

val LocalDiaryPalette = staticCompositionLocalOf { LightPalette }

object DiaryTheme {
    val palette: DiaryPalette
        @Composable get() = LocalDiaryPalette.current
}

private val LightColors = lightColorScheme(
    primary = LightPalette.green,
    onPrimary = Color.White,
    primaryContainer = LightPalette.greenPale,
    onPrimaryContainer = LightPalette.greenDeep,
    secondary = Color(0xFF996E36),
    onSecondary = Color.White,
    secondaryContainer = LightPalette.goldSoft,
    onSecondaryContainer = Color(0xFF49330D),
    tertiary = LightPalette.lavender,
    onTertiary = Color.White,
    background = LightPalette.background,
    onBackground = LightPalette.ink,
    surface = LightPalette.card,
    onSurface = LightPalette.ink,
    surfaceVariant = LightPalette.cardWarm,
    onSurfaceVariant = LightPalette.inkSoft,
    outline = LightPalette.border,
    outlineVariant = LightPalette.divider,
    error = LightPalette.danger,
    errorContainer = LightPalette.dangerSoft,
)

private val DarkColors = darkColorScheme(
    primary = DarkPalette.green,
    onPrimary = DarkPalette.onGreen,
    primaryContainer = DarkPalette.greenPale,
    onPrimaryContainer = DarkPalette.greenDeep,
    secondary = DarkPalette.gold,
    onSecondary = Color(0xFF3B2A0C),
    secondaryContainer = DarkPalette.goldSoft,
    onSecondaryContainer = Color(0xFFF6DDA8),
    tertiary = DarkPalette.lavender,
    onTertiary = Color(0xFF242640),
    background = DarkPalette.background,
    onBackground = DarkPalette.ink,
    surface = DarkPalette.card,
    onSurface = DarkPalette.ink,
    surfaceVariant = DarkPalette.cardWarm,
    onSurfaceVariant = DarkPalette.inkSoft,
    outline = DarkPalette.border,
    outlineVariant = DarkPalette.divider,
    error = DarkPalette.danger,
    errorContainer = DarkPalette.dangerSoft,
)

private val DiaryTypography = Typography(
    displayLarge = TextStyle(fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 34.sp, lineHeight = 40.sp, letterSpacing = (-0.3).sp),
    displayMedium = TextStyle(fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp, letterSpacing = (-0.2).sp),
    headlineLarge = TextStyle(fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 27.sp, lineHeight = 32.sp, letterSpacing = (-0.2).sp),
    headlineMedium = TextStyle(fontFamily = Lora, fontWeight = FontWeight.Bold, fontSize = 23.sp, lineHeight = 28.sp),
    headlineSmall = TextStyle(fontFamily = Lora, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 25.sp),
    titleLarge = TextStyle(fontFamily = Lora, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 23.sp),
    titleMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    titleSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 18.sp),
    bodyLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 22.sp),
    bodyMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 19.sp),
    bodySmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Manrope, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 14.sp),
)

private val DiaryShapes = Shapes(
    extraSmall = androidx.compose.foundation.shape.RoundedCornerShape(8.dp),
    small = androidx.compose.foundation.shape.RoundedCornerShape(12.dp),
    medium = androidx.compose.foundation.shape.RoundedCornerShape(18.dp),
    large = androidx.compose.foundation.shape.RoundedCornerShape(24.dp),
    extraLarge = androidx.compose.foundation.shape.RoundedCornerShape(30.dp),
)

@Composable
fun ReaderDiaryTheme(mode: ThemeMode, content: @Composable () -> Unit) {
    val dark = when (mode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val palette = if (dark) DarkPalette else LightPalette
    CompositionLocalProvider(LocalDiaryPalette provides palette) {
        MaterialTheme(
            colorScheme = if (dark) DarkColors else LightColors,
            typography = DiaryTypography,
            shapes = DiaryShapes,
            content = content,
        )
    }
}
