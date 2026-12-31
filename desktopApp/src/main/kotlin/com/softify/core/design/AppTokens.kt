package com.softify.core.design

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color

/**
 * Mochy Music v10.5.0 Beta pure OLED monochrome design tokens.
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
            background = Color(0xFF000000),
            surface = Color(0xFF121212),
            surfaceElevated = Color(0xFF2C2C2E),
            surfaceHighlight = Color(0xFF3A3A3C),
            card = Color(0xFF161616),
            cardHover = Color(0xFF1C1C1E),
            glass = Color(0xCC121212),
            glassSurface = Color(0x14FFFFFF),
            glassBorder = Color(0x1FFFFFFF),
            accent = Color(0xFFFFFFFF),
            accentViolet = Color(0xFFB388FF),
            accentCyan = Color(0xFF60A5FA),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFF8E8E93),
            textMuted = Color(0xFF8E8E93),
            divider = Color(0x14FFFFFF),
            error = Color(0xFFFF453A),
            statusLive = Color(0xFF4ADE80),
        )

        val AuroraGlass = AppTokens(
            isGlass = true,
            background = Color(0xFF000000),
            surface = Color(0xFF121212),
            surfaceElevated = Color(0xFF2C2C2E),
            surfaceHighlight = Color(0xFF3A3A3C),
            card = Color(0xCC1C1C1E),
            cardHover = Color(0xE62C2C2E),
            glass = Color(0xB3141414),
            glassSurface = Color(0xCC121212),
            glassBorder = Color(0x1FFFFFFF),
            accent = Color(0xFFFFFFFF),
            accentViolet = Color(0xFFB388FF),
            accentCyan = Color(0xFF60A5FA),
            textPrimary = Color(0xFFFFFFFF),
            textSecondary = Color(0xFF8E8E93),
            textMuted = Color(0xFF8E8E93),
            divider = Color(0x14FFFFFF),
            error = Color(0xFFFF453A),
            statusLive = Color(0xFF4ADE80),
        )
    }
}
