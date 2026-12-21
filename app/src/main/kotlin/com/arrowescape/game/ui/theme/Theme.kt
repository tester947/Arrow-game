package com.arrowescape.game.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Gold = Color(0xFFFFC93C)
val Danger = Color(0xFFFF5C6C)
val Success = Color(0xFF5BD68A)

private val scheme = darkColorScheme(
    primary = Color(0xFF6C83FF),
    onPrimary = Color.White,
    secondary = Gold,
    onSecondary = Color(0xFF1B1B1B),
    tertiary = Color(0xFF5CE1E6),
    background = Color(0xFF101624),
    onBackground = Color(0xFFE8ECF6),
    surface = Color(0xFF18213A),
    onSurface = Color(0xFFE8ECF6),
    surfaceVariant = Color(0xFF222D4A),
    onSurfaceVariant = Color(0xFFB8C1DA),
    error = Danger,
)

@Composable
fun ArrowEscapeTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
}
