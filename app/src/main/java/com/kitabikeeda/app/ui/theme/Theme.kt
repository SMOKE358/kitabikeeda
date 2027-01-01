package com.kitabikeeda.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Parchment = Color(0xFFFAF5EC)
val ParchmentSoft = Color(0xFFF3ECE0)
val ParchmentCard = Color(0xFFFFFCF7)
val Espresso = Color(0xFF2A1F1A)
val WarmMuted = Color(0xFF726155)
val Terracotta = Color(0xFFB85D3B)
val TerracottaContainer = Color(0xFFF4DDD2)
val Sage = Color(0xFF56785A)
val SageContainer = Color(0xFFDFEADF)
val SandBorder = Color(0xFFE3D8C8)

val NightBg = Color(0xFF171310)
val NightSurface = Color(0xFF221C18)
val NightCard = Color(0xFF2B231E)
val NightInk = Color(0xFFF0E7DC)
val NightMuted = Color(0xFFB0A295)
val NightTerracotta = Color(0xFFDC8662)
val NightTerracottaContainer = Color(0xFF4F2B1D)
val NightBorder = Color(0xFF3E332B)

private val LightColors = lightColorScheme(
    primary = Terracotta,
    onPrimary = Color.White,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = Color(0xFF431C0E),
    secondary = Sage,
    onSecondary = Color.White,
    secondaryContainer = SageContainer,
    onSecondaryContainer = Color(0xFF1D3320),
    background = Parchment,
    onBackground = Espresso,
    surface = Parchment,
    onSurface = Espresso,
    surfaceVariant = ParchmentSoft,
    onSurfaceVariant = WarmMuted,
    surfaceContainerLowest = ParchmentCard,
    surfaceContainerLow = ParchmentSoft,
    surfaceContainer = Color(0xFFEDE4D6),
    surfaceContainerHigh = Color(0xFFE7DCCB),
    outline = SandBorder,
    outlineVariant = Color(0xFFECE2D4),
)

private val DarkColors = darkColorScheme(
    primary = NightTerracotta,
    onPrimary = Color(0xFF2A120A),
    primaryContainer = NightTerracottaContainer,
    onPrimaryContainer = Color(0xFFFAD8CA),
    secondary = Color(0xFF8AB18E),
    onSecondary = Color(0xFF132415),
    secondaryContainer = Color(0xFF293B2B),
    onSecondaryContainer = Color(0xFFCDE2CF),
    background = NightBg,
    onBackground = NightInk,
    surface = NightBg,
    onSurface = NightInk,
    surfaceVariant = NightSurface,
    onSurfaceVariant = NightMuted,
    surfaceContainerLowest = NightBg,
    surfaceContainerLow = NightSurface,
    surfaceContainer = NightCard,
    surfaceContainerHigh = Color(0xFF352B25),
    outline = NightBorder,
    outlineVariant = Color(0xFF332A23),
)

private val KitabikeedaTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 30.sp,
        lineHeight = 36.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
    ),
    headlineSmall = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.Serif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 18.sp,
        lineHeight = 24.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 19.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.2.sp,
    ),
)

@Composable
fun KitabikeedaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = KitabikeedaTypography,
        content = content,
    )
}
