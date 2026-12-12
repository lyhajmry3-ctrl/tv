package com.example.ui.tv

import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.local.AppPreferenceEntity
import com.example.data.local.CustomNoteEntity
import com.example.data.local.SharedMediaEntity
import com.example.data.local.TvDashboardConfig
import com.example.data.local.WidgetConfigEntity
import com.example.data.local.WidgetIds
import com.example.domain.AzkarPeriod
import com.example.domain.DeviceTelemetry
import com.example.domain.InstalledAppInfo
import com.example.domain.IslamicContentCatalog
import com.example.domain.PrayerSchedule
import com.example.domain.PrayerTimeEngine
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.components.tvFocusFrame
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AppMode
import com.example.ui.viewmodel.TvScreen
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun TvHomeScreen(
    config: TvDashboardConfig,
    widgets: List<WidgetConfigEntity>,
    notes: List<CustomNoteEntity>,
    installedApps: List<InstalledAppInfo>,
    appPrefs: List<AppPreferenceEntity>,
    sharedMedia: List<SharedMediaEntity>,
    telemetry: DeviceTelemetry,
    prayerSchedule: PrayerSchedule,
    nowMillis: Long,
    focusedWidgetIndex: Int,
    bannerMessage: String?,
    incomingMediaPreview: SharedMediaEntity?,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    vpnActiveDns: String,
    sleepTimerRemainingSec: Int,
    currentAzkarPeriod: AzkarPeriod,
    isSpiritualAudioPlaying: Boolean,
    onPlayAzkar: () -> Unit,
    onStopSpiritualAudio: () -> Unit,
    onNavigateScreen: (TvScreen) -> Unit,
    onSwitchAppMode: (AppMode) -> Unit,
    onLaunchApp: (String) -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleAmbient: (Boolean) -> Unit,
    onToggleMouse: () -> Unit,
    onToggleVpn: () -> Unit,
    onBoostRam: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onDeleteNote: (Long) -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    onReturnOriginalOs: () -> Unit,
    onSetWallpaperFromMedia: (SharedMediaEntity) -> Unit,
    onOpenSharedFile: (SharedMediaEntity) -> Unit,
    onDismissIncomingPreview: () -> Unit
) {
    val strings = LocalAppStrings.current
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { initialFocus.requestFocus() }
    }
    // Keep Ofoq TV Home active on Back press instead of dropping back to the old Chinese TV launcher
    BackHandler(enabled = incomingMediaPreview == null) {
        runCatching { initialFocus.requestFocus() }
    }
    val enabledWidgets = remember(widgets) {
        widgets.filter { it.enabled }.sortedBy { it.sortOrder }.map { it.widgetId }
    }
    val favoriteApps = remember(installedApps, appPrefs) {
        val favSet = appPrefs.filter { it.isFavorite }.map { it.packageName }.toSet()
        val favs = installedApps.filter { it.packageName in favSet }
        if (favs.isNotEmpty()) favs else installedApps.take(10)
    }

    val clockText = remember(nowMillis, config.use24HourClock) {
        val pattern = if (config.use24HourClock) "HH:mm" else "h:mm a"
        SimpleDateFormat(pattern, Locale.ENGLISH).format(Date(nowMillis))
    }

    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(
            wallpaperKey = config.wallpaperKey,
            scrimAlpha = if (config.isAmbientMode) 0.40f else 0.62f
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(horizontal = 16.dp, vertical = 12.dp)
        ) {
            TvTopNavigationBar(
                config = config,
                telemetry = telemetry,
                clockText = clockText,
                currentScreen = TvScreen.HOME,
                isMouseActive = isMouseActive,
                isVpnConnected = isVpnConnected,
                sleepTimerRemainingSec = sleepTimerRemainingSec,
                initialFocusRequester = initialFocus,
                onNavigateScreen = onNavigateScreen,
                onToggleAmbient = { onToggleAmbient(!config.isAmbientMode) },
                onToggleMouse = onToggleMouse,
                onToggleVpn = onToggleVpn,
                onBoostRam = onBoostRam,
                onCycleSleepTimer = onCycleSleepTimer,
                onSwitchToPhone = { onSwitchAppMode(AppMode.PHONE) }
            )

            AnimatedVisibility(visible = bannerMessage != null) {
                if (bannerMessage != null) {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f))
                    ) {
                        Text(
                            text = bannerMessage,
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
                val isWide = maxWidth >= 680.dp

                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 72.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (isWide) {
                        val rows = enabledWidgets.chunked(2)
                        items(rows.size) { rowIndex ->
                            val pair = rows[rowIndex]
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                pair.forEachIndexed { colIdx, widgetId ->
                                    val globalIdx = rowIndex * 2 + colIdx
                                    Box(modifier = Modifier.weight(1f)) {
                                        TvWidgetRenderer(
                                            widgetId = widgetId,
                                            isHighlighted = focusedWidgetIndex == globalIdx,
                                            config = config,
                                            clockText = clockText,
                                            prayerSchedule = prayerSchedule,
                                            favoriteApps = favoriteApps,
                                            notes = notes,
                                            sharedMedia = sharedMedia,
                                            telemetry = telemetry,
                                            isMouseActive = isMouseActive,
                                            isVpnConnected = isVpnConnected,
                                            vpnActiveDns = vpnActiveDns,
                                            sleepTimerRemainingSec = sleepTimerRemainingSec,
                                            currentAzkarPeriod = currentAzkarPeriod,
                                            isSpiritualAudioPlaying = isSpiritualAudioPlaying,
                                            onPlayAzkar = onPlayAzkar,
                                            onStopSpiritualAudio = onStopSpiritualAudio,
                                            onLaunchApp = onLaunchApp,
                                            onOpenAllApps = { onNavigateScreen(TvScreen.APPS) },
                                            onOpenWebHub = { onNavigateScreen(TvScreen.WEB_HUB) },
                                            onOpenMedia = { onNavigateScreen(TvScreen.MEDIA) },
                                            onOpenSettings = { onNavigateScreen(TvScreen.SETTINGS) },
                                            onSetVolume = onSetVolume,
                                            onToggleMute = onToggleMute,
                                            onToggleMouse = onToggleMouse,
                                            onToggleVpn = onToggleVpn,
                                            onBoostRam = onBoostRam,
                                            onCycleSleepTimer = onCycleSleepTimer,
                                            onDeleteNote = onDeleteNote,
                                            onOpenSystemSettings = onOpenSystemSettings,
                                            onReturnOriginalOs = onReturnOriginalOs
                                        )
                                    }
                                }
                                if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                            }
                        }
                    } else {
                        items(enabledWidgets.size) { idx ->
                            TvWidgetRenderer(
                                widgetId = enabledWidgets[idx],
                                isHighlighted = focusedWidgetIndex == idx,
                                config = config,
                                clockText = clockText,
                                prayerSchedule = prayerSchedule,
                                favoriteApps = favoriteApps,
                                notes = notes,
                                sharedMedia = sharedMedia,
                                telemetry = telemetry,
                                isMouseActive = isMouseActive,
                                isVpnConnected = isVpnConnected,
                                vpnActiveDns = vpnActiveDns,
                                sleepTimerRemainingSec = sleepTimerRemainingSec,
                                currentAzkarPeriod = currentAzkarPeriod,
                                isSpiritualAudioPlaying = isSpiritualAudioPlaying,
                                onPlayAzkar = onPlayAzkar,
                                onStopSpiritualAudio = onStopSpiritualAudio,
                                onLaunchApp = onLaunchApp,
                                onOpenAllApps = { onNavigateScreen(TvScreen.APPS) },
                                onOpenWebHub = { onNavigateScreen(TvScreen.WEB_HUB) },
                                onOpenMedia = { onNavigateScreen(TvScreen.MEDIA) },
                                onOpenSettings = { onNavigateScreen(TvScreen.SETTINGS) },
                                onSetVolume = onSetVolume,
                                onToggleMute = onToggleMute,
                                onToggleMouse = onToggleMouse,
                                onToggleVpn = onToggleVpn,
                                onBoostRam = onBoostRam,
                                onCycleSleepTimer = onCycleSleepTimer,
                                onDeleteNote = onDeleteNote,
                                onOpenSystemSettings = onOpenSystemSettings,
                                onReturnOriginalOs = onReturnOriginalOs
                            )
                        }
                    }
                }
            }
        }

        // Cinematic screensaver overlay is hosted globally in OfoqRootApp so auto-idle works on every TV screen.

        // Instant Incoming Photo/File Preview Overlay from Phone
        if (incomingMediaPreview != null) {
            BackHandler { onDismissIncomingPreview() }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.85f))
                    .windowInsetsPadding(WindowInsets.systemBars)
                    .padding(20.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth(), isHighlighted = true, contentPadding = 20.dp) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = incomingMediaPreview.fileName,
                                style = MaterialTheme.typography.titleLarge,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(onClick = onDismissIncomingPreview) {
                                Icon(OfoqIcons.Close, contentDescription = strings.close)
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (incomingMediaPreview.isImage) {
                            AsyncImage(
                                model = File(incomingMediaPreview.localPath),
                                contentDescription = incomingMediaPreview.fileName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(260.dp)
                                    .clip(RoundedCornerShape(16.dp))
                            )
                        } else {
                            Icon(
                                OfoqIcons.FileDoc,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(72.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            if (incomingMediaPreview.isImage) {
                                Button(onClick = {
                                    onSetWallpaperFromMedia(incomingMediaPreview)
                                    onDismissIncomingPreview()
                                }) {
                                    Icon(OfoqIcons.Photo, contentDescription = null)
                                    Spacer(Modifier.width(8.dp))
                                    Text(strings.setAsWallpaper)
                                }
                            } else {
                                Button(onClick = {
                                    onOpenSharedFile(incomingMediaPreview)
                                    onDismissIncomingPreview()
                                }) {
                                    Text(strings.openFile)
                                }
                            }
                            OutlinedButton(onClick = onDismissIncomingPreview) {
                                Text(strings.close)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TvTopNavigationBar(
    config: TvDashboardConfig,
    telemetry: DeviceTelemetry,
    clockText: String,
    currentScreen: TvScreen,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    sleepTimerRemainingSec: Int,
    initialFocusRequester: FocusRequester,
    onNavigateScreen: (TvScreen) -> Unit,
    onToggleAmbient: () -> Unit,
    onToggleMouse: () -> Unit,
    onToggleVpn: () -> Unit,
    onBoostRam: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onSwitchToPhone: () -> Unit
) {
    val strings = LocalAppStrings.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.2f))
                        .border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = OfoqIcons.Tv,
                        contentDescription = strings.appName,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column {
                    Text(text = strings.appName, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(
                        text = "${config.activeSceneName} • ${telemetry.localIp} • RAM ${telemetry.ramFreeMb} MB",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (sleepTimerRemainingSec > 0) {
                    val m = (sleepTimerRemainingSec + 59) / 60
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = AccentAmber.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.7f)),
                        modifier = Modifier.tvFocusFrame(
                            label = if (strings.isArabic) "مؤقت النوم ($m د)" else "Sleep (${m}m)",
                            shape = RoundedCornerShape(50),
                            onClick = onCycleSleepTimer
                        )
                    ) {
                        Text(
                            text = if (strings.isArabic) "🌙 $m د" else "🌙 ${m}m",
                            style = MaterialTheme.typography.labelLarge,
                            color = AccentAmber,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(50),
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .testTag("switch_to_phone_mode_button")
                        .tvFocusFrame(label = strings.phoneMode, shape = RoundedCornerShape(50), onClick = onSwitchToPhone)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(OfoqIcons.Smartphone, contentDescription = strings.phoneMode, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text(text = strings.phoneMode, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                }
            }
        }

        // Scrollable Cinema Navigation Pills with unmistakable 10-foot TV focus frames
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            item {
                TvNavPill(
                    label = strings.home,
                    icon = OfoqIcons.Home,
                    selected = currentScreen == TvScreen.HOME,
                    testTag = "tv_nav_home",
                    extraModifier = Modifier.focusRequester(initialFocusRequester),
                    onClick = { onNavigateScreen(TvScreen.HOME) }
                )
            }
            item {
                TvNavPill(
                    label = strings.apps,
                    icon = OfoqIcons.Apps,
                    selected = currentScreen == TvScreen.APPS,
                    testTag = "tv_nav_apps",
                    onClick = { onNavigateScreen(TvScreen.APPS) }
                )
            }
            item {
                TvNavPill(
                    label = if (strings.isArabic) "بديل جوجل ويب" else "Web Apps",
                    icon = OfoqIcons.Globe,
                    selected = currentScreen == TvScreen.WEB_HUB,
                    testTag = "tv_nav_web_hub",
                    onClick = { onNavigateScreen(TvScreen.WEB_HUB) }
                )
            }
            item {
                TvNavPill(
                    label = strings.media,
                    icon = OfoqIcons.Photo,
                    selected = currentScreen == TvScreen.MEDIA,
                    testTag = "tv_nav_media",
                    onClick = { onNavigateScreen(TvScreen.MEDIA) }
                )
            }
            item {
                TvNavPill(
                    label = if (isVpnConnected) "VPN ON" else "VPN",
                    icon = OfoqIcons.VpnShield,
                    selected = isVpnConnected,
                    accentOverride = if (isVpnConnected) AccentEmerald else null,
                    testTag = "tv_nav_vpn",
                    onClick = onToggleVpn
                )
            }
            item {
                TvNavPill(
                    label = if (strings.isArabic) "الماوس" else "Mouse",
                    icon = OfoqIcons.Mouse,
                    selected = isMouseActive,
                    testTag = "tv_nav_mouse",
                    onClick = onToggleMouse
                )
            }
            item {
                TvNavPill(
                    label = if (strings.isArabic) "تسريع الرام" else "Boost RAM",
                    icon = OfoqIcons.Sparkle,
                    selected = false,
                    testTag = "tv_nav_boost_ram",
                    onClick = onBoostRam
                )
            }
            item {
                TvNavPill(
                    label = strings.settings,
                    icon = OfoqIcons.Settings,
                    selected = currentScreen == TvScreen.SETTINGS,
                    testTag = "tv_nav_settings",
                    onClick = { onNavigateScreen(TvScreen.SETTINGS) }
                )
            }
            item {
                TvNavPill(
                    label = strings.ambientMode,
                    icon = OfoqIcons.Crescent,
                    selected = config.isAmbientMode,
                    testTag = "tv_nav_ambient",
                    onClick = onToggleAmbient
                )
            }
        }
    }
}

@Composable
private fun TvNavPill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    accentOverride: Color? = null,
    testTag: String,
    extraModifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val activeBg = accentOverride ?: MaterialTheme.colorScheme.primary
    Surface(
        modifier = extraModifier
            .testTag(testTag)
            .tvFocusFrame(label = label, shape = RoundedCornerShape(50), onClick = onClick),
        shape = RoundedCornerShape(50),
        color = if (selected) activeBg else Color.White.copy(alpha = 0.09f),
        border = BorderStroke(1.dp, if (selected) activeBg else Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (selected) ObsidianBg else Color.White,
                modifier = Modifier.size(18.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) ObsidianBg else Color.White
            )
        }
    }
}

@Composable
private fun TvWidgetRenderer(
    widgetId: String,
    isHighlighted: Boolean,
    config: TvDashboardConfig,
    clockText: String,
    prayerSchedule: PrayerSchedule,
    favoriteApps: List<InstalledAppInfo>,
    notes: List<CustomNoteEntity>,
    sharedMedia: List<SharedMediaEntity>,
    telemetry: DeviceTelemetry,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    vpnActiveDns: String,
    sleepTimerRemainingSec: Int,
    currentAzkarPeriod: AzkarPeriod,
    isSpiritualAudioPlaying: Boolean,
    onPlayAzkar: () -> Unit,
    onStopSpiritualAudio: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenWebHub: () -> Unit,
    onOpenMedia: () -> Unit,
    onOpenSettings: () -> Unit,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleMouse: () -> Unit,
    onToggleVpn: () -> Unit,
    onBoostRam: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onDeleteNote: (Long) -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    onReturnOriginalOs: () -> Unit
) {
    when (widgetId) {
        WidgetIds.CLOCK_WEATHER -> ClockWeatherWidgetCard(
            config = config,
            clockText = clockText,
            prayerSchedule = prayerSchedule,
            isHighlighted = isHighlighted,
            onClick = onOpenSettings
        )
        WidgetIds.PRAYER -> PrayerTimesWidgetCard(
            config = config,
            schedule = prayerSchedule,
            isHighlighted = isHighlighted,
            onClick = onOpenSettings
        )
        WidgetIds.APPS -> FavoriteAppsWidgetCard(
            apps = favoriteApps,
            isHighlighted = isHighlighted,
            onLaunchApp = onLaunchApp,
            onOpenAllApps = onOpenAllApps,
            onOpenWebHub = onOpenWebHub
        )
        WidgetIds.AZKAR_NOTES -> AzkarNotesWidgetCard(
            notes = notes,
            autoMorningEveningAzkar = config.autoMorningEveningAzkar,
            azkarPeriod = currentAzkarPeriod,
            isSpiritualAudioPlaying = isSpiritualAudioPlaying,
            isHighlighted = isHighlighted,
            onPlayAzkar = onPlayAzkar,
            onStopSpiritualAudio = onStopSpiritualAudio,
            onDeleteNote = onDeleteNote
        )
        WidgetIds.DEVICE -> DeviceStatusWidgetCard(
            telemetry = telemetry,
            isHighlighted = isHighlighted,
            isMouseActive = isMouseActive,
            isVpnConnected = isVpnConnected,
            vpnActiveDns = vpnActiveDns,
            sleepTimerRemainingSec = sleepTimerRemainingSec,
            onSetVolume = onSetVolume,
            onToggleMute = onToggleMute,
            onToggleMouse = onToggleMouse,
            onToggleVpn = onToggleVpn,
            onBoostRam = onBoostRam,
            onCycleSleepTimer = onCycleSleepTimer,
            onOpenSystemSettings = onOpenSystemSettings,
            onReturnOriginalOs = onReturnOriginalOs
        )
        WidgetIds.MEDIA -> SharedMediaWidgetCard(
            media = sharedMedia,
            isHighlighted = isHighlighted,
            onOpenMedia = onOpenMedia
        )
    }
}

@Composable
private fun ClockWeatherWidgetCard(
    config: TvDashboardConfig,
    clockText: String,
    prayerSchedule: PrayerSchedule,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val cityLabel = if (config.useCustomGpsLocation && config.customCityName.isNotBlank()) {
        "${config.customCityName} (GPS)"
    } else {
        val city = PrayerTimeEngine.cityByKey(config.cityKey)
        if (strings.isArabic) city.nameAr else city.nameEn
    }

    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("widget_clock_weather"),
        isHighlighted = isHighlighted,
        onClick = onClick
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = clockText,
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 40.sp,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = if (strings.isArabic) prayerSchedule.hijriDateAr else prayerSchedule.hijriDateEn,
                    style = MaterialTheme.typography.titleMedium,
                    color = AccentAmber
                )
                Text(
                    text = if (strings.isArabic) prayerSchedule.gregorianDateAr else prayerSchedule.gregorianDateEn,
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White.copy(alpha = 0.06f))
                    .padding(horizontal = 14.dp, vertical = 10.dp)
            ) {
                Icon(OfoqIcons.Sun, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(28.dp))
                Text(
                    text = "${config.cachedTempC}°",
                    fontFamily = SpaceGroteskFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 26.sp,
                    color = Color.White
                )
                Text(text = cityLabel, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                Text(
                    text = if (strings.isArabic) config.cachedWeatherAr else config.cachedWeatherEn,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary
                )
            }
        }
    }
}

@Composable
private fun PrayerTimesWidgetCard(
    config: TvDashboardConfig,
    schedule: PrayerSchedule,
    isHighlighted: Boolean,
    onClick: () -> Unit
) {
    val strings = LocalAppStrings.current
    val next = schedule.nextPrayer
    val hrs = schedule.remainingMinutes / 60
    val mins = schedule.remainingMinutes % 60
    val countdown = if (strings.isArabic) "${hrs} س ${mins} د" else "${hrs}h ${mins}m"

    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("widget_prayer"),
        isHighlighted = isHighlighted,
        onClick = onClick
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(OfoqIcons.Crescent, contentDescription = strings.prayerTimes, tint = AccentAmber, modifier = Modifier.size(24.dp))
                    Column {
                        Text(text = strings.prayerTimes, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "${strings.nextPrayer}: ${if (strings.isArabic) next.nameAr else next.nameEn}",
                            style = MaterialTheme.typography.labelMedium,
                            color = AccentAmber
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AccentAmber.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.6f))
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(text = strings.remaining, style = MaterialTheme.typography.labelSmall, color = AccentAmber)
                        Text(
                            text = countdown,
                            fontFamily = SpaceGroteskFontFamily,
                            fontWeight = FontWeight.Bold,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White
                        )
                    }
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(schedule.entries) { entry ->
                    val isNext = entry.id == next.id
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (isNext) AccentAmber.copy(alpha = 0.24f) else Color.White.copy(alpha = 0.06f),
                        border = BorderStroke(1.dp, if (isNext) AccentAmber else Color.White.copy(alpha = 0.1f))
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = if (strings.isArabic) entry.nameAr else entry.nameEn,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (isNext) AccentAmber else TextSecondary
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = entry.formattedTime(config.use24HourClock),
                                fontFamily = SpaceGroteskFontFamily,
                                fontWeight = FontWeight.SemiBold,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun FavoriteAppsWidgetCard(
    apps: List<InstalledAppInfo>,
    isHighlighted: Boolean,
    onLaunchApp: (String) -> Unit,
    onOpenAllApps: () -> Unit,
    onOpenWebHub: () -> Unit
) {
    val strings = LocalAppStrings.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("widget_apps"),
        isHighlighted = isHighlighted
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(OfoqIcons.Apps, contentDescription = strings.favoriteApps, tint = MaterialTheme.colorScheme.primary)
                    Text(text = strings.favoriteApps, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = onOpenWebHub,
                        modifier = Modifier.tvFocusFrame(label = if (strings.isArabic) "تطبيقات الويب" else "Web Apps", shape = RoundedCornerShape(24.dp))
                    ) {
                        Text(if (strings.isArabic) "ويب" else "Web")
                    }
                    OutlinedButton(
                        onClick = onOpenAllApps,
                        modifier = Modifier
                            .tvFocusFrame(label = strings.allApps, shape = RoundedCornerShape(24.dp))
                            .testTag("open_all_apps_btn")
                    ) {
                        Text(strings.allApps)
                    }
                }
            }

            if (apps.isEmpty()) {
                Text(text = strings.allApps, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .width(88.dp)
                                .tvFocusFrame(
                                    label = app.label,
                                    shape = RoundedCornerShape(16.dp),
                                    onClick = { onLaunchApp(app.packageName) }
                                )
                                .background(Color.White.copy(alpha = 0.06f), RoundedCornerShape(16.dp))
                                .padding(10.dp)
                        ) {
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap.asImageBitmap(),
                                    contentDescription = app.label,
                                    modifier = Modifier.size(46.dp).clip(RoundedCornerShape(12.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(OfoqIcons.Apps, contentDescription = app.label, tint = Color.White)
                                }
                            }
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = app.label,
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AzkarNotesWidgetCard(
    notes: List<CustomNoteEntity>,
    autoMorningEveningAzkar: Boolean,
    azkarPeriod: AzkarPeriod,
    isSpiritualAudioPlaying: Boolean,
    isHighlighted: Boolean,
    onPlayAzkar: () -> Unit,
    onStopSpiritualAudio: () -> Unit,
    onDeleteNote: (Long) -> Unit
) {
    val strings = LocalAppStrings.current
    val periodLabel = when (azkarPeriod) {
        AzkarPeriod.MORNING -> if (strings.isArabic) "☀️ أذكار الصباح الآن" else "☀️ Morning Azkar"
        AzkarPeriod.EVENING -> if (strings.isArabic) "🌇 أذكار المساء الآن" else "🌇 Evening Azkar"
        AzkarPeriod.GENERAL -> if (strings.isArabic) "📿 أذكار وطمأنينة" else "📿 Daily Azkar"
    }
    val featuredZikr = remember(azkarPeriod) {
        IslamicContentCatalog.azkarForPeriod(azkarPeriod).first()
    }

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("widget_azkar_notes"), isHighlighted = isHighlighted) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(OfoqIcons.Bell, contentDescription = strings.azkarAndNotes, tint = AccentEmerald)
                    Text(text = strings.azkarAndNotes, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                val audioLbl = if (isSpiritualAudioPlaying) {
                    if (strings.isArabic) "إيقاف الصوت" else "Stop"
                } else {
                    if (strings.isArabic) "استماع" else "Listen"
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isSpiritualAudioPlaying) AccentAmber.copy(alpha = 0.25f) else AccentEmerald.copy(alpha = 0.22f),
                    border = BorderStroke(1.dp, if (isSpiritualAudioPlaying) AccentAmber else AccentEmerald),
                    modifier = Modifier
                        .tvFocusFrame(
                            label = audioLbl,
                            shape = RoundedCornerShape(50),
                            onClick = if (isSpiritualAudioPlaying) onStopSpiritualAudio else onPlayAzkar
                        )
                        .testTag("home_azkar_audio_btn")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = if (isSpiritualAudioPlaying) OfoqIcons.VolumeOff else OfoqIcons.VolumeUp,
                            contentDescription = audioLbl,
                            tint = if (isSpiritualAudioPlaying) AccentAmber else AccentEmerald,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = audioLbl,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSpiritualAudioPlaying) AccentAmber else AccentEmerald
                        )
                    }
                }
            }

            if (autoMorningEveningAzkar) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = AccentAmber.copy(alpha = 0.11f),
                    border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f))
                ) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = periodLabel,
                                style = MaterialTheme.typography.labelLarge,
                                color = AccentAmber
                            )
                            Text(
                                text = featuredZikr.repeatHintAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary
                            )
                        }
                        Text(
                            text = if (strings.isArabic) featuredZikr.textAr else featuredZikr.textEn,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            notes.take(2).forEach { note ->
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = Color.White.copy(alpha = 0.06f),
                    border = BorderStroke(
                        1.dp,
                        if (note.isPhoneNote) AccentEmerald.copy(alpha = 0.4f) else AccentAmber.copy(alpha = 0.35f)
                    )
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (note.isPhoneNote) AccentEmerald.copy(alpha = 0.22f) else AccentAmber.copy(alpha = 0.22f)
                                ) {
                                    Text(
                                        text = if (note.isPhoneNote) strings.phoneNoteBadge else strings.dailyZikrBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (note.isPhoneNote) AccentEmerald else AccentAmber,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Text(
                                    text = note.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(text = note.body, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                        }
                        if (note.isPhoneNote) {
                            IconButton(onClick = { onDeleteNote(note.id) }) {
                                Icon(OfoqIcons.Delete, contentDescription = strings.delete, tint = TextSecondary, modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun DeviceStatusWidgetCard(
    telemetry: DeviceTelemetry,
    isHighlighted: Boolean,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    vpnActiveDns: String,
    sleepTimerRemainingSec: Int,
    onSetVolume: (Int) -> Unit,
    onToggleMute: () -> Unit,
    onToggleMouse: () -> Unit,
    onToggleVpn: () -> Unit,
    onBoostRam: () -> Unit,
    onCycleSleepTimer: () -> Unit,
    onOpenSystemSettings: (String) -> Unit,
    onReturnOriginalOs: () -> Unit
) {
    val strings = LocalAppStrings.current
    val usedFraction = ((telemetry.storageTotalGb - telemetry.storageFreeGb) / telemetry.storageTotalGb).coerceIn(0f, 1f)

    GlassCard(modifier = Modifier.fillMaxWidth().testTag("widget_device"), isHighlighted = isHighlighted) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(
                        imageVector = OfoqIcons.Wifi,
                        contentDescription = null,
                        tint = if (telemetry.isNetworkConnected) StatusOnline else AccentAmber
                    )
                    Column {
                        Text(text = strings.deviceStatus, style = MaterialTheme.typography.titleLarge, color = Color.White)
                        Text(
                            text = "${if (telemetry.isNetworkConnected) strings.wifiConnected else strings.wifiOffline} • ${telemetry.localIp}",
                            style = MaterialTheme.typography.labelMedium,
                            color = TextSecondary
                        )
                    }
                }
            }

            // Storage Progress
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(OfoqIcons.Storage, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                        Text(strings.storage, style = MaterialTheme.typography.labelLarge, color = Color.White)
                    }
                    Text(
                        text = "${"%.1f".format(telemetry.storageFreeGb)} GB ${strings.freeSpace} / ${"%.0f".format(telemetry.storageTotalGb)} GB",
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
                LinearProgressIndicator(
                    progress = { usedFraction },
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(50)),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = Color.White.copy(alpha = 0.12f)
                )
            }

            // Real Volume Slider + Mute
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                IconButton(onClick = onToggleMute) {
                    Icon(
                        imageVector = if (telemetry.isMuted) OfoqIcons.VolumeOff else OfoqIcons.VolumeUp,
                        contentDescription = strings.mute,
                        tint = if (telemetry.isMuted) AccentAmber else MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    value = telemetry.volumePercent.toFloat(),
                    onValueChange = { onSetVolume(it.toInt()) },
                    valueRange = 0f..100f,
                    modifier = Modifier.weight(1f),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary
                    )
                )
                Text(
                    text = "${telemetry.volumePercent}%",
                    fontFamily = SpaceGroteskFontFamily,
                    style = MaterialTheme.typography.labelLarge,
                    color = Color.White,
                    modifier = Modifier.width(42.dp)
                )
            }

            // Quick Action Tiles: RAM Boost, Sleep Timer, 1-Tap VPN, Virtual Mouse, Wi-Fi, Original OS
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                item {
                    QuickSettingChip(
                        label = if (strings.isArabic) "⚡ تسريع الرام (${telemetry.ramFreeMb} MB)" else "⚡ Boost RAM (${telemetry.ramFreeMb} MB)",
                        icon = OfoqIcons.Sparkle,
                        highlighted = true,
                        highlightColor = AccentEmerald,
                        onClick = onBoostRam
                    )
                }
                item {
                    val sleepLabel = if (sleepTimerRemainingSec > 0) {
                        val m = (sleepTimerRemainingSec + 59) / 60
                        if (strings.isArabic) "🌙 نوم ($m د)" else "🌙 Sleep (${m}m)"
                    } else {
                        if (strings.isArabic) "🌙 مؤقت النوم" else "🌙 Sleep Timer"
                    }
                    QuickSettingChip(
                        label = sleepLabel,
                        icon = OfoqIcons.Crescent,
                        highlighted = sleepTimerRemainingSec > 0,
                        highlightColor = AccentAmber,
                        onClick = onCycleSleepTimer
                    )
                }
                item {
                    QuickSettingChip(
                        label = if (isVpnConnected) "VPN ($vpnActiveDns)" else "VPN Shield",
                        icon = OfoqIcons.VpnShield,
                        highlighted = isVpnConnected,
                        highlightColor = AccentEmerald,
                        onClick = onToggleVpn
                    )
                }
                item {
                    QuickSettingChip(
                        label = if (strings.isArabic) "الماوس الافتراضي" else "Virtual Mouse",
                        icon = OfoqIcons.Mouse,
                        highlighted = isMouseActive,
                        highlightColor = MaterialTheme.colorScheme.primary,
                        onClick = onToggleMouse
                    )
                }
                item {
                    QuickSettingChip(
                        label = strings.openAndroidWifi,
                        icon = OfoqIcons.Wifi,
                        onClick = { onOpenSystemSettings(Settings.ACTION_WIFI_SETTINGS) }
                    )
                }
                item {
                    QuickSettingChip(
                        label = strings.switchToOriginalOs,
                        icon = OfoqIcons.Swap,
                        highlighted = true,
                        highlightColor = AccentAmber,
                        onClick = onReturnOriginalOs
                    )
                }
            }
        }
    }
}

@Composable
private fun QuickSettingChip(
    label: String,
    icon: ImageVector,
    highlighted: Boolean = false,
    highlightColor: Color = AccentAmber,
    onClick: () -> Unit
) {
    Surface(
        modifier = Modifier.tvFocusFrame(label = label, shape = RoundedCornerShape(14.dp), onClick = onClick),
        shape = RoundedCornerShape(14.dp),
        color = if (highlighted) highlightColor.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(1.dp, if (highlighted) highlightColor.copy(alpha = 0.7f) else Color.White.copy(alpha = 0.14f))
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) highlightColor else MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Text(text = label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        }
    }
}

@Composable
private fun SharedMediaWidgetCard(
    media: List<SharedMediaEntity>,
    isHighlighted: Boolean,
    onOpenMedia: () -> Unit
) {
    val strings = LocalAppStrings.current
    GlassCard(
        modifier = Modifier.fillMaxWidth().testTag("widget_media"),
        isHighlighted = isHighlighted,
        onClick = onOpenMedia
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(OfoqIcons.Photo, contentDescription = strings.sharedFromPhone, tint = MaterialTheme.colorScheme.primary)
                    Text(text = strings.sharedFromPhone, style = MaterialTheme.typography.titleLarge, color = Color.White)
                }
                Surface(shape = CircleShape, color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)) {
                    Text(
                        text = "${media.size}",
                        fontFamily = SpaceGroteskFontFamily,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (media.isEmpty()) {
                Text(text = strings.noSharedFiles, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
            } else {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(media.take(6), key = { it.id }) { item ->
                        Box(
                            modifier = Modifier
                                .size(86.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Color.White.copy(alpha = 0.08f))
                                .clickable(onClick = onOpenMedia),
                            contentAlignment = Alignment.Center
                        ) {
                            if (item.isImage) {
                                AsyncImage(
                                    model = File(item.localPath),
                                    contentDescription = item.fileName,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            } else {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    modifier = Modifier.padding(6.dp)
                                ) {
                                    Icon(OfoqIcons.FileDoc, contentDescription = item.fileName, tint = MaterialTheme.colorScheme.primary)
                                    Text(
                                        text = item.fileName,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
