package com.example.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.ActivePrayerAlert
import com.example.domain.PrayerAlertKind
import com.example.ui.components.OfoqIcons
import com.example.ui.components.tvFocusFrame
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.TextSecondary

/**
 * Displays either:
 * 1) A serene full-screen Khushu (Reverence) Adhan & Duaa overlay when PrayerAlertKind.ADHAN fires.
 * 2) An unobtrusive top-floating glass banner for 10-minute Pre-Adhan reminders and Morning/Evening Azkar.
 */
@Composable
fun TvKhushuPrayerOverlay(
    alert: ActivePrayerAlert?,
    isAudioPlaying: Boolean,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalAppStrings.current

    if (alert != null) {
        BackHandler { onDismiss() }
    }

    // 1. Fullscreen Khushu Adhan Screen
    AnimatedVisibility(
        visible = alert != null && alert.kind == PrayerAlertKind.ADHAN,
        enter = fadeIn(tween(450)),
        exit = fadeOut(tween(300)),
        modifier = modifier.fillMaxSize()
    ) {
        val current = alert ?: return@AnimatedVisibility
        val closeFocus = remember { FocusRequester() }
        LaunchedEffect(current.triggeredAtMs) {
            runCatching { closeFocus.requestFocus() }
        }

        val pulse by rememberInfiniteTransition(label = "khushuAura").animateFloat(
            initialValue = 0.22f,
            targetValue = 0.44f,
            animationSpec = infiniteRepeatable(
                animation = tween(2600, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "auraAlpha"
        )

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            AccentAmber.copy(alpha = pulse),
                            Color(0xF2050B16),
                            Color(0xFC030710)
                        )
                    )
                )
                .padding(32.dp)
                .testTag("tv_khushu_adhan_overlay"),
            contentAlignment = Alignment.Center
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(28.dp))
                    .background(Color(0xD90A1426))
                    .border(1.5.dp, AccentAmber.copy(alpha = 0.65f), RoundedCornerShape(28.dp))
                    .padding(horizontal = 32.dp, vertical = 28.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(72.dp)
                        .clip(CircleShape)
                        .background(AccentAmber.copy(alpha = 0.18f))
                        .border(1.5.dp, AccentAmber.copy(alpha = 0.7f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = OfoqIcons.Crescent,
                        contentDescription = null,
                        tint = AccentAmber,
                        modifier = Modifier.size(38.dp)
                    )
                }

                Text(
                    text = if (strings.isArabic) current.titleAr else current.titleEn,
                    style = MaterialTheme.typography.headlineLarge,
                    color = AccentAmber,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = if (strings.isArabic) current.subtitleAr else current.subtitleEn,
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    textAlign = TextAlign.Center
                )

                val duaaText = if (strings.isArabic) current.duaaAr else current.duaaEn
                if (duaaText.isNotBlank()) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(1.dp, AccentEmerald.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                            .padding(horizontal = 20.dp, vertical = 14.dp)
                    ) {
                        Text(
                            text = if (strings.isArabic) "دعاء ما بعد الأذان" else "Duaa After Adhan",
                            style = MaterialTheme.typography.labelLarge,
                            color = AccentEmerald
                        )
                        Text(
                            text = duaaText,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White.copy(alpha = 0.94f),
                            textAlign = TextAlign.Center
                        )
                    }
                }

                if (isAudioPlaying) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(OfoqIcons.VolumeUp, contentDescription = null, tint = AccentEmerald, modifier = Modifier.size(18.dp))
                        Text(
                            text = if (strings.isArabic) "وضع الخشوع نشط — تم خفض صوت الوسائط تلقائياً" else "Khushu Mode Active — Media Audio Ducked",
                            style = MaterialTheme.typography.labelLarge,
                            color = AccentEmerald
                        )
                    }
                }

                Spacer(Modifier.height(4.dp))
                val closeLbl = if (strings.isArabic) "إغلاق وإعادة الصوت" else "Dismiss & Resume Audio"
                Button(
                    onClick = onDismiss,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = AccentAmber,
                        contentColor = ObsidianBg
                    ),
                    modifier = Modifier
                        .focusRequester(closeFocus)
                        .tvFocusFrame(label = closeLbl, shape = RoundedCornerShape(24.dp))
                        .testTag("dismiss_khushu_adhan_btn")
                ) {
                    Icon(OfoqIcons.Close, contentDescription = null)
                    Spacer(Modifier.width(8.dp))
                    Text(closeLbl, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }

    // 2. Top-Floating Glass Card for 10-Min Pre-Adhan Reminder & Azkar Recitation
    AnimatedVisibility(
        visible = alert != null && alert.kind != PrayerAlertKind.ADHAN,
        enter = slideInVertically(initialOffsetY = { -it }) + fadeIn(tween(320)),
        exit = slideOutVertically(targetOffsetY = { -it }) + fadeOut(tween(260)),
        modifier = modifier.fillMaxSize()
    ) {
        val current = alert ?: return@AnimatedVisibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = 24.dp, start = 28.dp, end = 28.dp),
            contentAlignment = Alignment.TopCenter
        ) {
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = Color(0xEC0B1528),
                border = BorderStroke(
                    1.5.dp,
                    if (current.kind == PrayerAlertKind.PRE_ADHAN) AccentAmber else AccentEmerald
                ),
                modifier = Modifier
                    .widthIn(max = 760.dp)
                    .fillMaxWidth()
                    .testTag("tv_floating_prayer_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Icon(
                        imageVector = if (current.kind == PrayerAlertKind.PRE_ADHAN) OfoqIcons.Bell else OfoqIcons.Sparkle,
                        contentDescription = null,
                        tint = if (current.kind == PrayerAlertKind.PRE_ADHAN) AccentAmber else AccentEmerald,
                        modifier = Modifier.size(30.dp)
                    )
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = if (strings.isArabic) current.titleAr else current.titleEn,
                            style = MaterialTheme.typography.titleLarge,
                            color = if (current.kind == PrayerAlertKind.PRE_ADHAN) AccentAmber else AccentEmerald
                        )
                        Text(
                            text = if (strings.isArabic) current.subtitleAr else current.subtitleEn,
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White
                        )
                        val extra = if (strings.isArabic) current.duaaAr else current.duaaEn
                        if (extra.isNotBlank()) {
                            Text(
                                text = extra,
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                maxLines = 2
                            )
                        }
                    }
                    val dismissLbl = if (strings.isArabic) "إغلاق" else "Close"
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .tvFocusFrame(label = dismissLbl, shape = RoundedCornerShape(20.dp))
                            .testTag("dismiss_floating_prayer_btn")
                    ) {
                        Text(dismissLbl, color = Color.White)
                    }
                }
            }
        }
    }
}

/**
 * Non-interactive warm amber-obsidian night comfort scrim rendered inside Ofoq TV
 * whenever Night Dimming is active and Accessibility global dimming isn't already covering the screen.
 */
@Composable
fun TvNightDimScrim(
    alpha: Float,
    modifier: Modifier = Modifier
) {
    if (alpha > 0.01f) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF160A02).copy(alpha = alpha.coerceIn(0.05f, 0.70f)))
        )
    }
}
