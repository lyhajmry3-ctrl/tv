package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.i18n.ArabicStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings

@Immutable
data class OfoqCinemaThemeState(
    val accent: OfoqAccent = OfoqAccent.SAPPHIRE,
    val ambientGlowLevel: Int = 2, // 0=Off, 1=Subtle, 2=Cinematic, 3=Rich
    val ambientGlowAnimated: Boolean = true
)

val LocalOfoqCinemaTheme = staticCompositionLocalOf { OfoqCinemaThemeState() }

@Composable
fun OfoqTvTheme(
    languageCode: String = "ar",
    accentKey: String = "sapphire",
    ambientGlowLevel: Int = 2,
    ambientGlowAnimated: Boolean = true,
    content: @Composable () -> Unit
) {
    val accent = OfoqAccent.fromKey(accentKey)
    val isArabic = languageCode.equals("ar", ignoreCase = true)
    val strings = if (isArabic) ArabicStrings else EnglishStrings
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr
    val cinemaState = OfoqCinemaThemeState(
        accent = accent,
        ambientGlowLevel = ambientGlowLevel.coerceIn(0, 3),
        ambientGlowAnimated = ambientGlowAnimated
    )

    val colorScheme = darkColorScheme(
        primary = accent.primary,
        onPrimary = accent.bgDeep,
        primaryContainer = accent.primary.copy(alpha = 0.22f),
        onPrimaryContainer = TextPrimary,
        secondary = accent.secondary,
        onSecondary = accent.bgDeep,
        secondaryContainer = accent.secondary.copy(alpha = 0.20f),
        onSecondaryContainer = TextPrimary,
        tertiary = AccentEmerald,
        onTertiary = accent.bgDeep,
        background = accent.bgDeep,
        onBackground = TextPrimary,
        surface = accent.glassSurface,
        onSurface = TextPrimary,
        surfaceVariant = accent.bgElevated,
        onSurfaceVariant = TextSecondary,
        outline = GlassBorder,
        outlineVariant = Color(0x18FFFFFF),
        error = StatusError,
        onError = TextPrimary
    )

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection,
        LocalOfoqCinemaTheme provides cinemaState
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OfoqTypography,
            content = content
        )
    }
}
