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
) {
    companion object {
        val ClassicAmoled = AppTokens(
            isGlass = false,
            background = Color(0xFF09090B),
            surface = Color(0xFF0C0C0F),
            surfaceElevated = Color(0xFF1D1D24),
            surfaceHighlight = Color(0xFF22222A),
            card = Color(0xFF141418),
            cardHover = Color(0xFF1D1D24),
            glass = Color(0xCC0C0C0F),
            glassSurface = Color(0x14FFFFFF),
            glassBorder = Color(0x14FFFFFF),
            accent = Color(0xFFF5F5F7),
            accentViolet = Color(0xFFB388FF),
            accentCyan = Color(0xFF60A5FA),
            textPrimary = Color(0xFFF5F5F7),
            textSecondary = Color(0xFF9A9AA3),
            textMuted = Color(0xFF63636D),
            divider = Color(0x0AFFFFFF),
            error = Color(0xFFFF453A),
            statusLive = Color(0xFF4ADE80),
        )

        val AuroraGlass = AppTokens(
            isGlass = true,
            background = Color(0xFF09090B),
            surface = Color(0xCC0C0C0F),
            surfaceElevated = Color(0xE61D1D24),
            surfaceHighlight = Color(0xE622222A),
            card = Color(0xB8141418),
            cardHover = Color(0xD91D1D24),
            glass = Color(0xB30C0C0F),
            glassSurface = Color(0xCC141418),
            glassBorder = Color(0x14FFFFFF),
            accent = Color(0xFFF5F5F7),
            accentViolet = Color(0xFFB388FF),
            accentCyan = Color(0xFF60A5FA),
            textPrimary = Color(0xFFF5F5F7),
            textSecondary = Color(0xFF9A9AA3),
            textMuted = Color(0xFF63636D),
            divider = Color(0x0EFFFFFF),
            error = Color(0xFFFF453A),
            statusLive = Color(0xFF4ADE80),
        )
    }
}
