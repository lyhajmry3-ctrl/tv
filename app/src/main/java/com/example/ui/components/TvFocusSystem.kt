package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.service.MouseControlBus
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextSecondary

enum class TvFocusStyle(val key: String, val labelAr: String, val labelEn: String) {
    GLOW_ZOOM("GLOW_ZOOM", "إطار مضيء + تكبير + دليل", "Glow + Zoom + Guide"),
    GOLD_CRISP("GOLD_CRISP", "أبيض وذهبي حاد (بدون تكبير)", "Crisp White & Gold"),
    NEON_CYAN("NEON_CYAN", "نيون سماوي متوهج", "Neon Cyan Halo");

    companion object {
        fun fromKey(key: String): TvFocusStyle =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: GLOW_ZOOM
    }
}

data class TvFocusStateController(
    val style: TvFocusStyle = TvFocusStyle.GLOW_ZOOM,
    val soundsEnabled: Boolean = true,
    val showGuideBar: Boolean = true,
    val onFocusChangedLabel: (String) -> Unit = {},
    val onPlayFocusSound: (Boolean) -> Unit = {}
)

val LocalTvFocusController = compositionLocalOf { TvFocusStateController() }

/**
 * High-contrast 10-foot TV D-Pad Focus Modifier.
 * Makes the currently highlighted button, chip, switch, or card impossible to miss from 3 meters away,
 * switches live between the 3 user-selectable styles, updates the bottom Remote Guide Bar, and plays soft navigation clicks.
 */
fun Modifier.tvFocusFrame(
    label: String,
    shape: Shape = RoundedCornerShape(14.dp),
    onClick: (() -> Unit)? = null
): Modifier = composed {
    val controller = LocalTvFocusController.current
    var isFocused by remember { mutableStateOf(false) }

    val targetScale = when {
        !isFocused -> 1f
        controller.style == TvFocusStyle.GOLD_CRISP -> 1f
        controller.style == TvFocusStyle.NEON_CYAN -> 1.045f
        else -> 1.06f
    }
    val animScale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 460f),
        label = "tv_focus_scale"
    )

    val primaryGlow = MaterialTheme.colorScheme.primary
    val outerBorderColor = when (controller.style) {
        TvFocusStyle.GLOW_ZOOM -> Color.White
        TvFocusStyle.GOLD_CRISP -> AccentAmber
        TvFocusStyle.NEON_CYAN -> Color(0xFF38BDF8)
    }
    val innerGlowBg = when (controller.style) {
        TvFocusStyle.GLOW_ZOOM -> primaryGlow.copy(alpha = 0.24f)
        TvFocusStyle.GOLD_CRISP -> AccentAmber.copy(alpha = 0.20f)
        TvFocusStyle.NEON_CYAN -> Color(0xFF38BDF8).copy(alpha = 0.24f)
    }

    var m = this
        .scale(animScale)
        .onFocusChanged { state ->
            val nowFocused = state.isFocused
            if (nowFocused && !isFocused) {
                if (label.isNotBlank()) controller.onFocusChangedLabel(label)
                if (controller.soundsEnabled) controller.onPlayFocusSound(false)
            }
            isFocused = nowFocused
        }

    if (isFocused) {
        m = m
            .shadow(
                elevation = if (controller.style == TvFocusStyle.GOLD_CRISP) 6.dp else 14.dp,
                shape = shape,
                ambientColor = outerBorderColor,
                spotColor = outerBorderColor
            )
            .clip(shape)
            .background(innerGlowBg, shape)
            .border(3.5.dp, outerBorderColor, shape)
    } else {
        m = m.clip(shape)
    }

    if (onClick != null) {
        m = m
            .focusable()
            .clickable {
                if (controller.soundsEnabled) controller.onPlayFocusSound(true)
                onClick()
            }
    }
    m
}

@Composable
fun TvFocusGuideBar(
    focusedLabel: String,
    mouseToggleKeyCode: Int,
    isMouseActive: Boolean,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current
    val mouseKeyName = MouseControlBus.keyCodeDisplayName(mouseToggleKeyCode)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 6.dp),
        shape = RoundedCornerShape(16.dp),
        color = ObsidianBg.copy(alpha = 0.88f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(9.dp)
                        .clip(CircleShape)
                        .background(if (isMouseActive) Color(0xFF38BDF8) else AccentAmber)
                )
                Text(
                    text = if (isMouseActive) {
                        if (strings.isArabic) "وضع الماوس نشط • الأسهم للتحريك • OK للنقر" else "Mouse Active • D-Pad Move • OK Click"
                    } else if (focusedLabel.isNotBlank()) {
                        if (strings.isArabic) "المحدد الآن: $focusedLabel" else "Focused: $focusedLabel"
                    } else {
                        if (strings.isArabic) "استخدم أسهم الريموت للتنقل" else "Use Remote D-Pad to navigate"
                    },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = if (strings.isArabic) {
                    "OK اختيار  •  زر الماوس: $mouseKeyName"
                } else {
                    "OK Select  •  Mouse Key: $mouseKeyName"
                },
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                maxLines = 1
            )
        }
    }
}
