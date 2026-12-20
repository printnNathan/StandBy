package com.standby.clock.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val OledBlack = Color(0xFF000000)
val SurfaceCard = Color(0xFF141416)
val SurfaceCardElevated = Color(0xFF1C1C1F)
val HairlineBorder = Color(0x1AFFFFFF)
val TextPrimary = Color(0xFFF5F5F7)
val TextSecondary = Color(0xFF98989F)
val AppleCoral = Color(0xFFFF6B35)
val AppleBlue = Color(0xFF0A84FF)
val AppleGreen = Color(0xFF30D158)
val NightCrimson = Color(0xFFFF2B2B)

private val StandByDarkScheme = darkColorScheme(
    primary = AppleCoral,
    onPrimary = Color.Black,
    secondary = AppleBlue,
    onSecondary = Color.White,
    tertiary = AppleGreen,
    background = OledBlack,
    onBackground = TextPrimary,
    surface = SurfaceCard,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceCardElevated,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder
)

val StandByTypography = Typography(
    displayLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 56.sp,
        letterSpacing = (-1.5).sp
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        letterSpacing = (-0.3).sp
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        letterSpacing = 0.4.sp
    )
)

@Composable
fun StandByTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = StandByDarkScheme,
        typography = StandByTypography,
        content = content
    )
}
