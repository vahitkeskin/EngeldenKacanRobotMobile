package com.vahitkeskin.engeldenkacanrobotmobile.theme

import androidx.compose.ui.graphics.Color

enum class ThemeMode {
    SYSTEM, DARK, LIGHT;

    companion object {
        fun fromSaved(value: String): ThemeMode =
            entries.firstOrNull { it.name == value } ?: SYSTEM
    }
}

data class AppColors(
    val bgPrimary: Color,
    val bgSecondary: Color,
    val bgCard: Color,
    val border: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val radarBg: Color,
    val radarGrid: Color,
    val logBg: Color,
    val logText: Color
) {
    companion object {
        val Dark = AppColors(
            bgPrimary = Color(0xFF0B1220),
            bgSecondary = Color(0xFF151D2E),
            bgCard = Color(0xFF1A2438),
            border = Color(0x33FFFFFF),
            textPrimary = Color(0xFFF5F7FB),
            textSecondary = Color(0xFFD1D9E6),
            textMuted = Color(0xFF8B97AB),
            radarBg = Color(0xFF101828),
            radarGrid = Color(0xFF2A3A52),
            logBg = Color(0xFF0A1018),
            logText = Color(0xFF7DD3A8)
        )

        val Light = AppColors(
            bgPrimary = Color(0xFFE8EEF8),
            bgSecondary = Color(0xFFF8FAFD),
            bgCard = Color(0xFFFFFFFF),
            border = Color(0x33000000),
            textPrimary = Color(0xFF0F172A),
            textSecondary = Color(0xFF334155),
            textMuted = Color(0xFF64748B),
            radarBg = Color(0xFFE8EEF6),
            radarGrid = Color(0xFF7C8BA1),
            logBg = Color(0xFFF8FAFC),
            logText = Color(0xFF0F766E)
        )
    }
}
