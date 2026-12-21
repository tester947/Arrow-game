package com.arrowescape.game.ui.theme

import androidx.annotation.StringRes
import androidx.compose.ui.graphics.Color
import com.arrowescape.game.R

data class BoardTheme(
    val id: String,
    @StringRes val nameRes: Int,
    val price: Int,
    val board: Color,
    val cell: Color,
    val arrows: List<Color>,
    val highlight: Color,
)

object BoardThemes {
    val all = listOf(
        BoardTheme(
            "classic", R.string.theme_classic, 0, Color(0xFF1A2440), Color(0xFF2A3658),
            listOf(Color(0xFFFFC93C), Color(0xFF5CE1E6), Color(0xFFFF6B81), Color(0xFF7CDE7C), Color(0xFFA08CFF)),
            Color.White,
        ),
        BoardTheme(
            "ocean", R.string.theme_ocean, 200, Color(0xFF0B2A3C), Color(0xFF143F57),
            listOf(Color(0xFF4FC3F7), Color(0xFF80DEEA), Color(0xFFFFF59D), Color(0xFF26A69A), Color(0xFFB3E5FC)),
            Color(0xFFFFF59D),
        ),
        BoardTheme(
            "sunset", R.string.theme_sunset, 300, Color(0xFF2E1530), Color(0xFF462146),
            listOf(Color(0xFFFF8A65), Color(0xFFFFD54F), Color(0xFFF06292), Color(0xFFBA68C8), Color(0xFFFFAB91)),
            Color(0xFFFFFFFF),
        ),
        BoardTheme(
            "forest", R.string.theme_forest, 400, Color(0xFF14261A), Color(0xFF203A28),
            listOf(Color(0xFFAED581), Color(0xFFFFD54F), Color(0xFF81C784), Color(0xFFFFB74D), Color(0xFFDCE775)),
            Color(0xFFFFFFFF),
        ),
        BoardTheme(
            "neon", R.string.theme_neon, 600, Color(0xFF0A0A12), Color(0xFF1A1A2A),
            listOf(Color(0xFF00E5FF), Color(0xFFFF4081), Color(0xFFEEFF41), Color(0xFF69F0AE), Color(0xFFE040FB)),
            Color(0xFFFFFFFF),
        ),
    )

    fun byId(id: String): BoardTheme = all.firstOrNull { it.id == id } ?: all.first()
}
