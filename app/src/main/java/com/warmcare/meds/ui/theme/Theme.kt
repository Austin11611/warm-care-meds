package com.warmcare.meds.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

data class WarmCareColors(
    val isDark: Boolean,
    val canvas: Color,
    val surface: Color,
    val elevated: Color,
    val border: Color,
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val etoposide: Color,
    val etoposideSoft: Color,
    val fentanyl: Color,
    val fentanylSoft: Color,
    val blood: Color,
    val bloodSoft: Color,
    val sage: Color,
    val sageSoft: Color,
    val rose: Color,
    val roseSoft: Color
)

private val LightWarmCareColors = WarmCareColors(
    isDark = false,
    canvas = LinenCanvasLight,
    surface = LinenSurfaceLight,
    elevated = LinenElevatedLight,
    border = LinenBorderLight,
    inkPrimary = InkPrimaryLight,
    inkSecondary = InkSecondaryLight,
    inkMuted = InkMutedLight,
    etoposide = EtoposideTerracotta,
    etoposideSoft = EtoposideSoftLight,
    fentanyl = FentanylPlum,
    fentanylSoft = FentanylSoftLight,
    blood = BloodAmber,
    bloodSoft = BloodSoftLight,
    sage = SageSuccess,
    sageSoft = SageSoftLight,
    rose = RoseAlert,
    roseSoft = RoseSoftLight
)

private val DarkWarmCareColors = WarmCareColors(
    isDark = true,
    canvas = LampCanvasDark,
    surface = LampSurfaceDark,
    elevated = LampElevatedDark,
    border = LampBorderDark,
    inkPrimary = InkPrimaryDark,
    inkSecondary = InkSecondaryDark,
    inkMuted = InkMutedDark,
    etoposide = Color(0xFFE08762),
    etoposideSoft = EtoposideSoftDark,
    fentanyl = Color(0xFFB394D4),
    fentanylSoft = FentanylSoftDark,
    blood = Color(0xFFE0A453),
    bloodSoft = BloodSoftDark,
    sage = Color(0xFF72B092),
    sageSoft = SageSoftDark,
    rose = Color(0xFFE57878),
    roseSoft = RoseSoftDark
)

val LocalWarmCareColors = staticCompositionLocalOf { LightWarmCareColors }

private val WarmCareTypography = Typography(
    headlineMedium = TextStyle(fontSize = 26.sp, lineHeight = 34.sp, fontWeight = FontWeight.Bold),
    headlineSmall = TextStyle(fontSize = 21.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold),
    titleLarge = TextStyle(fontSize = 18.sp, lineHeight = 25.sp, fontWeight = FontWeight.Bold),
    titleMedium = TextStyle(fontSize = 16.sp, lineHeight = 22.sp, fontWeight = FontWeight.SemiBold),
    bodyLarge = TextStyle(fontSize = 15.sp, lineHeight = 22.sp, fontWeight = FontWeight.Normal),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp, fontWeight = FontWeight.Normal),
    bodySmall = TextStyle(fontSize = 12.sp, lineHeight = 17.sp, fontWeight = FontWeight.Normal),
    labelLarge = TextStyle(fontSize = 14.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold),
    labelMedium = TextStyle(fontSize = 12.sp, lineHeight = 16.sp, fontWeight = FontWeight.Medium),
    labelSmall = TextStyle(fontSize = 11.sp, lineHeight = 14.sp, fontWeight = FontWeight.Medium)
)

@Composable
fun WarmCareTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val palette = if (darkTheme) DarkWarmCareColors else LightWarmCareColors
    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = palette.etoposide,
            onPrimary = Color(0xFF1A120E),
            secondary = palette.fentanyl,
            tertiary = palette.sage,
            background = palette.canvas,
            surface = palette.surface,
            surfaceVariant = palette.elevated,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.border
        )
    } else {
        lightColorScheme(
            primary = palette.etoposide,
            onPrimary = Color.White,
            secondary = palette.fentanyl,
            tertiary = palette.sage,
            background = palette.canvas,
            surface = palette.surface,
            surfaceVariant = palette.elevated,
            onBackground = palette.inkPrimary,
            onSurface = palette.inkPrimary,
            onSurfaceVariant = palette.inkSecondary,
            outline = palette.border
        )
    }

    CompositionLocalProvider(LocalWarmCareColors provides palette) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = WarmCareTypography,
            content = content
        )
    }
}
