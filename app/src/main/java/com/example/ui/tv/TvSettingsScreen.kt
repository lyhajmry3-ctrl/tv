package com.example.ui.tv

import android.provider.Settings
import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.example.data.local.TvDashboardConfig
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetIds
import com.example.domain.CalcMethod
import com.example.domain.DeviceTelemetry
import com.example.domain.PrayerTimeEngine
import com.example.network.OFOQ_LAN_PORT
import com.example.service.MouseControlBus
import com.example.service.VpnDnsProfile
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.components.PairingMatrixVisual
import com.example.ui.components.wallpaperDrawableForKey
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.OfoqAccent
import com.example.ui.theme.SpaceGroteskFontFamily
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
    onBack: () -> Unit,
    onSetLanguage: (String) -> Unit,
    onSetWallpaper: (String) -> Unit,
    onSetAccent: (String) -> Unit,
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
    onUpdateScreensaver: (timeoutMinutes: Int?, slideSeconds: Int?, source: String?, kenBurns: Boolean?, showClockWeather: Boolean?, showPrayer: Boolean?, showAzkarNotes: Boolean?, burnInProtection: Boolean?) -> Unit,
    onPreviewScreensaver: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    onReturnOriginalOs: () -> Unit,
    onOpenHomeChooser: () -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalAppStrings.current
    var captureTarget by remember { mutableStateOf<String?>(null) } // "MOUSE" or "NETWORK"
    var customDnsInput by remember(config.customDnsServer) { mutableStateOf(config.customDnsServer) }

    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(wallpaperKey = config.wallpaperKey, scrimAlpha = 0.78f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("tv_settings_back_button")) {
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
                contentPadding = PaddingValues(bottom = 28.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                // 1. Virtual Mouse & Custom Remote Button Remapping
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_mouse_card"), isHighlighted = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Icon(OfoqIcons.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = if (strings.isArabic) "الماوس الافتراضي وتخصيص أزرار الريموت" else "Virtual Mouse & Remote Key Remap",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                }
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "حدّد أي زر في الريموت لتشغيل الماوس الافتراضي (فيُلغي وظيفته الأصلية ويحكم التطبيقات التي لا تستجيب للريموت)، وزر اختصار اختياري لفتح الشبكة فوراً."
                                } else {
                                    "Bind any physical remote button to toggle the Virtual Mouse (blocking its default action and making touch-only apps controllable by D-Pad), plus an optional Network key."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = onOpenAccessibilitySettings,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isMouseServiceRunning) StatusOnline else AccentAmber,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier.weight(1f).testTag("enable_mouse_accessibility_btn")
                                ) {
                                    Text(
                                        text = if (isMouseServiceRunning) {
                                            if (strings.isArabic) "✓ خدمة الماوس مفعّلة" else "✓ Mouse Service ON"
                                        } else {
                                            if (strings.isArabic) "تفعيل خدمة الماوس" else "Enable Accessibility"
                                        },
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = onToggleMouse,
                                    modifier = Modifier.weight(1f).testTag("settings_toggle_mouse_btn")
                                ) {
                                    Text(
                                        text = if (isMouseActive) {
                                            if (strings.isArabic) "إخفاء الماوس" else "Hide Mouse"
                                        } else {
                                            if (strings.isArabic) "تجربة الماوس" else "Test Mouse"
                                        },
                                        maxLines = 1
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = { captureTarget = "MOUSE" },
                                    modifier = Modifier.weight(1f).testTag("capture_mouse_key_btn")
                                ) {
                                    Text(
                                        text = "${if (strings.isArabic) "زر الماوس:" else "Mouse Key:"} ${MouseControlBus.keyCodeDisplayName(config.mouseToggleKeyCode)}",
                                        maxLines = 1
                                    )
                                }
                                OutlinedButton(
                                    onClick = { captureTarget = "NETWORK" },
                                    modifier = Modifier.weight(1f).testTag("capture_network_key_btn")
                                ) {
                                    Text(
                                        text = "${if (strings.isArabic) "زر الشبكة:" else "Net Key:"} ${MouseControlBus.keyCodeDisplayName(config.networkShortcutKeyCode)}",
                                        maxLines = 1
                                    )
                                }
                            }

                            // Quick preset remote buttons (for touch users or standard Chinese TV remotes)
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
                                        label = { Text(label) }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = if (strings.isArabic) "سرعة المؤشر: ${config.mouseSpeed}" else "Cursor Speed: ${config.mouseSpeed}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Spacer(Modifier.width(10.dp))
                                Slider(
                                    value = config.mouseSpeed.toFloat(),
                                    onValueChange = { onSetMouseSpeed(it.toInt()) },
                                    valueRange = 1f..5f,
                                    steps = 3,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                // 2. One-Tap Built-In VPN DNS Shield
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_vpn_card"), isHighlighted = isVpnConnected) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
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
                                                if (strings.isArabic) "متصل عبر $vpnActiveDns • طلبات محمية: $vpnQueriesProtected"
                                                else "Active via $vpnActiveDns • Protected queries: $vpnQueriesProtected"
                                            } else {
                                                if (strings.isArabic) "حماية فورية وتجاوز حجب DNS وحجب الإعلانات بدون حساب"
                                                else "Instant privacy DNS & ad-block tunnel with zero account"
                                            },
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isVpnConnected) AccentEmerald else TextSecondary
                                        )
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(VpnDnsProfile.entries) { profile ->
                                    FilterChip(
                                        selected = config.vpnDnsProfile == profile.key,
                                        onClick = { onSetVpnProfile(profile.key, customDnsInput) },
                                        label = { Text(if (strings.isArabic) profile.labelAr else profile.labelEn) }
                                    )
                                }
                            }

                            if (config.vpnDnsProfile == VpnDnsProfile.CUSTOM.key) {
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    OutlinedTextField(
                                        value = customDnsInput,
                                        onValueChange = { customDnsInput = it },
                                        placeholder = { Text("1.1.1.1") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.weight(1f)
                                    )
                                    Button(onClick = { onSetVpnProfile(VpnDnsProfile.CUSTOM.key, customDnsInput) }) {
                                        Text(if (strings.isArabic) "حفظ" else "Save")
                                    }
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onToggleVpn,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isVpnConnected) AccentEmerald else MaterialTheme.colorScheme.primary,
                                        contentColor = ObsidianBg
                                    ),
                                    modifier = Modifier.weight(1f).testTag("settings_vpn_toggle_btn")
                                ) {
                                    Icon(OfoqIcons.VpnShield, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        if (isVpnConnected) (if (strings.isArabic) "إيقاف VPN" else "Disconnect VPN")
                                        else (if (strings.isArabic) "تشغيل VPN الآن" else "Connect VPN Now")
                                    )
                                }
                                OutlinedButton(onClick = onOpenVpnSettings, modifier = Modifier.weight(1f)) {
                                    Text(if (strings.isArabic) "إعدادات VPN بالنظام" else "System VPN")
                                }
                            }
                        }
                    }
                }

                // 3. Safe Original Factory OS Fallback
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_original_os_card")) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.Lock, contentDescription = null, tint = AccentAmber)
                                Text(text = strings.originalSystemTitle, style = MaterialTheme.typography.titleLarge, color = AccentAmber)
                            }
                            Text(text = strings.originalSystemSubtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                            if (telemetry.fallbackLauncherLabel != null) {
                                Text(
                                    text = "${if (strings.isArabic) "النظام الاحتياطي المكتشف:" else "Detected fallback launcher:"} ${telemetry.fallbackLauncherLabel}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = AccentEmerald
                                )
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onReturnOriginalOs,
                                    colors = ButtonDefaults.buttonColors(containerColor = AccentAmber, contentColor = ObsidianBg),
                                    modifier = Modifier.weight(1f).testTag("return_original_os_btn")
                                ) {
                                    Icon(OfoqIcons.Swap, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.switchToOriginalOs, maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenHomeChooser,
                                    modifier = Modifier.weight(1f).testTag("set_default_launcher_btn")
                                ) {
                                    Icon(OfoqIcons.Home, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.setAsDefaultLauncher, maxLines = 1)
                                }
                            }
                        }
                    }
                }

                // 4. Network & Offline Phone Pairing Card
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
                                    OutlinedButton(onClick = { onOpenSystemSettings(Settings.ACTION_WIFI_SETTINGS) }) {
                                        Text(strings.openAndroidWifi)
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = { onOpenSystemSettings(Settings.ACTION_BLUETOOTH_SETTINGS) }) {
                                        Text(strings.openAndroidBluetooth)
                                    }
                                }
                                item {
                                    OutlinedButton(onClick = { onOpenSystemSettings(Settings.ACTION_SETTINGS) }) {
                                        Text(strings.openAndroidSettings)
                                    }
                                }
                            }
                        }
                    }
                }

                // 4.5 Cinematic Screensaver & System DreamService Card
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth().testTag("settings_screensaver_card"), isHighlighted = true) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber)
                                Text(
                                    text = if (strings.isArabic) "شاشة التوقف السينمائية (Screensaver)" else "Cinematic Screensaver & Dream",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                            }
                            Text(
                                text = if (strings.isArabic) {
                                    "تعمل تلقائياً عند ترك التلفاز بخلفيات فنية وصورك من الهاتف مع حركة تقريب بطيئة مثل Apple TV وحماية من احتراق الشاشة."
                                } else {
                                    "Auto-launches when TV is idle with Apple TV-style Ken Burns motion, scenic backdrops + phone photos, and OLED burn-in shift."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )

                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = onPreviewScreensaver,
                                    modifier = Modifier.weight(1f).testTag("preview_screensaver_btn")
                                ) {
                                    Icon(OfoqIcons.Play, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (strings.isArabic) "معاينة الآن" else "Preview Now", maxLines = 1)
                                }
                                OutlinedButton(
                                    onClick = onOpenDreamSettings,
                                    modifier = Modifier.weight(1f).testTag("open_dream_settings_btn")
                                ) {
                                    Icon(OfoqIcons.Settings, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (strings.isArabic) "شاشة توقف النظام" else "System Dream", maxLines = 1)
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "بدء التشغيل التلقائي بعد خمول:" else "Auto-start after idle timeout:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            val timeouts = listOf(0, 1, 2, 3, 5, 10, 15)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(timeouts) { mins ->
                                    FilterChip(
                                        selected = config.screensaverTimeoutMinutes == mins,
                                        onClick = { onUpdateScreensaver(mins, null, null, null, null, null, null, null) },
                                        label = {
                                            Text(
                                                if (mins == 0) {
                                                    if (strings.isArabic) "إيقاف" else "Off"
                                                } else {
                                                    if (strings.isArabic) "$mins د" else "${mins}m"
                                                }
                                            )
                                        }
                                    )
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "مدة عرض كل خلفية:" else "Slide duration:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            val durations = listOf(10, 18, 30, 60)
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(durations) { sec ->
                                    FilterChip(
                                        selected = config.screensaverSlideSeconds == sec,
                                        onClick = { onUpdateScreensaver(null, sec, null, null, null, null, null, null) },
                                        label = { Text(if (strings.isArabic) "$sec ثانية" else "${sec}s") }
                                    )
                                }
                            }

                            Text(
                                text = if (strings.isArabic) "مصدر الخلفيات:" else "Backdrop source:",
                                style = MaterialTheme.typography.labelLarge,
                                color = TextSecondary
                            )
                            val sources = listOf(
                                Triple("MIXED", "الكل (خلفيات + صور الهاتف)", "Mixed (Art + Phone Photos)"),
                                Triple("SCENIC", "خلفيات أفق الفنية فقط", "Scenic Art Only"),
                                Triple("PHOTOS", "صور الهاتف فقط", "Phone Photos Only")
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(sources) { (key, ar, en) ->
                                    FilterChip(
                                        selected = config.screensaverSource == key,
                                        onClick = { onUpdateScreensaver(null, null, key, null, null, null, null, null) },
                                        label = { Text(if (strings.isArabic) ar else en) }
                                    )
                                }
                            }

                            // Feature overlay switches
                            val switches = listOf(
                                Triple(
                                    if (strings.isArabic) "تقريب سينمائي بطيء (Apple TV Ken Burns)" else "Slow Cinematic Motion (Ken Burns)",
                                    config.screensaverKenBurns
                                ) { v: Boolean -> onUpdateScreensaver(null, null, null, v, null, null, null, null) },
                                Triple(
                                    if (strings.isArabic) "الساعة العملاقة والتاريخ الهجري والطقس" else "Giant Clock, Hijri Date & Weather",
                                    config.screensaverShowClockWeather
                                ) { v: Boolean -> onUpdateScreensaver(null, null, null, null, v, null, null, null) },
                                Triple(
                                    if (strings.isArabic) "العد التنازلي للصلاة وتنبيه الأذان" else "Next Prayer Countdown & Adhan Alert",
                                    config.screensaverShowPrayer
                                ) { v: Boolean -> onUpdateScreensaver(null, null, null, null, null, v, null, null) },
                                Triple(
                                    if (strings.isArabic) "شريط الأذكار والملاحظات من الهاتف" else "Rotating Azkar & Phone Notes",
                                    config.screensaverShowAzkarNotes
                                ) { v: Boolean -> onUpdateScreensaver(null, null, null, null, null, null, v, null) },
                                Triple(
                                    if (strings.isArabic) "حماية الشاشة من الاحتراق (تحريك بطيء)" else "OLED Burn-In Protection Shift",
                                    config.screensaverBurnInProtection
                                ) { v: Boolean -> onUpdateScreensaver(null, null, null, null, null, null, null, v) }
                            )
                            switches.forEach { (label, checked, onChange) ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(label, style = MaterialTheme.typography.bodyLarge, color = Color.White, modifier = Modifier.weight(1f))
                                    Switch(checked = checked, onCheckedChange = onChange)
                                }
                            }
                        }
                    }
                }

                // 5. Display, Wallpapers, Accent & Sound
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
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        modifier = Modifier
                                            .width(126.dp)
                                            .clip(RoundedCornerShape(14.dp))
                                            .border(
                                                width = if (selected) 2.dp else 1.dp,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.15f),
                                                shape = RoundedCornerShape(14.dp)
                                            )
                                            .clickable { onSetWallpaper(key) }
                                            .padding(6.dp)
                                    ) {
                                        Image(
                                            painter = painterResource(id = wallpaperDrawableForKey(key)),
                                            contentDescription = if (strings.isArabic) ar else en,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxWidth().height(64.dp).clip(RoundedCornerShape(10.dp))
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(text = if (strings.isArabic) ar else en, style = MaterialTheme.typography.labelMedium, color = Color.White)
                                    }
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(OfoqAccent.entries) { accent ->
                                    FilterChip(
                                        selected = config.accentKey == accent.key,
                                        onClick = { onSetAccent(accent.key) },
                                        label = { Text(if (strings.isArabic) accent.labelAr else accent.labelEn) },
                                        leadingIcon = {
                                            Box(modifier = Modifier.size(14.dp).clip(CircleShape).background(accent.primary))
                                        }
                                    )
                                }
                            }

                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(OfoqIcons.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text(strings.volume, style = MaterialTheme.typography.labelLarge, color = Color.White)
                                Slider(
                                    value = telemetry.volumePercent.toFloat(),
                                    onValueChange = { onSetVolume(it.toInt()) },
                                    valueRange = 0f..100f,
                                    modifier = Modifier.weight(1f)
                                )
                                Text("${telemetry.volumePercent}%", fontFamily = SpaceGroteskFontFamily, color = Color.White)
                            }
                        }
                    }
                }

                // 6. Widgets Visibility Toggle
                item {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(strings.widgetsVisibility, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            widgets.sortedBy { it.sortOrder }.forEach { widget ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(text = widgetDisplayName(widget.widgetId, strings), style = MaterialTheme.typography.bodyLarge, color = Color.White)
                                    Switch(checked = widget.enabled, onCheckedChange = { onToggleWidget(widget.widgetId, it) })
                                }
                            }
                        }
                    }
                }

                // 7. Language, Prayer City, Method & Hijri Offset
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
                                    modifier = Modifier.testTag("lang_ar_chip")
                                )
                                FilterChip(
                                    selected = config.languageCode == "en",
                                    onClick = { onSetLanguage("en") },
                                    label = { Text("English (LTR)") },
                                    modifier = Modifier.testTag("lang_en_chip")
                                )
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(PrayerTimeEngine.cities) { city ->
                                    FilterChip(
                                        selected = !config.useCustomGpsLocation && config.cityKey == city.key,
                                        onClick = { onSetCity(city.key) },
                                        label = { Text(if (strings.isArabic) city.nameAr else city.nameEn) }
                                    )
                                }
                            }

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(CalcMethod.entries) { method ->
                                    FilterChip(
                                        selected = config.calculationMethod == method.key,
                                        onClick = { onSetCalcMethod(method.key) },
                                        label = { Text(if (strings.isArabic) method.labelAr else method.labelEn) }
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
                                        FilterChip(
                                            selected = config.hijriOffsetDays == offset,
                                            onClick = { onSetHijriOffset(offset) },
                                            label = { Text(if (offset > 0) "+$offset" else "$offset") }
                                        )
                                    }
                                }
                            }

                            OutlinedButton(onClick = { onOpenSystemSettings(Settings.ACTION_DATE_SETTINGS) }) {
                                Icon(OfoqIcons.Calendar, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text(strings.openAndroidDate)
                            }
                        }
                    }
                }
            }
        }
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
                            "اكبس الآن أي زر على ريموت التلفاز (مثل Menu أو Info أو أحد الأزرار الملونة). سيتم إلغاء وظيفته الأصلية وتعيينه فوراً."
                        } else {
                            "Press any hardware key on your TV remote now (e.g. Menu, Info, Color key). Its original action will be replaced."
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

fun widgetDisplayName(widgetId: String, strings: com.example.ui.i18n.AppStrings): String = when (widgetId) {
    WidgetIds.PRAYER -> strings.widgetPrayer
    WidgetIds.CLOCK_WEATHER -> strings.widgetClockWeather
    WidgetIds.APPS -> strings.widgetApps
    WidgetIds.DEVICE -> strings.widgetDevice
    WidgetIds.AZKAR_NOTES -> strings.widgetAzkarNotes
    WidgetIds.MEDIA -> strings.widgetMedia
    else -> widgetId
}
