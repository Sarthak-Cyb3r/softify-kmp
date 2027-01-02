package com.softify.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Softify Studio Dark design tokens (Apple Music desktop craft + OLED minimalism).
 */
@Immutable
data class AppTokens(
    val isGlass: Boolean,
    val background: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceHighlight: Color,
    val card: Color,
    val cardHover: Color,
    val glass: Color,
    val glassSurface: Color,
    val glassBorder: Color,
    val accent: Color,
    val accentViolet: Color,
    val accentCyan: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val divider: Color,
    val error: Color,
    val statusLive: Color = Color(0xFF4ADE80),
    val cardBorder: Color = Color(0xFF202028),
    val toggleOn: Color = Color(0xFF22C55E),
) {
    companion object {
        val ClassicAmoled = AppTokens(
            isGlass = false,
            background = Color(0xFF000000),
            surface = Color(0xFF000000),
            surfaceElevated = Color(0xFF1B1B20),
            surfaceHighlight = Color(0xFF232329),
            card = Color(0xFF111114),
            cardHover = Color(0xFF1A1A1F),
            glass = Color(0xE6101014),
            glassSurface = Color(0x14FFFFFF),
            glassBorder = Color(0x18FFFFFF),
            accent = Color(0xFFF7F7FA),
            accentViolet = Color(0xFFB388FF),
            accentCyan = Color(0xFF60A5FA),
            textPrimary = Color(0xFFF7F7FA),
            textSecondary = Color(0xFF9A9AA3),
            textMuted = Color(0xFF82828E),
            divider = Color(0x0EFFFFFF),
            error = Color(0xFFFF453A),
            statusLive = Color(0xFF4ADE80),
            cardBorder = Color(0xFF202028),
            toggleOn = Color(0xFF22C55E),
        )

        val AuroraGlass = AppTokens(
            isGlass = true,
            background = Color(0xFF000000),
            surface = Color(0xCC000000),
            surfaceElevated = Color(0xE61B1B20),
            surfaceHighlight = Color(0xE6232329),
            card = Color(0xCC111114),
            cardHover = Color(0xE61A1A1F),
            glass = Color(0xD9101014),
            glassSurface = Color(0xCC111114),
            glassBorder = Color(0x18FFFFFF),
            accent = Color(0xFFF7F7FA),
            accentViolet = Color(0xFFB388FF),
            accentCyan = Color(0xFF60A5FA),
            textPrimary = Color(0xFFF7F7FA),
            textSecondary = Color(0xFF9A9AA3),
            textMuted = Color(0xFF82828E),
            divider = Color(0x10FFFFFF),
            error = Color(0xFFFF453A),
            statusLive = Color(0xFF4ADE80),
            cardBorder = Color(0xFF202028),
            toggleOn = Color(0xFF22C55E),
        )
    }
}
