package com.financeapp.android.ui.theme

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

val Indigo = Color(0xFF4F46E5)
val IndigoDeep = Color(0xFF3730A3)
val Sky = Color(0xFF0EA5E9)
val Emerald = Color(0xFF10B981)
val Rose = Color(0xFFEF4444)
val Amber = Color(0xFFF59E0B)
val Navy = Color(0xFF000E31)
val NavyCard = Color(0xFF0D1836)
val Ice = Color(0xFFF4F6FB)

private val LightColors = lightColorScheme(
    primary = Indigo,
    onPrimary = Color.White,
    primaryContainer = Color(0xFFE7E5FF),
    onPrimaryContainer = IndigoDeep,
    secondary = Sky,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFDDF3FF),
    onSecondaryContainer = Color(0xFF075985),
    tertiary = Emerald,
    onTertiary = Color.White,
    background = Ice,
    onBackground = Color(0xFF111827),
    surface = Color.White,
    onSurface = Color(0xFF111827),
    surfaceVariant = Color(0xFFEEF1F8),
    onSurfaceVariant = Color(0xFF4B5563),
    outline = Color(0xFFCBD2E1),
    error = Rose,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8B87FF),
    onPrimary = Color(0xFF14103F),
    primaryContainer = Color(0xFF2B2668),
    onPrimaryContainer = Color(0xFFE5E3FF),
    secondary = Color(0xFF5BC8F5),
    onSecondary = Color(0xFF042F3F),
    secondaryContainer = Color(0xFF0B3B52),
    onSecondaryContainer = Color(0xFFD6F1FF),
    tertiary = Color(0xFF4ADE80),
    onTertiary = Color(0xFF052E16),
    background = Color(0xFF070D1F),
    onBackground = Color(0xFFE8ECF8),
    surface = NavyCard,
    onSurface = Color(0xFFE8ECF8),
    surfaceVariant = Color(0xFF18244A),
    onSurfaceVariant = Color(0xFFB4BFDC),
    outline = Color(0xFF33426E),
    error = Color(0xFFFF6B6B),
    onError = Color(0xFF3B0707),
)

private val AppTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 34.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Bold,
        fontSize = 26.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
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
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = FontFamily.SansSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
    ),
)

@Composable
fun FinanceAppTheme(
    themeMode: String = "system",
    content: @Composable () -> Unit,
) {
    val dark = when (themeMode) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        typography = AppTypography,
        content = content,
    )
}
