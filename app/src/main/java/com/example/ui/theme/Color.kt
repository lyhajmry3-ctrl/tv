package com.example.ui.theme

import androidx.compose.ui.graphics.Color

// Default Deep Cinematic Obsidian Palette (Apple TV / Google TV inspired)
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
val AccentCopper = Color(0xFFFB923C)
val AccentTeal = Color(0xFF2DD4BF)
val AccentPlatinum = Color(0xFFE2E8F0)

val StatusOnline = Color(0xFF22C55E)
val StatusWarning = Color(0xFFF59E0B)
val StatusError = Color(0xFFEF4444)

/**
 * 8 full dark cinematic themes: each theme adapts the deep background tone,
 * elevated glass surfaces, border accents, and dual soft ambient glow colors.
 */
enum class OfoqAccent(
    val key: String,
    val primary: Color,
    val secondary: Color,
    val bgDeep: Color,
    val bgElevated: Color,
    val glassSurface: Color,
    val glassHighlight: Color,
    val labelAr: String,
    val labelEn: String
) {
    SAPPHIRE(
        key = "sapphire",
        primary = AccentCyan,
        secondary = AccentAmber,
        bgDeep = Color(0xFF070A12),
        bgElevated = Color(0xFF0D1424),
        glassSurface = Color(0xCC121B2E),
        glassHighlight = Color(0xE61A2842),
        labelAr = "سماوي سينمائي",
        labelEn = "Cinema Cyan"
    ),
    GOLD(
        key = "gold",
        primary = AccentAmber,
        secondary = Color(0xFFFDE68A),
        bgDeep = Color(0xFF0E0A07),
        bgElevated = Color(0xFF1A130C),
        glassSurface = Color(0xCC211811),
        glassHighlight = Color(0xE62E2217),
        labelAr = "ذهبي ملكي",
        labelEn = "Royal Gold"
    ),
    EMERALD(
        key = "emerald",
        primary = AccentEmerald,
        secondary = Color(0xFF6EE7B7),
        bgDeep = Color(0xFF060E0C),
        bgElevated = Color(0xFF0C1B17),
        glassSurface = Color(0xCC10221D),
        glassHighlight = Color(0xE617312A),
        labelAr = "زمردي ليلي",
        labelEn = "Night Emerald"
    ),
    CRIMSON(
        key = "crimson",
        primary = AccentRose,
        secondary = Color(0xFFF59E0B),
        bgDeep = Color(0xFF11070B),
        bgElevated = Color(0xFF1E0E15),
        glassSurface = Color(0xCC24111A),
        glassHighlight = Color(0xE6331825),
        labelAr = "ياقوتي مسائي",
        labelEn = "Velvet Ruby"
    ),
    AMETHYST(
        key = "amethyst",
        primary = AccentViolet,
        secondary = Color(0xFFE879F9),
        bgDeep = Color(0xFF0B0814),
        bgElevated = Color(0xFF151026),
        glassSurface = Color(0xCC1B142E),
        glassHighlight = Color(0xE6271D42),
        labelAr = "بنفسجي كوني",
        labelEn = "Cosmic Amethyst"
    ),
    COPPER(
        key = "copper",
        primary = AccentCopper,
        secondary = Color(0xFFFDBA74),
        bgDeep = Color(0xFF110B08),
        bgElevated = Color(0xFF1E140E),
        glassSurface = Color(0xCC251913),
        glassHighlight = Color(0xE634231A),
        labelAr = "نحاسي صحراوي",
        labelEn = "Desert Copper"
    ),
    OCEAN(
        key = "ocean",
        primary = AccentTeal,
        secondary = AccentCyan,
        bgDeep = Color(0xFF050E13),
        bgElevated = Color(0xFF0B1C25),
        glassSurface = Color(0xCC0F222D),
        glassHighlight = Color(0xE615303F),
        labelAr = "أزرق أعماق",
        labelEn = "Abyssal Ocean"
    ),
    PLATINUM(
        key = "platinum",
        primary = AccentPlatinum,
        secondary = Color(0xFF93C5FD),
        bgDeep = Color(0xFF090A0E),
        bgElevated = Color(0xFF13151C),
        glassSurface = Color(0xCC181B24),
        glassHighlight = Color(0xE6242834),
        labelAr = "بلاتيني فحمي",
        labelEn = "Graphite Platinum"
    );

    companion object {
        fun fromKey(key: String): OfoqAccent =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: SAPPHIRE
    }
}
