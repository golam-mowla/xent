package com.xent.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object XentColors {
    val Accent = Color(0xFF18181B)
    val AccentDark = Color(0xFFF4F4F5)
    val OnlineGreen = Color(0xFF1F9D6B)
    val AwayAmber = Color(0xFFF59E0B)
    val BusyRed = Color(0xFFEF4444)

    // Light palette (matches Desktop ChatGPT-minimal palette)
    val LightBg = Color(0xFFFFFFFF)
    val LightSurface = Color(0xFFF6F6F7)
    val LightSurfaceVariant = Color(0xFFE4E4E7)
    val LightText = Color(0xFF18181B)
    val LightTextSecondary = Color(0xFF6B6B73)
    val LightBorder = Color(0xFFE4E4E7)

    // Dark palette
    val DarkBg = Color(0xFF1C1C1F)
    val DarkSurface = Color(0xFF151517)
    val DarkSurfaceVariant = Color(0xFF26262A)
    val DarkText = Color(0xFFF4F4F5)
    val DarkTextSecondary = Color(0xFFA1A1AA)
    val DarkBorder = Color(0xFF38383E)
}

private val LightColors = lightColorScheme(
    primary = XentColors.Accent,
    onPrimary = Color.White,
    background = XentColors.LightBg,
    onBackground = XentColors.LightText,
    surface = XentColors.LightBg,
    onSurface = XentColors.LightText,
    surfaceVariant = XentColors.LightSurface,
    onSurfaceVariant = XentColors.LightTextSecondary,
    outline = XentColors.LightBorder
)

private val DarkColors = darkColorScheme(
    primary = XentColors.AccentDark,
    onPrimary = Color(0xFF18181B),
    background = XentColors.DarkBg,
    onBackground = XentColors.DarkText,
    surface = XentColors.DarkSurface,
    onSurface = XentColors.DarkText,
    surfaceVariant = XentColors.DarkSurfaceVariant,
    onSurfaceVariant = XentColors.DarkTextSecondary,
    outline = XentColors.DarkBorder
)

@Composable
fun XentTheme(themePref: String, content: @Composable () -> Unit) {
    val dark = when (themePref) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) DarkColors else LightColors,
        content = content
    )
}
