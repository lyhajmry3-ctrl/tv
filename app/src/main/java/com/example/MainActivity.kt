package com.example

import android.app.Activity
import android.net.VpnService
import android.os.Bundle
import android.view.KeyEvent
import android.view.MotionEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.ui.phone.PhoneHubScreen
import com.example.ui.theme.OfoqTvTheme
import com.example.ui.tv.TvAppsScreen
import com.example.ui.tv.TvCinematicScreensaver
import com.example.ui.tv.TvHomeScreen
import com.example.ui.tv.TvMediaGalleryScreen
import com.example.ui.tv.TvSettingsScreen
import com.example.ui.tv.TvWebHubScreen
import com.example.ui.viewmodel.AppMode
import com.example.ui.viewmodel.OfoqViewModel
import com.example.ui.viewmodel.TvScreen

class MainActivity : ComponentActivity() {

    private lateinit var ofoqViewModel: OfoqViewModel

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        ofoqViewModel = ViewModelProvider(this)[OfoqViewModel::class.java]

        setContent {
            OfoqRootApp(viewModel = ofoqViewModel)
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::ofoqViewModel.isInitialized) {
            ofoqViewModel.registerUserInteraction()
        }
        return super.dispatchKeyEvent(event)
    }

    override fun dispatchTouchEvent(ev: MotionEvent): Boolean {
        if (::ofoqViewModel.isInitialized) {
            ofoqViewModel.registerUserInteraction()
        }
        return super.dispatchTouchEvent(ev)
    }
}

@Composable
private fun OfoqRootApp(viewModel: OfoqViewModel) {
    val context = LocalContext.current
    val config by viewModel.config.collectAsStateWithLifecycle()
    val widgets by viewModel.widgets.collectAsStateWithLifecycle()
    val notes by viewModel.notes.collectAsStateWithLifecycle()
    val appPrefs by viewModel.appPrefs.collectAsStateWithLifecycle()
    val schedules by viewModel.schedules.collectAsStateWithLifecycle()
    val pairedTvs by viewModel.pairedTvs.collectAsStateWithLifecycle()
    val sharedMedia by viewModel.sharedMedia.collectAsStateWithLifecycle()
    val installedApps by viewModel.installedApps.collectAsStateWithLifecycle()
    val telemetry by viewModel.telemetry.collectAsStateWithLifecycle()
    val prayerSchedule by viewModel.prayerSchedule.collectAsStateWithLifecycle()
    val nowMillis by viewModel.nowMillis.collectAsStateWithLifecycle()
    val appMode by viewModel.appMode.collectAsStateWithLifecycle()
    val tvScreen by viewModel.tvScreen.collectAsStateWithLifecycle()
    val phoneTab by viewModel.phoneTab.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.tvBannerMessage.collectAsStateWithLifecycle()
    val incomingPreview by viewModel.incomingMediaPreview.collectAsStateWithLifecycle()
    val focusedWidgetIndex by viewModel.remoteNavFocusIndex.collectAsStateWithLifecycle()
    val discoveredTvs by viewModel.discoveredTvs.collectAsStateWithLifecycle()
    val connectedTvIp by viewModel.connectedTvIp.collectAsStateWithLifecycle()
    val remoteSnapshot by viewModel.remoteSnapshot.collectAsStateWithLifecycle()
    val remoteStatusMessage by viewModel.remoteStatusMessage.collectAsStateWithLifecycle()
    val gpsSyncStatus by viewModel.gpsSyncStatus.collectAsStateWithLifecycle()
    val isUploadingFile by viewModel.isUploadingFile.collectAsStateWithLifecycle()
    val transferLogs by viewModel.transferLogs.collectAsStateWithLifecycle()
    val aiState by viewModel.aiState.collectAsStateWithLifecycle()
    val aiMessages by viewModel.aiMessages.collectAsStateWithLifecycle()
    val isMouseServiceRunning by viewModel.isMouseServiceRunning.collectAsStateWithLifecycle()
    val isMouseActive by viewModel.isMouseActive.collectAsStateWithLifecycle()
    val isVpnConnected by viewModel.isVpnConnected.collectAsStateWithLifecycle()
    val vpnActiveDns by viewModel.vpnActiveDns.collectAsStateWithLifecycle()
    val vpnQueriesProtected by viewModel.vpnQueriesProtected.collectAsStateWithLifecycle()

    // Android VPN user consent launcher
    val vpnPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            viewModel.startOfoqVpnService()
        }
    }

    val requestToggleVpn: () -> Unit = {
        if (isVpnConnected) {
            viewModel.stopOfoqVpnService()
        } else {
            val prepareIntent = VpnService.prepare(context)
            if (prepareIntent == null) {
                viewModel.startOfoqVpnService()
            } else {
                vpnPermissionLauncher.launch(prepareIntent)
            }
        }
    }

    OfoqTvTheme(
        languageCode = config.languageCode,
        accentKey = config.accentKey
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when (appMode) {
                AppMode.TV -> when (tvScreen) {
                    TvScreen.HOME -> TvHomeScreen(
                        config = config,
                        widgets = widgets,
                        notes = notes,
                        installedApps = installedApps,
                        appPrefs = appPrefs,
                        sharedMedia = sharedMedia,
                        telemetry = telemetry,
                        prayerSchedule = prayerSchedule,
                        nowMillis = nowMillis,
                        focusedWidgetIndex = focusedWidgetIndex,
                        bannerMessage = bannerMessage,
                        incomingMediaPreview = incomingPreview,
                        isMouseActive = isMouseActive,
                        isVpnConnected = isVpnConnected,
                        vpnActiveDns = vpnActiveDns,
                        onNavigateScreen = viewModel::setTvScreen,
                        onSwitchAppMode = viewModel::setAppMode,
                        onLaunchApp = viewModel::launchApp,
                        onSetVolume = viewModel::setVolumePercent,
                        onToggleMute = viewModel::toggleMute,
                        onToggleAmbient = viewModel::setAmbientMode,
                        onToggleMouse = viewModel::toggleVirtualMouse,
                        onToggleVpn = requestToggleVpn,
                        onDeleteNote = viewModel::deleteNote,
                        onOpenSystemSettings = { action -> viewModel.deviceBridge.openSystemSettings(action) },
                        onReturnOriginalOs = { viewModel.deviceBridge.switchToOriginalLauncher() },
                        onSetWallpaperFromMedia = viewModel::setSharedImageAsWallpaper,
                        onOpenSharedFile = { media -> viewModel.deviceBridge.openSharedFile(media.localPath, media.mimeType) },
                        onDismissIncomingPreview = viewModel::dismissIncomingMediaPreview
                    )

                    TvScreen.APPS -> TvAppsScreen(
                        config = config,
                        installedApps = installedApps,
                        appPrefs = appPrefs,
                        onBack = { viewModel.setTvScreen(TvScreen.HOME) },
                        onLaunchApp = viewModel::launchApp,
                        onToggleFavorite = viewModel::toggleFavoriteApp,
                        onOpenAppDetails = { pkg -> viewModel.deviceBridge.openAppDetails(pkg) }
                    )

                    TvScreen.MEDIA -> TvMediaGalleryScreen(
                        config = config,
                        mediaList = sharedMedia,
                        onBack = { viewModel.setTvScreen(TvScreen.HOME) },
                        onSetAsWallpaper = viewModel::setSharedImageAsWallpaper,
                        onOpenFile = { media -> viewModel.deviceBridge.openSharedFile(media.localPath, media.mimeType) },
                        onDeleteMedia = viewModel::deleteSharedMedia
                    )

                    TvScreen.WEB_HUB -> TvWebHubScreen(
                        config = config,
                        isMouseActive = isMouseActive,
                        onBack = { viewModel.setTvScreen(TvScreen.HOME) },
                        onToggleMouse = viewModel::toggleVirtualMouse,
                        onOpenExternalUrl = { url -> viewModel.deviceBridge.openUrlInBrowser(url) }
                    )

                    TvScreen.SETTINGS -> TvSettingsScreen(
                        config = config,
                        widgets = widgets,
                        telemetry = telemetry,
                        isMouseServiceRunning = isMouseServiceRunning,
                        isMouseActive = isMouseActive,
                        isVpnConnected = isVpnConnected,
                        vpnActiveDns = vpnActiveDns,
                        vpnQueriesProtected = vpnQueriesProtected,
                        onBack = { viewModel.setTvScreen(TvScreen.HOME) },
                        onSetLanguage = viewModel::setLanguage,
                        onSetWallpaper = viewModel::setWallpaper,
                        onSetAccent = viewModel::setAccent,
                        onSetCity = viewModel::setPrayerCity,
                        onSetCalcMethod = viewModel::setCalculationMethod,
                        onSetHijriOffset = viewModel::setHijriOffset,
                        onToggleWidget = viewModel::toggleWidget,
                        onSetVolume = viewModel::setVolumePercent,
                        onSetMouseKeyCode = viewModel::setMouseToggleKeyCode,
                        onSetNetworkKeyCode = viewModel::setNetworkShortcutKeyCode,
                        onSetMouseSpeed = viewModel::setMouseSpeed,
                        onToggleMouse = viewModel::toggleVirtualMouse,
                        onOpenAccessibilitySettings = { viewModel.deviceBridge.openAccessibilitySettings() },
                        onToggleVpn = requestToggleVpn,
                        onSetVpnProfile = viewModel::setVpnDnsProfile,
                        onOpenVpnSettings = { viewModel.deviceBridge.openVpnSettings() },
                        onUpdateScreensaver = { timeout, slideSec, src, kb, clk, prayer, azkar, burnIn ->
                            viewModel.updateScreensaverConfig(
                                timeoutMinutes = timeout,
                                slideSeconds = slideSec,
                                source = src,
                                kenBurns = kb,
                                showClockWeather = clk,
                                showPrayer = prayer,
                                showAzkarNotes = azkar,
                                burnInProtection = burnIn
                            )
                        },
                        onPreviewScreensaver = { viewModel.setAmbientMode(true) },
                        onOpenDreamSettings = { viewModel.deviceBridge.openDreamSettings() },
                        onOpenSystemSettings = { action -> viewModel.deviceBridge.openSystemSettings(action) },
                        onReturnOriginalOs = { viewModel.deviceBridge.switchToOriginalLauncher() },
                        onOpenHomeChooser = { viewModel.deviceBridge.openHomeLauncherChooser() }
                    )
                }

                AppMode.PHONE -> PhoneHubScreen(
                    config = config,
                    widgets = widgets,
                    schedules = schedules,
                    activeTab = phoneTab,
                    connectedIp = connectedTvIp,
                    remoteSnapshot = remoteSnapshot,
                    discoveredTvs = discoveredTvs,
                    pairedTvs = pairedTvs,
                    remoteStatusMessage = remoteStatusMessage,
                    gpsSyncStatus = gpsSyncStatus,
                    isMouseActive = isMouseActive,
                    isVpnConnected = isVpnConnected,
                    hasLocationPermission = viewModel.phoneLocationSync.hasLocationPermission(),
                    isUploadingFile = isUploadingFile,
                    transferLogs = transferLogs,
                    aiState = aiState,
                    aiMessages = aiMessages,
                    onSelectTab = viewModel::setPhoneTab,
                    onSwitchAppMode = viewModel::setAppMode,
                    onScanTvs = viewModel::rescanLocalTvs,
                    onConnectTv = viewModel::connectToTv,
                    onSendCommand = viewModel::sendRemoteCommand,
                    onSyncGpsTime = viewModel::syncPhoneGpsAndTimeToTv,
                    onToggleVpn = requestToggleVpn,
                    onApplySchedule = viewModel::applySchedulePreset,
                    onShareUri = viewModel::shareFileToTv,
                    onSendAiPrompt = viewModel::sendAiPrompt
                )
            }

            // Global Cinematic Screensaver Overlay across ALL TV screens (auto-idle & manual trigger)
            AnimatedVisibility(
                visible = appMode == AppMode.TV && config.isAmbientMode,
                enter = fadeIn(animationSpec = tween(750)),
                exit = fadeOut(animationSpec = tween(380))
            ) {
                TvCinematicScreensaver(
                    config = config,
                    prayerSchedule = prayerSchedule,
                    nowMillis = nowMillis,
                    notes = notes,
                    sharedMedia = sharedMedia,
                    onExit = {
                        viewModel.registerUserInteraction()
                        viewModel.setAmbientMode(false)
                    }
                )
            }
        }
    }
}
