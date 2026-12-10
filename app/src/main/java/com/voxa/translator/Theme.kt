package com.voxa.translator

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF070914)
val Cyan = Color(0xFF00D9FF)
val Purple = Color(0xFF9D4EDD)
val Blue = Color(0xFF3A86FF)
val CardBg = Color(0xFF111529)
val NeonBrush = Brush.horizontalGradient(listOf(Cyan, Blue, Purple))
val NeonBorder = Brush.horizontalGradient(listOf(Cyan.copy(alpha = .55f), Purple.copy(alpha = .55f)))

private val Dark = darkColorScheme(
    primary = Cyan, secondary = Purple, tertiary = Blue, background = Bg, surface = CardBg,
    surfaceVariant = CardBg, onPrimary = Color.Black, onBackground = Color.White, onSurface = Color.White,
    onSurfaceVariant = Color(0xFFB8BEDB), surfaceContainer = Color(0xFF0C1020)
)
private val Light = lightColorScheme(
    primary = Color(0xFF0077B6), secondary = Color(0xFF7B2CBF), tertiary = Blue,
    background = Color(0xFFF5F7FF), surface = Color.White
)

@Composable
fun VoxaTheme(content: @Composable () -> Unit) {
    val dark = when (Prefs.theme) { 0 -> true; 1 -> false; else -> isSystemInDarkTheme() }
    MaterialTheme(colorScheme = if (dark) Dark else Light, content = content)
}
