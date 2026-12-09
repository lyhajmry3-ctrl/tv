package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.example.ui.i18n.ArabicStrings
import com.example.ui.i18n.EnglishStrings
import com.example.ui.i18n.LocalAppStrings

@Composable
fun OfoqTvTheme(
    languageCode: String = "ar",
    accentKey: String = "sapphire",
    content: @Composable () -> Unit
) {
    val accent = OfoqAccent.fromKey(accentKey)
    val isArabic = languageCode.equals("ar", ignoreCase = true)
    val strings = if (isArabic) ArabicStrings else EnglishStrings
    val layoutDirection = if (isArabic) LayoutDirection.Rtl else LayoutDirection.Ltr

    val colorScheme = darkColorScheme(
        primary = accent.primary,
        onPrimary = ObsidianBg,
        primaryContainer = accent.primary.copy(alpha = 0.22f),
        onPrimaryContainer = TextPrimary,
        secondary = accent.secondary,
        onSecondary = ObsidianBg,
        secondaryContainer = accent.secondary.copy(alpha = 0.20f),
        onSecondaryContainer = TextPrimary,
        tertiary = AccentEmerald,
        onTertiary = ObsidianBg,
        background = ObsidianBg,
        onBackground = TextPrimary,
        surface = GlassSurface,
        onSurface = TextPrimary,
        surfaceVariant = ObsidianBgElevated,
        onSurfaceVariant = TextSecondary,
        outline = GlassBorder,
        outlineVariant = Color(0x18FFFFFF),
        error = StatusError,
        onError = TextPrimary
    )

    CompositionLocalProvider(
        LocalAppStrings provides strings,
        LocalLayoutDirection provides layoutDirection
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = OfoqTypography,
            content = content
        )
    }
}
