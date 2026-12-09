package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Deep Cinematic Obsidian Palette (Apple TV / Google TV inspired)
val ObsidianBg = Color(0xFF070A12)
val ObsidianBgElevated = Color(0xFF0D1322)
val GlassSurface = Color(0xCC141C2E)
val GlassSurfaceHighlight = Color(0xE61B263D)
val GlassBorder = Color(0x26FFFFFF)
val GlassBorderFocused = Color(0xCC38BDF8)

val TextPrimary = Color(0xFFF8FAFC)
val TextSecondary = Color(0xFF94A3B8)
val TextMuted = Color(0xFF64748B)

// Accent Palettes selectable by user or AI Director
val AccentCyan = Color(0xFF38BDF8)
val AccentAmber = Color(0xFFF2B84B)
val AccentEmerald = Color(0xFF34D399)
val AccentRose = Color(0xFFFB7185)
val AccentViolet = Color(0xFFA78BFA)

val StatusOnline = Color(0xFF22C55E)
val StatusWarning = Color(0xFFF59E0B)
val StatusError = Color(0xFFEF4444)

enum class OfoqAccent(
    val key: String,
    val primary: Color,
    val secondary: Color,
    val labelAr: String,
    val labelEn: String
) {
    SAPPHIRE("sapphire", AccentCyan, AccentAmber, "سماوي سينمائي", "Cinema Cyan"),
    GOLD("gold", AccentAmber, AccentCyan, "ذهبي دافئ", "Amber Gold"),
    EMERALD("emerald", AccentEmerald, AccentAmber, "زمردي هادئ", "Aurora Emerald"),
    CRIMSON("crimson", AccentRose, AccentAmber, "ياقوتي مسائي", "Evening Rose");

    companion object {
        fun fromKey(key: String): OfoqAccent =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SAPPHIRE
    }
}
