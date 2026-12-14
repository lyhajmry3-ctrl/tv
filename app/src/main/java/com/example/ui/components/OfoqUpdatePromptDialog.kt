package com.example.ui.components

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.domain.AppUpdateState
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.LocalOfoqCinemaTheme
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import java.util.Locale

/**
 * Full-overlay cinematic update confirmation & progress dialog rendered above Home/Settings
 * on both TV (D-pad focused) and Phone. Prompts "New update available — Install now?"
 * and downloads + installs directly over the existing app with one press.
 */
@Composable
fun OfoqUpdatePromptDialog(
    updateState: AppUpdateState,
    currentVersionName: String,
    currentBuildCode: Int,
    onInstallNow: () -> Unit,
    onRetryCheck: () -> Unit,
    onUninstallForMigration: () -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    val cinema = LocalOfoqCinemaTheme.current
    val accent = cinema.accent
    val primaryBtnFocus = remember { FocusRequester() }

    BackHandler(enabled = updateState !is AppUpdateState.Downloading) {
        onDismiss()
    }

    LaunchedEffect(updateState::class) {
        if (updateState is AppUpdateState.UpdateAvailable ||
            updateState is AppUpdateState.ReadyToInstall ||
            updateState is AppUpdateState.Error
        ) {
            runCatching { primaryBtnFocus.requestFocus() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.78f))
            .padding(24.dp)
            .testTag("ofoq_update_prompt_dialog"),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 540.dp)
                .clip(RoundedCornerShape(28.dp))
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.bgElevated.copy(alpha = 0.98f),
                            accent.bgDeep.copy(alpha = 0.98f)
                        )
                    )
                )
                .border(
                    width = 2.dp,
                    color = when (updateState) {
                        is AppUpdateState.Error -> StatusError.copy(alpha = 0.75f)
                        is AppUpdateState.ReadyToInstall -> StatusOnline.copy(alpha = 0.85f)
                        else -> AccentEmerald.copy(alpha = 0.82f)
                    },
                    shape = RoundedCornerShape(28.dp)
                )
                .padding(horizontal = 24.dp, vertical = 22.dp)
        ) {
            // Header Icon Badge
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        when (updateState) {
                            is AppUpdateState.Error -> StatusError.copy(alpha = 0.18f)
                            else -> AccentEmerald.copy(alpha = 0.18f)
                        }
                    )
                    .border(
                        1.5.dp,
                        if (updateState is AppUpdateState.Error) StatusError else AccentEmerald,
                        CircleShape
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = when (updateState) {
                        is AppUpdateState.Error -> OfoqIcons.Warning
                        is AppUpdateState.ReadyToInstall -> OfoqIcons.CheckCircle
                        else -> OfoqIcons.Refresh
                    },
                    contentDescription = null,
                    tint = if (updateState is AppUpdateState.Error) StatusError else AccentEmerald,
                    modifier = Modifier.size(30.dp)
                )
            }

            when (updateState) {
                is AppUpdateState.UpdateAvailable -> {
                    val sizeMb = String.format(Locale.US, "%.1f MB", updateState.apkSizeBytes / (1024f * 1024f))
                    Text(
                        text = if (strings.isArabic) "يوجد تحديث جديد — هل تريد تثبيته؟" else "New Update Available — Install Now?",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = if (strings.isArabic) {
                            "الإصدار الجديد: ${updateState.latestTag} ($sizeMb)\nالإصدار الحالي: v$currentVersionName (#$currentBuildCode)"
                        } else {
                            "New version: ${updateState.latestTag} ($sizeMb)\nInstalled: v$currentVersionName (#$currentBuildCode)"
                        },
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.bodyMedium,
                        color = AccentEmerald,
                        textAlign = TextAlign.Center
                    )
                    if (updateState.releaseNotes.isNotBlank()) {
                        Text(
                            text = updateState.releaseNotes.replace("#", "").trim(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center,
                            maxLines = 4
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp)
                    ) {
                        val laterLbl = if (strings.isArabic) "لاحقاً" else "Later"
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .tvFocusFrame(label = laterLbl, shape = RoundedCornerShape(24.dp))
                                .testTag("update_dialog_later_btn")
                        ) {
                            Text(laterLbl)
                        }

                        val installLbl = if (strings.isArabic) "تثبيت التحديث الآن" else "Install Now"
                        Button(
                            onClick = onInstallNow,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = AccentEmerald,
                                contentColor = ObsidianBg
                            ),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .focusRequester(primaryBtnFocus)
                                .tvFocusFrame(label = installLbl, shape = RoundedCornerShape(24.dp))
                                .testTag("update_dialog_install_btn")
                        ) {
                            Icon(OfoqIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(installLbl, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is AppUpdateState.Downloading -> {
                    val dlText = String.format(
                        Locale.US,
                        "%.1f / %.1f MB (%d%%)",
                        updateState.downloadedMb,
                        updateState.totalMb,
                        updateState.progressPercent
                    )
                    Text(
                        text = if (strings.isArabic) "جارٍ تنزيل التحديث الجديد..." else "Downloading Update...",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = "${updateState.latestTag} • $dlText",
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = AccentEmerald,
                        textAlign = TextAlign.Center
                    )
                    LinearProgressIndicator(
                        progress = { (updateState.progressPercent / 100f).coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(10.dp)
                            .clip(RoundedCornerShape(6.dp)),
                        color = AccentEmerald
                    )
                    Text(
                        text = if (strings.isArabic) "سيفتح مثبّت أندرويد تلقائياً فور اكتمال التنزيل لتحديث التطبيق مباشرة فوق النسخة الحالية."
                        else "Android installer will open automatically once finished to update directly over your app.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary,
                        textAlign = TextAlign.Center
                    )
                    val hideLbl = if (strings.isArabic) "إخفاء في الخلفية" else "Hide"
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .tvFocusFrame(label = hideLbl, shape = RoundedCornerShape(24.dp))
                            .testTag("update_dialog_hide_downloading_btn")
                    ) {
                        Text(hideLbl)
                    }
                }

                is AppUpdateState.ReadyToInstall -> {
                    Text(
                        text = if (strings.isArabic) "التحديث جاهز للتثبيت!" else "Update Ready to Install!",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = StatusOnline,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = updateState.latestTag,
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    if (updateState.signatureMismatch) {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .background(AccentAmber.copy(alpha = 0.16f))
                                .border(1.dp, AccentAmber.copy(alpha = 0.65f), RoundedCornerShape(14.dp))
                                .padding(12.dp)
                        ) {
                            Text(
                                text = if (strings.isArabic) {
                                    "تنبيه لمرة واحدة فقط: النسخة المثبتة حالياً موقّعة بمفتاح قديم (${updateState.installedCertShort}) مختلف عن المفتاح الموحّد الجديد (${updateState.downloadedCertShort}). احذف النسخة القديمة مرة واحدة ثم ثبّت الجديدة، وبعدها ستتحدث كل النسخ القادمة فوق التطبيق تلقائياً بدون حذف أبداً."
                                } else {
                                    "One-time transition: installed app key (${updateState.installedCertShort}) differs from the new unified key (${updateState.downloadedCertShort}). Uninstall once, install this release, and all future updates will install in-place."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = AccentAmber,
                                textAlign = TextAlign.Center
                            )
                            val uninstallLbl = if (strings.isArabic) "حذف النسخة القديمة (لمرة واحدة)" else "Uninstall Old Version Once"
                            OutlinedButton(
                                onClick = onUninstallForMigration,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusFrame(label = uninstallLbl, shape = RoundedCornerShape(24.dp))
                                    .testTag("update_dialog_uninstall_btn")
                            ) {
                                Text(uninstallLbl, color = AccentAmber)
                            }
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val closeLbl = if (strings.isArabic) "إغلاق" else "Close"
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .tvFocusFrame(label = closeLbl, shape = RoundedCornerShape(24.dp))
                        ) {
                            Text(closeLbl)
                        }
                        val installLbl = if (strings.isArabic) "تثبيت التحديث الآن" else "Install Now"
                        Button(
                            onClick = onInstallNow,
                            colors = ButtonDefaults.buttonColors(containerColor = StatusOnline, contentColor = ObsidianBg),
                            modifier = Modifier
                                .weight(1.4f)
                                .height(48.dp)
                                .focusRequester(primaryBtnFocus)
                                .tvFocusFrame(label = installLbl, shape = RoundedCornerShape(24.dp))
                                .testTag("update_dialog_install_ready_btn")
                        ) {
                            Text(installLbl, fontWeight = FontWeight.Bold)
                        }
                    }
                }

                is AppUpdateState.Checking -> {
                    CircularProgressIndicator(color = AccentEmerald, modifier = Modifier.size(34.dp))
                    Text(
                        text = if (strings.isArabic) "جارٍ البحث عن تحديثات جديدة في GitHub..." else "Checking GitHub for updates...",
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                }

                is AppUpdateState.Error -> {
                    Text(
                        text = if (strings.isArabic) "تعذر فحص أو تثبيت التحديث" else "Update Check / Install Issue",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = StatusError,
                        textAlign = TextAlign.Center
                    )
                    Text(
                        text = updateState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White,
                        textAlign = TextAlign.Center
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        val closeLbl = if (strings.isArabic) "إغلاق" else "Close"
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .tvFocusFrame(label = closeLbl, shape = RoundedCornerShape(24.dp))
                        ) {
                            Text(closeLbl)
                        }
                        val retryLbl = if (strings.isArabic) "إعادة المحاولة" else "Retry"
                        Button(
                            onClick = onRetryCheck,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .focusRequester(primaryBtnFocus)
                                .tvFocusFrame(label = retryLbl, shape = RoundedCornerShape(24.dp))
                                .testTag("update_dialog_retry_btn")
                        ) {
                            Text(retryLbl)
                        }
                    }
                }

                else -> Unit
            }
        }
    }
}
