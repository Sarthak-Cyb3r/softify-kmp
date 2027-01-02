package com.softify.core.design

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Pixel-exact Audio Lab bento palette from DESIGN.md section 1.2.
 */
object AudioLabPalette {
    val Canvas = Color(0xFF000000)
    val Card = Color(0xFF141416)
    val CardBorder = Color(0x14FFFFFF)
    val ObsidianBorder = AppTokens.ClassicAmoled.cardBorder
    val Well = Color(0xFF1D1D20)
    val PillActiveBg = Color(0xFFFFFFFF)
    val PillActiveFg = Color(0xFF000000)
    val PillInactiveBg = Color(0xFF1D1D20)
    val PillInactiveFg = Color(0xFFB5B5BE)
    val TextPrimary = AppTokens.ClassicAmoled.textPrimary
    val TextSecondary = AppTokens.ClassicAmoled.textSecondary
    val TextMuted = AppTokens.ClassicAmoled.textMuted
    val ToggleOn = AppTokens.ClassicAmoled.toggleOn
    val StatusLive = AppTokens.ClassicAmoled.statusLive

    val CardRadius = 24.dp
    val SubCardRadius = 20.dp
    val WellRadius = 16.dp
    val BorderWidth = 1.dp
}
