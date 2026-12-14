package com.example.ui.tv

import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.local.TvDashboardConfig
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetIds
import com.example.domain.AppUpdateState
import com.example.domain.CalcMethod
import com.example.domain.DeviceTelemetry
import com.example.domain.PrayerTimeEngine
import com.example.domain.ScreensaverCatalog
import com.example.domain.ScreensaverCategory
import com.example.domain.SmartTubeState
import com.example.network.OFOQ_LAN_PORT
import com.example.service.MouseControlBus
import com.example.service.VpnDnsProfile
import com.example.service.tvRemoteTextInputTarget
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.components.PairingMatrixVisual
import com.example.ui.components.TvFocusStyle
import com.example.ui.components.TvPinLockDialog
import com.example.ui.components.tvFocusFrame
import com.example.ui.components.wallpaperDrawableForKey
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OfoqAccent
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary

@Composable
fun TvSettingsScreen(
    config: TvDashboardConfig,
    widgets: List<WidgetConfigEntity>,
    telemetry: DeviceTelemetry,
    isMouseServiceRunning: Boolean,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    vpnActiveDns: String,
    vpnQueriesProtected: Long,
    vpnAdsBlockedCount: Long,
    ytAdsSkippedCount: Long,
    isSmartTubeInstalled: Boolean,
    smartTubeState: SmartTubeState,
    sleepTimerRemainingSec: Int,
    phonePhotoCount: Int,
    updateState: AppUpdateState,
    currentVersionName: String,
    currentBuildCode: Int,
    installedCertShort: String,
    onBack: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetWallpaper: (String) -> Unit,
    onSetAccent: (String) -> Unit,
    onUpdateAmbientLighting: (glowLevel: Int?, animated: Boolean?) -> Unit,
    onUpdateAdGuardSettings: (ytAutoSkip: Boolean?, ytAutoMute: Boolean?, dnsLocalBlock: Boolean?) -> Unit,
    onLaunchOrInstallSmartTube: () -> Unit,
    onActivateAdGuardDns: () -> Unit,
    onSetFocusStyle: (String) -> Unit,
    onSetRemoteFocusSounds: (Boolean) -> Unit,
    onSetShowRemoteGuideBar: (Boolean) -> Unit,
    onBoostRam: () -> Unit,
    onSetSleepTimer: (Int) -> Unit,
    onUpdateParentalPin: (enabled: Boolean?, pinCode: String?, lockSettings: Boolean?, lockOriginalOs: Boolean?) -> Unit,
    onSetAutoLaunchOnBoot: (Boolean) -> Unit,
    onSaveGithubRepo: (String) -> Unit,
    onSetAutoCheckUpdates: (Boolean) -> Unit,
    onCheckUpdatesNow: (String) -> Unit,
    onDownloadInstallUpdate: () -> Unit,
    onUninstallForMigration: () -> Unit,
    onSetCity: (String) -> Unit,
    onSetCalcMethod: (String) -> Unit,
    onSetHijriOffset: (Int) -> Unit,
    onToggleWidget: (String, Boolean) -> Unit,
    onSetVolume: (Int) -> Unit,
    onSetMouseKeyCode: (Int) -> Unit,
    onSetNetworkKeyCode: (Int) -> Unit,
    onSetMouseSpeed: (Int) -> Unit,
    onToggleMouse: () -> Unit,
    onOpenAccessibilitySettings: () -> Unit,
    onToggleVpn: () -> Unit,
    onSetVpnProfile: (String, String?) -> Unit,
    onOpenVpnSettings: () -> Unit,
    onUpdateScreensaver: (
        timeoutMinutes: Int?,
        slideSeconds: Int?,
        source: String?,
        categoriesCsv: String?,
        includePhonePhotos: Boolean?,
        kenBurns: Boolean?,
        showClockWeather: Boolean?,
        showPrayer: Boolean?,
        showAzkarNotes: Boolean?,
        burnInProtection: Boolean?
    ) -> Unit,
    onPreviewScreensaver: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    isSpiritualAudioPlaying: Boolean,
    onUpdateSpiritualSettings: (
        guardWake: Boolean?,
        adhanOn: Boolean?,
        preMins: Int?,
        khushu: Boolean?,
        floatOverlay: Boolean?,
        autoDim: Boolean?,
        manualDim: Boolean?,
        dimStrength: Int?,
        autoAzkar: Boolean?,
        azkarVoice: Boolean?
    ) -> Unit,
    onTestPreAdhan: () -> Unit,
    onTestAdhan: () -> Unit,
    onPlayCurrentAzkar: () -> Unit,
    onStopSpiritualAudio: () -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    onReturnOriginalOs: () -> Unit,
    onOpenHomeChooser: () -> Unit,
    onOpenFallbackDefaults: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalAppStrings.current
    val focusManager = LocalFocusManager.current
    var captureTarget by remember { mutableStateOf<String?>(null) } // "MOUSE" or "NETWORK"
    var showSetPinModal by remember { mutableStateOf(false) }
    var showSafeDefaultsGuide by remember { mutableStateOf(false) }

    // Use rememberSaveable so TV IME / scroll recompositions NEVER wipe user-typed text!
    var customDnsInput by rememberSaveable { mutableStateOf(config.customDnsServer) }
    var githubRepoInput by rememberSaveable { mutableStateOf(config.githubUpdateRepo) }
    var lastSyncedRepoFromDb by remember { mutableStateOf(config.githubUpdateRepo) }

    // Sync only when DB value changes externally (e.g. saved from Phone app), never wiping local typing
    LaunchedEffect(config.githubUpdateRepo) {
        if (config.githubUpdateRepo != lastSyncedRepoFromDb) {
            lastSyncedRepoFromDb = config.githubUpdateRepo
            if (config.githubUpdateRepo.isNotBlank()) {
                githubRepoInput = config.githubUpdateRepo
            }
        }
    }

    val commitSaveGithubRepo = {
        val trimmed = githubRepoInput.trim()
        if (trimmed.isNotBlank()) {
            onSaveGithubRepo(trimmed)
        }
    }

    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { initialFocus.requestFocus() }
    }

    // Pause both In-App & Global Accessibility mouse key interception while recording a physical remote button!
    DisposableEffect(captureTarget) {
        MouseControlBus.setCapturingKey(captureTarget != null)
        onDispose {
            MouseControlBus.setCapturingKey(false)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(wallpaperKey = config.wallpaperKey, scrimAlpha = 0.78f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .focusRequester(initialFocus)
                        .tvFocusFrame(label = strings.back, shape = CircleShape)
                        .testTag("tv_settings_back_button")
                ) {
                    Icon(OfoqIcons.ArrowBack, contentDescription = strings.back, tint = Color.White)
                }
                Text(
                    text = strings.fullSettingsTitle,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                contentPadding = PaddingValues(bottom = 76.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. TV Remote Focus Clarity & Navigation Sounds
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_focus_card"), isHighlighted = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.Sparkle, contentDescription = null, tint = AccentAmber)
                                Text(
                                    text = if (strings.isArabic) "وضوح مؤشر الريموت وأصوات التنقل" else "TV Remote Focus Style & Sounds",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "اختر شكل الإطار الواضح الذي يحيط بالزر المحدد أثناء التنقل بالريموت للتعرف على مكانك فوراً:"
                                } else {
                                    "Choose how highlighted items appear when navigating with your TV remote:"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(TvFocusStyle.entries) { style ->
                                    val label = if (strings.isArabic) style.labelAr else style.labelEn
                                    FilterChip(
                                        selected = config.focusStyle.equals(style.key, ignoreCase = true),
                                        onClick = { onSetFocusStyle(style.key) },
                                        label = { Text(label) },
                                        modifier = Modifier.tvFocusFrame(label = label, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "أصوات تنقل هادئة عند التحرك والضغط بالريموت" else "Soft Remote Navigation Click Sounds",
                                checked = config.remoteFocusSounds,
                                onCheckedChange = onSetRemoteFocusSounds
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "إظهار شريط الدليل السفلي (اسم الزر المحدد الآن)" else "Show Bottom Remote Focus Guide Bar",
                                checked = config.showRemoteGuideBar,
                                onCheckedChange = onSetShowRemoteGuideBar
                            )
                        }
                    }
                }

                // 2. Virtual Mouse & Custom Remote Button Remapping (Instant + Global)
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_mouse_card"), isHighlighted = isMouseActive) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    text = if (strings.isArabic) "الماوس الافتراضي وتخصيص أزرار الريموت" else "Virtual Mouse & Remote Key Remap",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "يعمل الماوس الآن فوراً داخل أفق TV وبديل جوجل بدون فتح الإعدادات! اختر زر الريموت المفضل لك أدناه لتشغيله وإيقافه بضغطة واحدة."
                                } else {
                                    "Mouse works immediately inside Ofoq TV & Web Hub without Settings redirects! Pick your favorite remote key below."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val toggleMouseLabel = if (isMouseActive) {
                                    if (strings.isArabic) "إيقاف الماوس الآن" else "Turn Mouse OFF"
                                } else {
                                    if (strings.isArabic) "🖱️ تشغيل الماوس فوراً" else "🖱️ Activate Mouse Now"
                                }
                                Button(
                                    onClick = onToggleMouse,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isMouseActive) StatusOnline else MaterialTheme.colorScheme.primary,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = toggleMouseLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("settings_toggle_mouse_btn")
                                ) {
                                    Text(text = toggleMouseLabel, maxLines = 1)
                                }

                                val mouseKeyBtnLabel = "${if (strings.isArabic) "تحديد زر الماوس:" else "Bind Mouse Key:"} ${MouseControlBus.keyCodeDisplayName(config.mouseToggleKeyCode)}"
                                OutlinedButton(
                                    onClick = { captureTarget = "MOUSE" },
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = mouseKeyBtnLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("capture_mouse_key_btn")
                                ) {
                                    Text(text = mouseKeyBtnLabel, maxLines = 1)
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                val netBtnLabel = "${if (strings.isArabic) "زر الشبكة:" else "Net Key:"} ${MouseControlBus.keyCodeDisplayName(config.networkShortcutKeyCode)}"
                                OutlinedButton(
                                    onClick = { captureTarget = "NETWORK" },
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = netBtnLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("capture_network_key_btn")
                                ) {
                                    Text(text = netBtnLabel, maxLines = 1)
                                }

                                val accLabel = if (isMouseServiceRunning) {
                                    if (strings.isArabic) "✓ يعمل فوق كل التطبيقات" else "✓ Active Over All Apps"
                                } else {
                                    if (strings.isArabic) "تفعيل فوق التطبيقات الخارجية" else "Enable Over External Apps"
                                }
                                OutlinedButton(
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = accLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("enable_mouse_accessibility_btn")
                                ) {
                                    Text(
                                        text = accLabel,
                                        color = if (isMouseServiceRunning) StatusOnline else AccentAmber,
                                        maxLines = 1
                                    )
                                }
                            }

                            if (!isMouseServiceRunning) {
                                Text(
                                    text = if (strings.isArabic) {
                                        "ملاحظة (مرة واحدة فقط): ليعمل الماوس أيضاً فوق التطبيقات الخارجية مثل يوتيوب، اضغط (تفعيل فوق التطبيقات الخارجية) ⟵ إمكانية الوصول (Accessibility) ⟵ أفق TV ⟵ تشغيل."
                                    } else {
                                        "Optional 1-time step for external apps: tap Enable Over External Apps → Accessibility → Ofoq TV → ON."
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentAmber
                                )
                            }

                            // Quick preset remote buttons
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val presets = listOf(
                                    KeyEvent.KEYCODE_MENU to "MENU",
                                    KeyEvent.KEYCODE_INFO to "INFO",
                                    KeyEvent.KEYCODE_PROG_RED to "RED",
                                    KeyEvent.KEYCODE_PROG_BLUE to "BLUE",
                                    KeyEvent.KEYCODE_CAPTIONS to "SUBTITLE",
                                    KeyEvent.KEYCODE_VOLUME_MUTE to "MUTE"
                                )
                                items(presets) { (code, label) ->
                                    FilterChip(
                                        selected = config.mouseToggleKeyCode == code,
                                        onClick = { onSetMouseKeyCode(code) },
                                        label = { Text(label) },
                                        modifier = Modifier.tvFocusFrame(label = "زر $label", shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = if (strings.isArabic) "سرعة المؤشر: ${config.mouseSpeed}" else "Cursor Speed: ${config.mouseSpeed}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                OutlinedButton(
                                    onClick = { onSetMouseSpeed((config.mouseSpeed - 1).coerceAtLeast(1)) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .tvFocusFrame(label = if (strings.isArabic) "تبطيء الماوس" else "Slower Mouse", shape = RoundedCornerShape(12.dp))
                                        .testTag("mouse_speed_minus_btn")
                                ) {
                                    Text("−", style = MaterialTheme.typography.titleMedium)
                                }
                                Slider(
                                    value = config.mouseSpeed.toFloat(),
                                    onValueChange = { onSetMouseSpeed(it.toInt()) },
                                    valueRange = 1f..5f,
                                    steps = 3,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onSetMouseSpeed((config.mouseSpeed + 1).coerceAtMost(5)) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .tvFocusFrame(label = if (strings.isArabic) "تسريع الماوس" else "Faster Mouse", shape = RoundedCornerShape(12.dp))
                                        .testTag("mouse_speed_plus_btn")
                                ) {
                                    Text("+", style = MaterialTheme.typography.titleMedium)
                                }
                            }
                        }
                    }
                }

                // 3. Zero-Bloat 5-Category Non-Repeating Screensaver Galleries
                item {
                    val selectedCats = ScreensaverCategory.parseCsv(config.screensaverCategoriesCsv)
                    val totalSlides = ScreensaverCatalog.countForCategories(
                        categoriesCsv = config.screensaverCategoriesCsv,
                        includePhonePhotos = config.screensaverIncludePhonePhotos,
                        phonePhotoCount = phonePhotoCount
                    )
                    val estMinutes = ((totalSlides * config.screensaverSlideSeconds) / 60).coerceAtLeast(1)

                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_screensaver_card"), isHighlighted = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber)
                                Text(
                                    text = if (strings.isArabic) "شاشة التوقف المتجددة (بدون تكرار)" else "Non-Repeating Screensaver Galleries",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "اختر القوائم التي تحبها (يمكن اختيار أكثر من قائمة) — بدون أي زيادة في حجم التطبيق (~3 MB). المختار حالياً: $totalSlides خلفية ≈ $estMinutes دقيقة بدون تكرار!"
                                } else {
                                    "Pick your favorite galleries (multi-select) with zero APK bloat (~3 MB). Current mix: $totalSlides unique slides ≈ $estMinutes min without repeating!"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentEmerald
                            )

                            // 5 Category Multi-Select Chips
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(ScreensaverCategory.entries) { cat ->
                                    val isSelected = cat in selectedCats
                                    val catLabel = if (strings.isArabic) cat.labelAr else cat.labelEn
                                    FilterChip(
                                        selected = isSelected,
                                        onClick = {
                                            val next = if (isSelected && selectedCats.size > 1) {
                                                selectedCats - cat
                                            } else {
                                                selectedCats + cat
                                            }
                                            onUpdateScreensaver(
                                                null, null, null,
                                                ScreensaverCategory.toCsv(next),
                                                null, null, null, null, null, null
                                            )
                                        },
                                        label = { Text(catLabel) },
                                        leadingIcon = if (isSelected) {
                                            { Icon(OfoqIcons.Check, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                        } else null,
                                        modifier = Modifier.tvFocusFrame(label = catLabel, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "دمج صور الهاتف المرسلة مع القوائم ($phonePhotoCount صورة)" else "Mix Shared Phone Photos ($phonePhotoCount photos)",
                                checked = config.screensaverIncludePhonePhotos,
                                onCheckedChange = { v ->
                                    onUpdateScreensaver(null, null, null, null, v, null, null, null, null, null)
                                }
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val previewLabel = if (strings.isArabic) "معاينة شاشة التوقف الآن" else "Preview Now"
                                Button(
                                    onClick = onPreviewScreensaver,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = previewLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("preview_screensaver_btn")
                                ) {
                                    Icon(OfoqIcons.Play, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(previewLabel, maxLines = 1)
                                }
                                val dreamLabel = if (strings.isArabic) "شاشة توقف النظام" else "System Dream"
                                OutlinedButton(
                                    onClick = onOpenDreamSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = dreamLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("open_dream_settings_btn")
                                ) {
                                    Icon(OfoqIcons.Settings, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(dreamLabel, maxLines = 1)
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "بدء التشغيل التلقائي بعد خمول:" else "Auto-start after idle timeout:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(0, 1, 2, 3, 5, 10, 15)) { mins ->
                                    val lbl = if (mins == 0) (if (strings.isArabic) "إيقاف" else "Off")
                                    else (if (strings.isArabic) "$mins د" else "${mins}m")
                                    FilterChip(
                                        selected = config.screensaverTimeoutMinutes == mins,
                                        onClick = { onUpdateScreensaver(mins, null, null, null, null, null, null, null, null, null) },
                                        label = { Text(lbl) },
                                        modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "مدة عرض كل خلفية:" else "Slide duration:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(10, 18, 30, 60)) { sec ->
                                    val lbl = if (strings.isArabic) "$sec ثانية" else "${sec}s"
                                    FilterChip(
                                        selected = config.screensaverSlideSeconds == sec,
                                        onClick = { onUpdateScreensaver(null, sec, null, null, null, null, null, null, null, null) },
                                        label = { Text(lbl) },
                                        modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "تقريب سينمائي بطيء (Ken Burns)" else "Slow Cinematic Motion (Ken Burns)",
                                checked = config.screensaverKenBurns,
                                onCheckedChange = { v -> onUpdateScreensaver(null, null, null, null, null, v, null, null, null, null) }
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "الساعة العملاقة والتاريخ الهجري والطقس" else "Giant Clock, Hijri Date & Weather",
                                checked = config.screensaverShowClockWeather,
                                onCheckedChange = { v -> onUpdateScreensaver(null, null, null, null, null, null, v, null, null, null) }
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "العد التنازلي للصلاة وتنبيه الأذان" else "Next Prayer Countdown & Adhan Alert",
                                checked = config.screensaverShowPrayer,
                                onCheckedChange = { v -> onUpdateScreensaver(null, null, null, null, null, null, null, v, null, null) }
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "شريط الأذكار والملاحظات من الهاتف" else "Rotating Azkar & Phone Notes",
                                checked = config.screensaverShowAzkarNotes,
                                onCheckedChange = { v -> onUpdateScreensaver(null, null, null, null, null, null, null, null, v, null) }
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "حماية الشاشة من الاحتراق (تحريك بطيء)" else "OLED Burn-In Protection Shift",
                                checked = config.screensaverBurnInProtection,
                                onCheckedChange = { v -> onUpdateScreensaver(null, null, null, null, null, null, null, null, null, v) }
                            )
                        }
                    }
                }

                // 4. Quick RAM Boost Cleaner & Smart Sleep Timer
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_ram_sleep_card")) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.Storage, contentDescription = null, tint = AccentEmerald)
                                Text(
                                    text = if (strings.isArabic) "منظف الرام السريع ومؤقت النوم الذكي" else "RAM Boost Cleaner & Smart Sleep Timer",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "الرام المتاح حالياً: ${telemetry.ramFreeMb} MB من ${telemetry.ramTotalMb} MB • أوقف تطبيقات الخلفية بضغطة واحدة لتسريع التلفاز."
                                } else {
                                    "Available RAM: ${telemetry.ramFreeMb} MB / ${telemetry.ramTotalMb} MB • Free background memory in one tap."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            val boostLabel = if (strings.isArabic) "⚡ تنظيف الرام وتسريع الشاشة الآن" else "⚡ Boost RAM Now"
                            Button(
                                onClick = onBoostRam,
                                colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald, contentColor = ObsidianBg),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusFrame(label = boostLabel, shape = RoundedCornerShape(24.dp))
                                    .testTag("settings_boost_ram_btn")
                            ) {
                                Icon(OfoqIcons.Sparkle, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(boostLabel)
                            }

                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (sleepTimerRemainingSec > 0) {
                                    val minsLeft = (sleepTimerRemainingSec + 59) / 60
                                    if (strings.isArabic) "🌙 مؤقت النوم نشط — المتبقي $minsLeft دقيقة (كتم الصوت + شاشة داكنة):"
                                    else "🌙 Sleep Timer Active — $minsLeft min left:"
                                } else {
                                    if (strings.isArabic) "🌙 مؤقت النوم الذكي (كتم الصوت وتشغيل الشاشة الداكنة بعد):"
                                    else "🌙 Smart Sleep Timer (mutes audio & launches dark screensaver):"
                                },
                                style = MaterialTheme.typography.labelLarge,
                                color = if (sleepTimerRemainingSec > 0) AccentAmber else TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(listOf(0, 15, 30, 45, 60, 90)) { mins ->
                                    val lbl = if (mins == 0) (if (strings.isArabic) "إلغاء" else "Off")
                                    else (if (strings.isArabic) "$mins د" else "${mins}m")
                                    FilterChip(
                                        selected = (mins == 0 && sleepTimerRemainingSec == 0),
                                        onClick = { onSetSleepTimer(mins) },
                                        label = { Text(lbl) },
                                        modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }
                        }
                    }
                }

                // 5. Parental PIN Lock (Kids Safety)
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_pin_card")) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.Lock, contentDescription = null, tint = AccentAmber)
                                Text(
                                    text = if (strings.isArabic) "قفل الأطفال وحماية الإعدادات (PIN)" else "Parental PIN Lock",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "احمِ الإعدادات، النظام الصيني الأصلي، أو أي تطبيق محدد من صفحة التطبيقات برقم سري من 4 أرقام."
                                } else {
                                    "Protect Settings, Original TV OS, or any app (from the Apps screen) with a 4-digit PIN."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "تفعيل القفل بالرقم السري (الحالي: ${config.parentalPinCode})" else "Enable Parental PIN (Current: ${config.parentalPinCode})",
                                checked = config.parentalPinEnabled,
                                onCheckedChange = { onUpdateParentalPin(it, null, null, null) }
                            )
                            if (config.parentalPinEnabled) {
                                TvSwitchRow(
                                    label = if (strings.isArabic) "قفل صفحة إعدادات أفق TV بالرقم السري" else "Lock Ofoq TV Settings with PIN",
                                    checked = config.lockSettingsWithPin,
                                    onCheckedChange = { onUpdateParentalPin(null, null, it, null) }
                                )
                                TvSwitchRow(
                                    label = if (strings.isArabic) "قفل العودة للنظام الأصلي للتلفاز بالرقم السري" else "Lock Switch to Original TV OS with PIN",
                                    checked = config.lockOriginalOsWithPin,
                                    onCheckedChange = { onUpdateParentalPin(null, null, null, it) }
                                )
                                val changePinLbl = if (strings.isArabic) "تغيير الرقم السري (4 أرقام)" else "Change 4-Digit PIN"
                                OutlinedButton(
                                    onClick = { showSetPinModal = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusFrame(label = changePinLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("change_pin_btn")
                                ) {
                                    Icon(OfoqIcons.Lock, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(changePinLbl)
                                }
                            }
                        }
                    }
                }

                // 5.5 YouTube & TV 3-Layer Ad-Free Guard (Auto-Skip/Mute + SmartTube + AdGuard DNS)
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("settings_youtube_adguard_card"),
                        isHighlighted = config.ytAdAutoSkipEnabled || isSmartTubeInstalled
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.VpnShield, contentDescription = null, tint = AccentEmerald)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (strings.isArabic) "التخلص من إعلانات يوتيوب والتلفاز (حماية 3 طبقات)" else "YouTube & TV Ad-Free Guard (3 Layers)",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (strings.isArabic) {
                                            "تخطي وكتم إعلانات يوتيوب الرسمي تلقائياً + بديل SmartTube بدون إعلانات نهائياً + درع DNS"
                                        } else {
                                            "Auto-skip & mute official YouTube ads + ad-free SmartTube + local DNS blocker"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = TextSecondary
                                    )
                                }
                            }

                            // Live Stats Pill
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(AccentEmerald.copy(alpha = 0.12f))
                                    .border(1.dp, AccentEmerald.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (strings.isArabic) {
                                        "إعلانات يوتيوب المتخطاة: $ytAdsSkippedCount  •  إعلانات DNS المحجوبة: $vpnAdsBlockedCount"
                                    } else {
                                        "YouTube ads skipped: $ytAdsSkippedCount  •  DNS ads blocked: $vpnAdsBlockedCount"
                                    },
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AccentEmerald
                                )
                                Text(
                                    text = if (isMouseServiceRunning) {
                                        if (strings.isArabic) "● الحارس نشط" else "● Guard Active"
                                    } else {
                                        if (strings.isArabic) "○ يحتاج إمكانية الوصول" else "○ Enable Accessibility"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isMouseServiceRunning) StatusOnline else AccentAmber
                                )
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "تخطي إعلانات يوتيوب الرسمي تلقائياً فور ظهور زر التخطي" else "Auto-Skip Official YouTube Ads Instantly",
                                checked = config.ytAdAutoSkipEnabled,
                                onCheckedChange = { onUpdateAdGuardSettings(it, null, null) }
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "كتم صوت إعلان يوتيوب تلقائياً وإعادة الصوت عند عودة الفيديو" else "Auto-Mute YouTube Ads Until Video Resumes",
                                checked = config.ytAdAutoMuteEnabled,
                                onCheckedChange = { onUpdateAdGuardSettings(null, it, null) }
                            )
                            TvSwitchRow(
                                label = if (strings.isArabic) "حظر محلي فوري لنطاقات الإعلانات داخل درع DNS" else "Instant Local Ad-Domain Blocking in DNS Shield",
                                checked = config.dnsLocalAdBlockEnabled,
                                onCheckedChange = { onUpdateAdGuardSettings(null, null, it) }
                            )

                            if (!isMouseServiceRunning) {
                                val enableAccLbl = if (strings.isArabic) "تفعيل خدمة إمكانية الوصول لتشغيل التخطي والكتم التلقائي" else "Enable Accessibility for Auto-Skip & Auto-Mute"
                                OutlinedButton(
                                    onClick = onOpenAccessibilitySettings,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusFrame(label = enableAccLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("adguard_enable_accessibility_btn")
                                ) {
                                    Text(enableAccLbl, color = AccentAmber)
                                }
                            }

                            // Layer 2: SmartTube (100% Ad-Free YouTube for TV)
                            when (val st = smartTubeState) {
                                is SmartTubeState.Checking -> {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AccentEmerald)
                                        Text(
                                            text = if (strings.isArabic) "جارٍ جلب أحدث إصدار رسمي من SmartTube..." else "Fetching latest SmartTube release...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = AccentEmerald
                                        )
                                    }
                                }
                                is SmartTubeState.Downloading -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Text(
                                            text = if (strings.isArabic) {
                                                "جارٍ تنزيل SmartTube (${st.versionTag}) — ${st.progressPercent}% (${String.format("%.1f", st.downloadedMb)} / ${String.format("%.1f", st.totalMb)} MB)"
                                            } else {
                                                "Downloading SmartTube (${st.versionTag}) — ${st.progressPercent}%"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = AccentEmerald
                                        )
                                        LinearProgressIndicator(
                                            progress = { st.progressPercent / 100f },
                                            modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(4.dp)),
                                            color = AccentEmerald
                                        )
                                    }
                                }
                                is SmartTubeState.Error -> {
                                    Text(text = st.message, style = MaterialTheme.typography.bodySmall, color = StatusError)
                                }
                                else -> Unit
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val smartTubeLbl = when {
                                    isSmartTubeInstalled -> if (strings.isArabic) "▶ فتح SmartTube (بدون إعلانات)" else "▶ Open SmartTube (Ad-Free)"
                                    smartTubeState is SmartTubeState.ReadyToInstall -> if (strings.isArabic) "تثبيت SmartTube الآن" else "Install SmartTube Now"
                                    else -> if (strings.isArabic) "⬇ تنزيل SmartTube (يوتيوب بلا إعلانات)" else "⬇ Install SmartTube (Ad-Free YT)"
                                }
                                Button(
                                    onClick = onLaunchOrInstallSmartTube,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentEmerald, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = smartTubeLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("settings_smarttube_btn")
                                ) {
                                    Text(smartTubeLbl, maxLines = 1)
                                }

                                val dnsAdLbl = if (isVpnConnected && config.vpnDnsProfile == VpnDnsProfile.ADGUARD.key) {
                                    if (strings.isArabic) "✓ درع AdGuard نشط" else "✓ AdGuard DNS Active"
                                } else {
                                    if (strings.isArabic) "🛡 تفعيل درع AdGuard DNS" else "🛡 Enable AdGuard DNS"
                                }
                                OutlinedButton(
                                    onClick = onActivateAdGuardDns,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = dnsAdLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("settings_activate_adguard_dns_btn")
                                ) {
                                    Text(dnsAdLbl, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // 6. One-Tap Built-In VPN DNS Shield
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_vpn_card"), isHighlighted = isVpnConnected) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    OfoqIcons.VpnShield,
                                    contentDescription = null,
                                    tint = if (isVpnConnected) AccentEmerald else MaterialTheme.colorScheme.primary
                                )
                                Column {
                                    Text(
                                        text = if (strings.isArabic) "درع VPN السريع (ضغطة واحدة)" else "One-Tap VPN DNS Shield",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = if (isVpnConnected) {
                                            if (strings.isArabic) "متصل عبر $vpnActiveDns • طلبات محمية: $vpnQueriesProtected • إعلانات محجوبة: $vpnAdsBlockedCount"
                                            else "Active via $vpnActiveDns • Protected: $vpnQueriesProtected • Ads blocked: $vpnAdsBlockedCount"
                                        } else {
                                            if (strings.isArabic) "حماية فورية وتجاوز حجب DNS وحجب الإعلانات بدون حساب"
                                            else "Instant privacy DNS & ad-block tunnel with zero account"
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = if (isVpnConnected) AccentEmerald else TextSecondary
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VpnDnsProfile.entries) { profile ->
                                    val lbl = if (strings.isArabic) profile.labelAr else profile.labelEn
                                    FilterChip(
                                        selected = config.vpnDnsProfile == profile.key,
                                        onClick = { onSetVpnProfile(profile.key, customDnsInput) },
                                        label = { Text(lbl) },
                                        modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            if (config.vpnDnsProfile == VpnDnsProfile.CUSTOM.key) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    val saveDns = {
                                        onSetVpnProfile(VpnDnsProfile.CUSTOM.key, customDnsInput)
                                        focusManager.clearFocus()
                                    }
                                    OutlinedTextField(
                                        value = customDnsInput,
                                        onValueChange = { customDnsInput = it },
                                        placeholder = { Text("1.1.1.1") },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                                        keyboardActions = KeyboardActions(onDone = { saveDns() }),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvRemoteTextInputTarget(
                                                fieldId = "settings_custom_dns",
                                                label = if (strings.isArabic) "خادم DNS المخصص" else "Custom DNS",
                                                shape = RoundedCornerShape(12.dp),
                                                currentTextProvider = { customDnsInput },
                                                onTextChanged = { customDnsInput = it },
                                                onSubmit = saveDns
                                            )
                                    )
                                    Button(
                                        onClick = saveDns,
                                        modifier = Modifier.tvFocusFrame(label = if (strings.isArabic) "حفظ" else "Save", shape = RoundedCornerShape(24.dp))
                                    ) {
                                        Text(if (strings.isArabic) "حفظ" else "Save")
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                val vpnLbl = if (isVpnConnected) (if (strings.isArabic) "إيقاف VPN" else "Disconnect VPN")
                                else (if (strings.isArabic) "تشغيل VPN الآن" else "Connect VPN Now")
                                Button(
                                    onClick = onToggleVpn,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isVpnConnected) AccentEmerald else MaterialTheme.colorScheme.primary,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = vpnLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("settings_vpn_toggle_btn")
                                ) {
                                    Icon(OfoqIcons.VpnShield, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(vpnLbl)
                                }
                                val sysVpnLbl = if (strings.isArabic) "إعدادات VPN بالنظام" else "System VPN"
                                OutlinedButton(
                                    onClick = onOpenVpnSettings,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = sysVpnLbl, shape = RoundedCornerShape(24.dp))
                                ) {
                                    Text(sysVpnLbl)
                                }
                            }
                        }
                    }
                }

                // 7. GitHub Releases In-App Auto-Updater
                item {
                    val hasUpdate = updateState is AppUpdateState.UpdateAvailable || updateState is AppUpdateState.ReadyToInstall
                    GlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_updater_card"),
                        isHighlighted = hasUpdate
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    OfoqIcons.Refresh,
                                    contentDescription = null,
                                    tint = if (hasUpdate) AccentEmerald else MaterialTheme.colorScheme.primary
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (strings.isArabic) "التحديث التلقائي للتطبيق (GitHub Releases)" else "In-App Auto-Updater (GitHub Releases)",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    val certSuffix = if (installedCertShort.isNotBlank()) " • ID:$installedCertShort" else ""
                                    Text(
                                        text = if (strings.isArabic) {
                                            "الإصدار المثبّت حالياً: v$currentVersionName • رقم البناء #$currentBuildCode$certSuffix"
                                        } else {
                                            "Installed version: v$currentVersionName • Build #$currentBuildCode$certSuffix"
                                        },
                                        fontFamily = SpaceGroteskFontFamily,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Text(
                                text = if (strings.isArabic) {
                                    "أدخل اسم مستودع GitHub مرة واحدة (مثل username/ofoq-tv). عند رفع أي إصدار جديد على GitHub سيكتشفه التلفاز وينزّله ويثبّته فوق النسخة القديمة تلقائياً بدون حذف بياناتك."
                                } else {
                                    "Enter your GitHub repository once (e.g. username/ofoq-tv). Whenever you publish a new GitHub Release, the TV downloads and installs it seamlessly over the old app."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                OutlinedTextField(
                                    value = githubRepoInput,
                                    onValueChange = { githubRepoInput = it },
                                    placeholder = { Text("username/repo") },
                                    singleLine = true,
                                    keyboardOptions = KeyboardOptions(
                                        imeAction = ImeAction.Done,
                                        autoCorrectEnabled = false
                                    ),
                                    keyboardActions = KeyboardActions(
                                        onDone = {
                                            commitSaveGithubRepo()
                                            focusManager.clearFocus()
                                        }
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .weight(1f)
                                        .onPreviewKeyEvent { keyEvent ->
                                            if (keyEvent.type == KeyEventType.KeyDown &&
                                                (keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_ENTER ||
                                                    keyEvent.nativeKeyEvent.keyCode == KeyEvent.KEYCODE_NUMPAD_ENTER)
                                            ) {
                                                commitSaveGithubRepo()
                                                focusManager.clearFocus()
                                                true
                                            } else false
                                        }
                                        .tvRemoteTextInputTarget(
                                            fieldId = "settings_github_repo",
                                            label = if (strings.isArabic) "رابط مستودع GitHub للتحديثات" else "GitHub Update Repo",
                                            shape = RoundedCornerShape(12.dp),
                                            currentTextProvider = { githubRepoInput },
                                            onTextChanged = { githubRepoInput = it },
                                            onSubmit = {
                                                commitSaveGithubRepo()
                                                focusManager.clearFocus()
                                            },
                                            onFocusLost = {
                                                val trimmed = githubRepoInput.trim()
                                                if (trimmed.isNotBlank() && trimmed != config.githubUpdateRepo) {
                                                    onSaveGithubRepo(trimmed)
                                                }
                                            }
                                        )
                                        .testTag("github_repo_input")
                                )
                                val saveRepoLabel = if (strings.isArabic) "حفظ المستودع" else "Save Repo"
                                Button(
                                    onClick = {
                                        commitSaveGithubRepo()
                                        focusManager.clearFocus()
                                    },
                                    modifier = Modifier
                                        .tvFocusFrame(label = saveRepoLabel, shape = RoundedCornerShape(24.dp))
                                        .testTag("save_github_repo_btn")
                                ) {
                                    Text(saveRepoLabel, maxLines = 1)
                                }
                            }

                            if (config.githubUpdateRepo.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(OfoqIcons.CheckCircle, contentDescription = null, tint = StatusOnline, modifier = Modifier.size(18.dp))
                                    Text(
                                        text = if (strings.isArabic) "✓ المستودع المحفوظ حالياً: ${config.githubUpdateRepo} (يمكنك أيضاً تعديله من تطبيق الهاتف)"
                                        else "✓ Saved repo: ${config.githubUpdateRepo} (also editable from Phone app)",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StatusOnline
                                    )
                                }
                            } else {
                                Text(
                                    text = if (strings.isArabic) "تلميح: اضغط موافق بالكيبورد أو اكتب الرابط من تطبيق الهاتف وسيُحفظ تلقائياً."
                                    else "Tip: press Done on keyboard or set this directly from your Phone app.",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = AccentAmber
                                )
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "الفحص التلقائي للتحديثات عند فتح أفق TV" else "Automatically Check for Updates on Launch",
                                checked = config.autoCheckUpdates,
                                onCheckedChange = onSetAutoCheckUpdates
                            )

                            // Live Update State Panel
                            when (val st = updateState) {
                                AppUpdateState.Idle -> Unit

                                AppUpdateState.Checking -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.padding(vertical = 4.dp)
                                    ) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.5.dp,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        Text(
                                            text = if (strings.isArabic) "جارٍ التحقق من أحدث إصدار على GitHub..." else "Checking GitHub for the latest release...",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                    }
                                }

                                is AppUpdateState.UpToDate -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(OfoqIcons.CheckCircle, contentDescription = null, tint = StatusOnline)
                                        Text(
                                            text = if (strings.isArabic) {
                                                "أنت تستخدم أحدث إصدار بالفعل (${st.latestTag})"
                                            } else {
                                                "You are already on the latest version (${st.latestTag})"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = StatusOnline
                                        )
                                    }
                                }

                                is AppUpdateState.UpdateAvailable -> {
                                    val sizeMb = String.format(java.util.Locale.US, "%.1f MB", st.apkSizeBytes / (1024f * 1024f))
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(14.dp))
                                            .background(AccentEmerald.copy(alpha = 0.14f))
                                            .border(1.dp, AccentEmerald.copy(alpha = 0.5f), RoundedCornerShape(14.dp))
                                            .padding(12.dp)
                                    ) {
                                        Text(
                                            text = if (strings.isArabic) {
                                                "🚀 تحديث جديد متوفر: ${st.latestTag} ($sizeMb)"
                                            } else {
                                                "🚀 New Update Available: ${st.latestTag} ($sizeMb)"
                                            },
                                            style = MaterialTheme.typography.titleMedium,
                                            color = AccentEmerald
                                        )
                                        if (st.releaseNotes.isNotBlank()) {
                                            Text(
                                                text = st.releaseNotes,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White,
                                                maxLines = 3
                                            )
                                        }
                                        val downloadLbl = if (strings.isArabic) "تنزيل وتثبيت التحديث الآن" else "Download & Install Update"
                                        Button(
                                            onClick = onDownloadInstallUpdate,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = AccentEmerald,
                                                contentColor = ObsidianBg
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .tvFocusFrame(label = downloadLbl, shape = RoundedCornerShape(24.dp))
                                                .testTag("download_install_update_btn")
                                        ) {
                                            Icon(OfoqIcons.Refresh, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(downloadLbl)
                                        }
                                    }
                                }

                                is AppUpdateState.Downloading -> {
                                    val dlText = String.format(
                                        java.util.Locale.US,
                                        "%.1f / %.1f MB (%d%%)",
                                        st.downloadedMb,
                                        st.totalMb,
                                        st.progressPercent
                                    )
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = if (strings.isArabic) "جارٍ تنزيل الإصدار ${st.latestTag}... $dlText"
                                            else "Downloading ${st.latestTag}... $dlText",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = MaterialTheme.colorScheme.primary
                                        )
                                        LinearProgressIndicator(
                                            progress = { (st.progressPercent / 100f).coerceIn(0f, 1f) },
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(4.dp)),
                                            color = AccentEmerald
                                        )
                                    }
                                }

                                is AppUpdateState.ReadyToInstall -> {
                                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        if (st.signatureMismatch) {
                                            Column(
                                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(12.dp))
                                                    .background(AccentAmber.copy(alpha = 0.16f))
                                                    .border(1.dp, AccentAmber.copy(alpha = 0.65f), RoundedCornerShape(12.dp))
                                                    .padding(10.dp)
                                            ) {
                                                Text(
                                                    text = if (strings.isArabic) {
                                                        "⚠️ تنبيه لمرة واحدة فقط: النسخة المثبتة حالياً موقّعة بمفتاح قديم (${st.installedCertShort}) مختلف عن المفتاح الثابت الجديد (${st.downloadedCertShort}). يجب حذف النسخة القديمة مرة واحدة فقط وتثبيت النسخة الجديدة، وبعدها ستتحدث جميع الإصدارات تلقائياً بدون حذف أبداً."
                                                    } else {
                                                        "⚠️ One-time notice: current app key (${st.installedCertShort}) differs from the new permanent key (${st.downloadedCertShort}). Uninstall once, install the new release, and all future updates will install in-place."
                                                    },
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = AccentAmber
                                                )
                                                val uninstallLbl = if (strings.isArabic) "فتح شاشة حذف النسخة القديمة" else "Uninstall Old Version"
                                                OutlinedButton(
                                                    onClick = onUninstallForMigration,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .tvFocusFrame(label = uninstallLbl, shape = RoundedCornerShape(24.dp))
                                                        .testTag("uninstall_old_migration_btn")
                                                ) {
                                                    Text(uninstallLbl, color = AccentAmber)
                                                }
                                            }
                                        }
                                        val installLbl = if (strings.isArabic) "تثبيت التحديث الجاهز (${st.latestTag})" else "Install Ready Update (${st.latestTag})"
                                        Button(
                                            onClick = onDownloadInstallUpdate,
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StatusOnline,
                                                contentColor = ObsidianBg
                                            ),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .tvFocusFrame(label = installLbl, shape = RoundedCornerShape(24.dp))
                                                .testTag("install_ready_update_btn")
                                        ) {
                                            Icon(OfoqIcons.CheckCircle, contentDescription = null)
                                            Spacer(Modifier.width(6.dp))
                                            Text(installLbl)
                                        }
                                    }
                                }

                                is AppUpdateState.Error -> {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(OfoqIcons.Warning, contentDescription = null, tint = StatusError)
                                        Text(
                                            text = st.message,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = StatusError
                                        )
                                    }
                                }
                            }

                            val checkNowLbl = if (strings.isArabic) "فحص التحديثات الآن" else "Check for Updates Now"
                            OutlinedButton(
                                onClick = {
                                    focusManager.clearFocus()
                                    onCheckUpdatesNow(githubRepoInput)
                                },
                                enabled = updateState !is AppUpdateState.Checking && updateState !is AppUpdateState.Downloading,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .tvFocusFrame(label = checkNowLbl, shape = RoundedCornerShape(24.dp))
                                    .testTag("check_updates_now_btn")
                            ) {
                                Icon(OfoqIcons.Refresh, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(checkNowLbl)
                            }
                        }
                    }
                }

                // 7B. Adhan, 10-Min Pre-Adhan Reminder, Khushu Mode, Azkar & Auto Night Dimming
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_adhan_azkar_card")) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber)
                                Text(
                                    text = if (strings.isArabic) "الأذان، التذكيرات، الأذكار والراحة الليلية" else "Adhan, Reminders, Azkar & Night Comfort",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "تنبيه صوتي ومرئي وقت الأذان (نغمة هادئة + صوت عربي)" else "Adhan Voice & Chime Alert at Prayer Time",
                                checked = config.adhanAlertEnabled,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, v, null, null, null, null, null, null, null, null) }
                            )

                            Text(
                                text = if (strings.isArabic) "التذكير قبل الأذان بـ:" else "Pre-Adhan Reminder:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val reminderOpts = listOf(0, 5, 10, 15, 20)
                                items(reminderOpts) { mins ->
                                    val lbl = if (mins == 0) {
                                        if (strings.isArabic) "إيقاف" else "Off"
                                    } else {
                                        if (strings.isArabic) "$mins دقائق" else "$mins min"
                                    }
                                    TvSelectChip(
                                        label = lbl,
                                        selected = config.preAdhanReminderMinutes == mins,
                                        onClick = { onUpdateSpiritualSettings(null, null, mins, null, null, null, null, null, null, null) }
                                    )
                                }
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "وضع الخشوع التلقائي (خفض الصوت + دعاء ما بعد الأذان)" else "Auto Khushu Mode (Duck Media + Duaa After Adhan)",
                                checked = config.khushuAutoDuckEnabled,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, null, null, v, null, null, null, null, null, null) }
                            )

                            TvSwitchRow(
                                label = if (strings.isArabic) "إظهار تنبيه الأذان والتذكير حتى فوق التطبيقات (يوتيوب وغيره)" else "Show Floating Prayer Banner Over External Apps (YouTube)",
                                checked = config.floatingAdhanOverlayEnabled,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, null, null, null, v, null, null, null, null, null) }
                            )

                            TvSwitchRow(
                                label = if (strings.isArabic) "أذكار الصباح والمساء التلقائية في أوقاتها" else "Automatic Morning & Evening Azkar",
                                checked = config.autoMorningEveningAzkar,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, null, null, null, null, null, null, null, v, null) }
                            )

                            TvSwitchRow(
                                label = if (strings.isArabic) "قراءة صوتية تلقائية للأذكار في وقتها" else "Spoken Audio Recitation for Azkar",
                                checked = config.azkarVoiceEnabled,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, null, null, null, null, null, null, null, null, v) }
                            )

                            TvSwitchRow(
                                label = if (strings.isArabic) "تعتيم ليلي تلقائي مريح للعين (10 مساءً – 5 فجراً)" else "Automatic Eye-Comfort Night Dimming (22:00 – 05:00)",
                                checked = config.autoNightDimEnabled,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, null, null, null, null, v, null, null, null, null) }
                            )

                            TvSwitchRow(
                                label = if (strings.isArabic) "تفعيل التعتيم الليلي الآن يدوياً" else "Enable Night Comfort Dimming Now",
                                checked = config.manualNightDimActive,
                                onCheckedChange = { v -> onUpdateSpiritualSettings(null, null, null, null, null, null, v, null, null, null) }
                            )

                            Text(
                                text = if (strings.isArabic) "شدة التعتيم الليلي:" else "Night Dimming Strength:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val levels = listOf(
                                    1 to if (strings.isArabic) "خفيف (22%)" else "Light",
                                    2 to if (strings.isArabic) "متوسط (38%)" else "Medium",
                                    3 to if (strings.isArabic) "عميق (54%)" else "Deep"
                                )
                                items(levels) { (lvl, lbl) ->
                                    TvSelectChip(
                                        label = lbl,
                                        selected = config.nightDimStrength == lvl,
                                        onClick = { onUpdateSpiritualSettings(null, null, null, null, null, null, null, lvl, null, null) }
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val testPreLbl = if (strings.isArabic) "تجربة التذكير (10 د)" else "Test Pre-Adhan"
                                OutlinedButton(
                                    onClick = onTestPreAdhan,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = testPreLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("test_pre_adhan_btn")
                                ) {
                                    Text(testPreLbl, maxLines = 1)
                                }
                                val testAdhanLbl = if (strings.isArabic) "تجربة الأذان والخشوع" else "Test Adhan"
                                Button(
                                    onClick = onTestAdhan,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentAmber, contentColor = ObsidianBg),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = testAdhanLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("test_adhan_btn")
                                ) {
                                    Text(testAdhanLbl, maxLines = 1)
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                val azkarLbl = if (strings.isArabic) "استماع لأذكار الوقت الآن" else "Listen to Azkar"
                                OutlinedButton(
                                    onClick = onPlayCurrentAzkar,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = azkarLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("play_azkar_settings_btn")
                                ) {
                                    Text(azkarLbl, maxLines = 1)
                                }
                                if (isSpiritualAudioPlaying) {
                                    val stopLbl = if (strings.isArabic) "إيقاف الصوت" else "Stop Audio"
                                    OutlinedButton(
                                        onClick = onStopSpiritualAudio,
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvFocusFrame(label = stopLbl, shape = RoundedCornerShape(24.dp))
                                            .testTag("stop_spiritual_audio_btn")
                                    ) {
                                        Text(stopLbl, color = StatusError, maxLines = 1)
                                    }
                                }
                            }
                        }
                    }
                }

                // 8. Default Launcher Lock-In & Safe Original Factory OS Fallback
                item {
                    GlassCard(
                        modifier = Modifier.fillMaxWidth().testTag("settings_original_os_card"),
                        isHighlighted = !telemetry.isDefaultHomeLauncher
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(
                                    OfoqIcons.Home,
                                    contentDescription = null,
                                    tint = if (telemetry.isDefaultHomeLauncher) StatusOnline else AccentAmber
                                )
                                Text(
                                    text = if (strings.isArabic) "تثبيت واجهة أفق TV والنظام الأصلي" else strings.originalSystemTitle,
                                    style = MaterialTheme.typography.titleLarge,
                                    color = if (telemetry.isDefaultHomeLauncher) StatusOnline else AccentAmber
                                )
                            }

                            // Default Home Launcher Status Badge
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(
                                        if (telemetry.isDefaultHomeLauncher) StatusOnline.copy(alpha = 0.14f)
                                        else AccentAmber.copy(alpha = 0.14f)
                                    )
                                    .border(
                                        1.dp,
                                        if (telemetry.isDefaultHomeLauncher) StatusOnline.copy(alpha = 0.5f)
                                        else AccentAmber.copy(alpha = 0.5f),
                                        RoundedCornerShape(12.dp)
                                    )
                                    .padding(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (telemetry.isDefaultHomeLauncher) OfoqIcons.CheckCircle else OfoqIcons.Warning,
                                    contentDescription = null,
                                    tint = if (telemetry.isDefaultHomeLauncher) StatusOnline else AccentAmber
                                )
                                Text(
                                    text = if (telemetry.isDefaultHomeLauncher) {
                                        if (strings.isArabic) "✓ أفق TV مثبّت كواجهة افتراضية دائمة — لن يعود التلفاز للواجهة القديمة عند الضغط على Home أو الرجوع."
                                        else "✓ Ofoq TV is set as your permanent Default Home Launcher."
                                    } else {
                                        if (strings.isArabic) "⚠ أفق TV ليس الواجهة الافتراضية بعد — اضغط (تعيين كواجهة افتراضية) واختر أفق TV دائماً (Always) حتى لا يعود للواجهة الصينية."
                                        else "⚠ Ofoq TV is not your default launcher yet — tap Set as Default and choose Always."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                            }

                            TvSwitchRow(
                                label = if (strings.isArabic) "تشغيل أفق TV تلقائياً فور إقلاع التلفاز" else "Auto-Launch Ofoq TV on TV Boot",
                                checked = config.autoLaunchOnBoot,
                                onCheckedChange = onSetAutoLaunchOnBoot
                            )

                            TvSwitchRow(
                                label = if (strings.isArabic) "منع شاشة التوقف القديمة وإعادة فتح أفق TV عند الاستيقاظ" else "Block Old Factory Screensaver & Reopen on Wake",
                                checked = config.blockOldScreensaverAndGuardWake,
                                onCheckedChange = { enabled ->
                                    onUpdateSpiritualSettings(enabled, null, null, null, null, null, null, null, null, null)
                                }
                            )

                            Text(
                                text = if (strings.isArabic) {
                                    "ضمان أمان 100%: الواجهة الأصلية للتلفاز لا تُحذف ولا تُعطّل أبداً، وتبقى سليمة تماماً كخيار احتياطي للعودة إليها بضغطة واحدة في أي وقت."
                                } else {
                                    "100% Safe: Your original factory TV launcher is NEVER uninstalled or disabled and always stays ready as a 1-tap fallback."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = AccentEmerald
                            )
                            if (telemetry.fallbackLauncherLabel != null) {
                                Text(
                                    text = "${if (strings.isArabic) "النظام الاحتياطي السليم المكتشف:" else "Detected safe fallback launcher:"} ${telemetry.fallbackLauncherLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onOpenHomeChooser,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (telemetry.isDefaultHomeLauncher) MaterialTheme.colorScheme.primary else AccentEmerald,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = strings.setAsDefaultLauncher, shape = RoundedCornerShape(24.dp))
                                        .testTag("set_default_launcher_btn")
                                ) {
                                    Icon(OfoqIcons.Home, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.setAsDefaultLauncher, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onReturnOriginalOs,
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = strings.switchToOriginalOs, shape = RoundedCornerShape(24.dp))
                                        .testTag("return_original_os_btn")
                                ) {
                                    Icon(OfoqIcons.Swap, contentDescription = null, tint = AccentAmber)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.switchToOriginalOs, color = AccentAmber, maxLines = 1)
                                }
                            }
                            if (!telemetry.isDefaultHomeLauncher) {
                                val safeDefaultsLbl = if (strings.isArabic) {
                                    "إلغاء الاختيار التلقائي للواجهة القديمة فقط (بدون حذف)"
                                } else {
                                    "Clear Old Launcher Default Only (Never Uninstalls)"
                                }
                                OutlinedButton(
                                    onClick = { showSafeDefaultsGuide = true },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .tvFocusFrame(label = safeDefaultsLbl, shape = RoundedCornerShape(24.dp))
                                        .testTag("safe_clear_old_defaults_btn")
                                ) {
                                    Icon(OfoqIcons.Settings, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Spacer(Modifier.width(6.dp))
                                    Text(safeDefaultsLbl, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // 8. Network & Offline Phone Pairing Card
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.Wifi, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(strings.networkAndPairing, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                PairingMatrixVisual(payload = "${telemetry.localIp}:$OFOQ_LAN_PORT")
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Text(strings.localIpAddress, style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                                    Text(
                                        text = "${telemetry.localIp}:$OFOQ_LAN_PORT",
                                        fontFamily = SpaceGroteskFontFamily,
                                        style = MaterialTheme.typography.headlineMedium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(text = strings.offlineReadyHint, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                            }
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                item {
                                    OutlinedButton(
                                        onClick = { onOpenSystemSettings(Settings.ACTION_WIFI_SETTINGS) },
                                        modifier = Modifier.tvFocusFrame(label = strings.openAndroidWifi, shape = RoundedCornerShape(24.dp))
                                    ) {
                                        Text(strings.openAndroidWifi)
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { onOpenSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) },
                                        modifier = Modifier.tvFocusFrame(label = strings.openAndroidBluetooth, shape = RoundedCornerShape(24.dp))
                                    ) {
                                        Text(strings.openAndroidBluetooth)
                                    }
                                }
                                item {
                                    OutlinedButton(
                                        onClick = { onOpenSystemSettings(Settings.ACTION_SETTINGS) },
                                        modifier = Modifier.tvFocusFrame(label = strings.openAndroidSettings, shape = RoundedCornerShape(24.dp))
                                    ) {
                                        Text(strings.openAndroidSettings)
                                    }
                                }
                            }
                        }
                    }
                }

                // 9. Display, Wallpapers, Accent & Sound
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.displayAndLook, style = MaterialTheme.typography.titleLarge, color = Color.White)

                            val wallpapers = listOf(
                                Triple("arch", "معمار أندلسي", "Andalusian Art"),
                                Triple("ocean", "شاطئ القمر", "Moonlit Ocean"),
                                Triple("aurora", "شفق الجبال", "Aurora Peaks"),
                                Triple("desert", "صحراء ليلية", "Starlit Desert"),
                                Triple("cinema", "زجاج سينمائي", "Obsidian Cinema")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(wallpapers) { (key, ar, en) ->
                                    val selected = config.wallpaperKey == key
                                    val wpLabel = if (strings.isArabic) ar else en
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(126.dp)
                                            .tvFocusFrame(label = wpLabel, shape = RoundedCornerShape(14.dp), onClick = { onSetWallpaper(key) })
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .padding(6.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = wallpaperDrawableForKey(key)),
                                            contentDescription = wpLabel,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(text = wpLabel, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "8 ثيمات سينمائية داكنة متكاملة (تغيّر الخلفية والبطاقات والتوهج):" else "8 Full Dark Cinematic Themes:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(OfoqAccent.entries) { accent ->
                                    val lbl = if (strings.isArabic) accent.labelAr else accent.labelEn
                                    val isSelected = config.accentKey.equals(accent.key, ignoreCase = true)
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier
                                            .width(122.dp)
                                            .clip(RoundedCornerShape(16.dp))
                                            .background(accent.bgElevated)
                                            .border(
                                                width = if (isSelected) 2.5.dp else 1.dp,
                                                color = if (isSelected) accent.primary else Color.White.copy(alpha = 0.16f),
                                                shape = RoundedCornerShape(16.dp)
                                            )
                                            .tvFocusFrame(label = lbl, shape = RoundedCornerShape(16.dp), onClick = { onSetAccent(accent.key) })
                                            .padding(horizontal = 10.dp, vertical = 10.dp)
                                            .testTag("tv_theme_swatch_${accent.key}")
                                    ) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(20.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.primary)
                                                    .border(1.5.dp, Color.White.copy(alpha = 0.55f), CircleShape)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.secondary)
                                            )
                                            Box(
                                                modifier = Modifier
                                                    .size(14.dp)
                                                    .clip(CircleShape)
                                                    .background(accent.bgDeep)
                                                    .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                            )
                                        }
                                        Text(
                                            text = lbl,
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isSelected) accent.primary else Color.White,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "تأثيرات الإضاءة المحيطية الخافتة:" else "Soft Ambient Lighting Intensity:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val glowLevels = listOf(
                                    0 to if (strings.isArabic) "إيقاف" else "Off",
                                    1 to if (strings.isArabic) "هادئة" else "Subtle",
                                    2 to if (strings.isArabic) "سينمائية" else "Cinematic",
                                    3 to if (strings.isArabic) "غنية" else "Rich"
                                )
                                items(glowLevels) { (lvl, lbl) ->
                                    TvSelectChip(
                                        label = lbl,
                                        selected = config.ambientGlowLevel == lvl,
                                        onClick = { onUpdateAmbientLighting(lvl, null) }
                                    )
                                }
                            }
                            TvSwitchRow(
                                label = if (strings.isArabic) "حركة تنفّس بطيئة وناعمة للإضاءة المحيطية" else "Slow Breathing Motion for Ambient Lighting",
                                checked = config.ambientGlowAnimated,
                                onCheckedChange = { onUpdateAmbientLighting(null, it) }
                            )

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(strings.volume, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                OutlinedButton(
                                    onClick = { onSetVolume((telemetry.volumePercent - 10).coerceAtLeast(0)) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .tvFocusFrame(label = if (strings.isArabic) "خفض الصوت" else "Volume Down", shape = RoundedCornerShape(12.dp))
                                        .testTag("settings_volume_minus_btn")
                                ) {
                                    Text("−", style = MaterialTheme.typography.titleMedium)
                                }
                                Slider(
                                    value = telemetry.volumePercent.toFloat(),
                                    onValueChange = { onSetVolume(it.toInt()) },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.weight(1f)
                                )
                                OutlinedButton(
                                    onClick = { onSetVolume((telemetry.volumePercent + 10).coerceAtMost(100)) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .tvFocusFrame(label = if (strings.isArabic) "رفع الصوت" else "Volume Up", shape = RoundedCornerShape(12.dp))
                                        .testTag("settings_volume_plus_btn")
                                ) {
                                    Text("+", style = MaterialTheme.typography.titleMedium)
                                }
                                Text("${telemetry.volumePercent}%", fontFamily = SpaceGroteskFontFamily, color = Color.White)
                            }
                        }
                    }
                }

                // 10. Widgets Visibility Toggle
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.widgetsVisibility, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            widgets.sortedBy { it.sortOrder }.forEach { widget ->
                                TvSwitchRow(
                                    label = widgetDisplayName(widget.widgetId, strings),
                                    checked = widget.enabled,
                                    onCheckedChange = { onToggleWidget(widget.widgetId, it) }
                                )
                            }
                        }
                    }
                }

                // 11. Language, Prayer City, Method & Hijri Offset
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(strings.prayerAndLanguage, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            if (config.useCustomGpsLocation && config.customCityName.isNotBlank()) {
                                Text(
                                    text = if (strings.isArabic) "✓ المنطقة مضبوطة عبر GPS الهاتف: ${config.customCityName}" else "✓ Synced via Phone GPS: ${config.customCityName}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AccentEmerald
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                FilterChip(
                                    selected = config.languageCode == "ar",
                                    onClick = { onSetLanguage("ar") },
                                    label = { Text("العربية (RTL)") },
                                    modifier = Modifier
                                        .tvFocusFrame(label = "العربية", shape = RoundedCornerShape(10.dp))
                                        .testTag("lang_ar_chip")
                                )
                                FilterChip(
                                    selected = config.languageCode == "en",
                                    onClick = { onSetLanguage("en") },
                                    label = { Text("English (LTR)") },
                                    modifier = Modifier
                                        .tvFocusFrame(label = "English", shape = RoundedCornerShape(10.dp))
                                        .testTag("lang_en_chip")
                                )
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PrayerTimeEngine.cities) { city ->
                                    val lbl = if (strings.isArabic) city.nameAr else city.nameEn
                                    FilterChip(
                                        selected = !config.useCustomGpsLocation && config.cityKey == city.key,
                                        onClick = { onSetCity(city.key) },
                                        label = { Text(lbl) },
                                        modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CalcMethod.entries) { method ->
                                    val lbl = if (strings.isArabic) method.labelAr else method.labelEn
                                    FilterChip(
                                        selected = config.calculationMethod == method.key,
                                        onClick = { onSetCalcMethod(method.key) },
                                        label = { Text(lbl) },
                                        modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                    )
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("${strings.hijriOffset}: ${config.hijriOffsetDays}", style = MaterialTheme.typography.bodyLarge, color = Color.White)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    (-2..2).forEach { offset ->
                                        val lbl = if (offset > 0) "+$offset" else "$offset"
                                        FilterChip(
                                            selected = config.hijriOffsetDays == offset,
                                            onClick = { onSetHijriOffset(offset) },
                                            label = { Text(lbl) },
                                            modifier = Modifier.tvFocusFrame(label = lbl, shape = RoundedCornerShape(10.dp))
                                        )
                                    }
                                }
                            }

                            OutlinedButton(
                                onClick = { onOpenSystemSettings(Settings.ACTION_DATE_SETTINGS) },
                                modifier = Modifier.tvFocusFrame(label = strings.openAndroidDate, shape = RoundedCornerShape(24.dp))
                            ) {
                                Icon(OfoqIcons.Calendar, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.openAndroidDate)
                            }
                        }
                    }
                }
            }
        }

        // Set New Parental PIN Dialog
        if (showSetPinModal) {
            TvPinLockDialog(
                title = if (strings.isArabic) "تعيين رقم سري جديد" else "Set New 4-Digit PIN",
                subtitle = if (strings.isArabic) "أدخل 4 أرقام جديدة لحماية الإعدادات والتطبيقات" else "Enter 4 new digits to protect Settings & apps",
                expectedPin = null,
                onPinConfirmed = { newPin ->
                    onUpdateParentalPin(true, newPin, null, null)
                    showSetPinModal = false
                },
                onDismiss = { showSetPinModal = false }
            )
        }
    }

    // Reassuring Non-Destructive Default Launcher Guide Dialog
    if (showSafeDefaultsGuide) {
        AlertDialog(
            onDismissRequest = { showSafeDefaultsGuide = false },
            title = {
                Text(
                    if (strings.isArabic) "تثبيت أفق TV بدون حذف الواجهة القديمة"
                    else "Set Ofoq TV Default (100% Safe)"
                )
            },
            text = {
                Text(
                    text = if (strings.isArabic) {
                        "اطمئن تماماً: الواجهة الأصلية للتلفاز لن تُحذف ولن تُعطّل أبداً، وتبقى سليمة 100% للعودة إليها في أي وقت.\n\n" +
                            "لفتح نافذة اختيار الواجهة في الشاشات الصينية:\n" +
                            "1) اضغط (فتح صفحة الإعداد) بالأسفل.\n" +
                            "2) اختر فقط (الفتح افتراضياً / Open by default) ← (إلغاء الإعدادات الافتراضية / Clear defaults) — لا تضغط إلغاء تثبيت أو تعطيل.\n" +
                            "3) اضغط زر Home بالريموت واختر (أفق TV) ← (دائماً / Always)."
                    } else {
                        "100% Safe: Your original TV launcher is NEVER uninstalled or disabled and always remains available.\n\n" +
                            "1) Tap Open Page below.\n" +
                            "2) Tap ONLY Open by default -> Clear defaults (do NOT uninstall or disable).\n" +
                            "3) Press Home on your remote and choose Ofoq TV -> Always."
                    },
                    style = MaterialTheme.typography.bodyMedium
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSafeDefaultsGuide = false
                        onOpenFallbackDefaults()
                    },
                    modifier = Modifier.tvFocusFrame(
                        label = if (strings.isArabic) "فتح صفحة الإعداد" else "Open Page",
                        shape = RoundedCornerShape(24.dp)
                    )
                ) {
                    Text(if (strings.isArabic) "فتح صفحة الإعداد" else "Open Page")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showSafeDefaultsGuide = false },
                    modifier = Modifier.tvFocusFrame(
                        label = if (strings.isArabic) "إغلاق" else "Close",
                        shape = RoundedCornerShape(24.dp)
                    )
                ) {
                    Text(if (strings.isArabic) "إغلاق" else "Close")
                }
            }
        )
    }

    // Hardware Remote Button Capture Dialog
    if (captureTarget != null) {
        val focusRequester = remember { FocusRequester() }
        LaunchedEffect(captureTarget) {
            runCatching { focusRequester.requestFocus() }
        }
        AlertDialog(
            onDismissRequest = { captureTarget = null },
            title = {
                Text(
                    if (captureTarget == "MOUSE") {
                        if (strings.isArabic) "اضغط الزر المطلوب للماوس على الريموت" else "Press Remote Button for Mouse"
                    } else {
                        if (strings.isArabic) "اضغط الزر المطلوب لفتح الشبكة" else "Press Remote Button for Network"
                    }
                )
            },
            text = {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(focusRequester)
                        .focusable()
                        .onPreviewKeyEvent { keyEvent ->
                            if (keyEvent.type == KeyEventType.KeyDown) {
                                val code = keyEvent.nativeKeyEvent.keyCode
                                if (code != KeyEvent.KEYCODE_BACK && code != KeyEvent.KEYCODE_DPAD_CENTER && code != KeyEvent.KEYCODE_UNKNOWN) {
                                    if (captureTarget == "MOUSE") onSetMouseKeyCode(code) else onSetNetworkKeyCode(code)
                                    captureTarget = null
                                    true
                                } else false
                            } else false
                        }
                        .padding(vertical = 12.dp)
                ) {
                    Text(
                        text = if (strings.isArabic) {
                            "اكبس الآن أي زر على ريموت التلفاز (مثل Menu أو Info أو أحد الأزرار الملونة). سيتم تعيينه فوراً وحفظه لتشغيل الماوس في كل مكان."
                        } else {
                            "Press any hardware key on your TV remote now (e.g. Menu, Info, Color key). It will be saved immediately."
                        },
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    if (captureTarget == "NETWORK") onSetNetworkKeyCode(0)
                    captureTarget = null
                }) {
                    Text(if (strings.isArabic) "إلغاء / مسح" else "Cancel / Clear")
                }
            }
        )
    }
}

@Composable
private fun TvSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusFrame(
                label = label,
                shape = RoundedCornerShape(14.dp),
                onClick = { onCheckedChange(!checked) }
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White, modifier = Modifier.weight(1f))
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun TvSelectChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (selected) AccentAmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.08f)
            )
            .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) AccentAmber else Color.White.copy(alpha = 0.24f),
                shape = RoundedCornerShape(14.dp)
            )
            .tvFocusFrame(
                label = label,
                shape = RoundedCornerShape(14.dp),
                onClick = onClick
            )
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) AccentAmber else Color.White,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

fun widgetDisplayName(widgetId: String, strings: com.example.ui.i18n.AppStrings): String = when (widgetId) {
    WidgetIds.PRAYER -> strings.widgetPrayer
    WidgetIds.CLOCK_WEATHER -> strings.widgetClockWeather
    WidgetIds.APPS -> strings.widgetApps
    WidgetIds.DEVICE -> strings.widgetDevice
    WidgetIds.AZKAR_NOTES -> strings.widgetAzkarNotes
    WidgetIds.MEDIA -> strings.widgetMedia
    else -> widgetId
}
