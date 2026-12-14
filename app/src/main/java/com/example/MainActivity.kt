package com.example

import android.app.Activity
import android.net.VpnService
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.service.MouseActionEvent
import com.example.service.MouseControlBus
import com.example.domain.AppUpdateState
import com.example.ui.components.LocalTvFocusController
import com.example.ui.components.OfoqUpdatePromptDialog
import com.example.ui.components.TvFocusGuideBar
import com.example.ui.components.TvFocusStateController
import com.example.ui.components.TvFocusStyle
import com.example.ui.components.TvPinLockDialog
import com.example.ui.phone.PhoneHubScreen
import com.example.ui.theme.OfoqTvTheme
import com.example.ui.tv.TvAppsScreen
import com.example.ui.tv.TvCinematicScreensaver
import com.example.ui.tv.TvHomeScreen
import com.example.ui.tv.TvKhushuPrayerOverlay
import com.example.ui.tv.TvMediaGalleryScreen
import com.example.ui.tv.TvNightDimScrim
import com.example.ui.tv.TvSettingsScreen
import com.example.ui.tv.TvWebHubScreen
import com.example.ui.viewmodel.AppMode
import com.example.ui.viewmodel.OfoqViewModel
import com.example.ui.viewmodel.TvScreen
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

class MainActivity : ComponentActivity() {

    private lateinit var ofoqViewModel: OfoqViewModel
    private val mainHandler = Handler(Looper.getMainLooper())

    // Instant In-App Virtual Mouse state (works immediately without Android Accessibility Settings!)
    internal val inAppCursorX = mutableFloatStateOf(480f)
    internal val inAppCursorY = mutableFloatStateOf(270f)
    internal val inAppClickFlashMs = mutableLongStateOf(0L)
    private var cursorInitialized = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure Firebase App Check with launch intent before any UI or ViewModel creation.
        configureAppCheck(this, intent)

        // Ensure Android TV wakes cleanly directly into Ofoq TV without black/lock-screen stalls
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            setShowWhenLocked(true)
            setTurnScreenOn(true)
        }

        enableEdgeToEdge()

        ofoqViewModel = ViewModelProvider(this)[OfoqViewModel::class.java]

        setContent {
            OfoqRootApp(
                viewModel = ofoqViewModel,
                activity = this
            )
        }
    }

    override fun onResume() {
        super.onResume()
        MouseControlBus.markOriginalOsEscape(false)
        if (::ofoqViewModel.isInitialized) {
            ofoqViewModel.isActivityInForeground = true
            ofoqViewModel.registerUserInteraction()
            ofoqViewModel.refreshTelemetry()
            ofoqViewModel.refreshSmartTubeStatus()
        }
    }

    override fun onPause() {
        if (::ofoqViewModel.isInitialized) {
            ofoqViewModel.isActivityInForeground = false
        }
        super.onPause()
    }

    private fun ensureCursorCentered() {
        val w = window?.decorView?.width?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val h = window?.decorView?.height?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        if (!cursorInitialized) {
            inAppCursorX.floatValue = w / 2f
            inAppCursorY.floatValue = h / 2f
            cursorInitialized = true
        } else {
            inAppCursorX.floatValue = inAppCursorX.floatValue.coerceIn(8f, (w - 8).coerceAtLeast(8).toFloat())
            inAppCursorY.floatValue = inAppCursorY.floatValue.coerceIn(8f, (h - 8).coerceAtLeast(8).toFloat())
        }
    }

    internal fun moveInAppCursor(dx: Float, dy: Float) {
        ensureCursorCentered()
        val w = window?.decorView?.width?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val h = window?.decorView?.height?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        inAppCursorX.floatValue = (inAppCursorX.floatValue + dx).coerceIn(8f, (w - 8).coerceAtLeast(8).toFloat())
        inAppCursorY.floatValue = (inAppCursorY.floatValue + dy).coerceIn(8f, (h - 8).coerceAtLeast(8).toFloat())
    }

    internal fun injectInAppClick() {
        ensureCursorCentered()
        val x = inAppCursorX.floatValue
        val y = inAppCursorY.floatValue
        inAppClickFlashMs.longValue = System.currentTimeMillis()
        if (::ofoqViewModel.isInitialized) {
            ofoqViewModel.playFocusSound(isClick = true)
        }
        val downTime = SystemClock.uptimeMillis()
        val downEvent = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, y, 0)
        window.decorView.dispatchTouchEvent(downEvent)
        downEvent.recycle()

        mainHandler.postDelayed({
            val upTime = SystemClock.uptimeMillis()
            val upEvent = MotionEvent.obtain(downTime, upTime, MotionEvent.ACTION_UP, x, y, 0)
            window.decorView.dispatchTouchEvent(upEvent)
            upEvent.recycle()
        }, 35L)
    }

    internal fun injectInAppScroll(scrollDown: Boolean) {
        ensureCursorCentered()
        val w = window?.decorView?.width?.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        val h = window?.decorView?.height?.takeIf { it > 0 } ?: resources.displayMetrics.heightPixels
        val x = inAppCursorX.floatValue.coerceIn(w * 0.2f, w * 0.8f)
        val startY = if (scrollDown) h * 0.68f else h * 0.32f
        val endY = if (scrollDown) h * 0.32f else h * 0.68f
        val downTime = SystemClock.uptimeMillis()
        val down = MotionEvent.obtain(downTime, downTime, MotionEvent.ACTION_DOWN, x, startY, 0)
        window.decorView.dispatchTouchEvent(down)
        down.recycle()

        val steps = 6
        for (i in 1..steps) {
            val frac = i / steps.toFloat()
            val curY = startY + (endY - startY) * frac
            mainHandler.postDelayed({
                val move = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_MOVE, x, curY, 0)
                window.decorView.dispatchTouchEvent(move)
                move.recycle()
                if (i == steps) {
                    val up = MotionEvent.obtain(downTime, SystemClock.uptimeMillis(), MotionEvent.ACTION_UP, x, endY, 0)
                    window.decorView.dispatchTouchEvent(up)
                    up.recycle()
                }
            }, i * 24L)
        }
    }

    internal fun injectRemoteKeyPress(keyCode: Int) {
        mainHandler.post {
            val now = SystemClock.uptimeMillis()
            dispatchKeyEvent(KeyEvent(now, now, KeyEvent.ACTION_DOWN, keyCode, 0))
            dispatchKeyEvent(KeyEvent(now, now + 20L, KeyEvent.ACTION_UP, keyCode, 0))
        }
    }

    override fun dispatchKeyEvent(event: KeyEvent): Boolean {
        if (::ofoqViewModel.isInitialized) {
            ofoqViewModel.registerUserInteraction()

            // When recording a custom remote button in Settings, let the dialog capture it cleanly!
            val isCapturing = MouseControlBus.isCapturingKey.value
            val isGlobalServiceActive = MouseControlBus.isServiceRunning.value

            if (!isCapturing && !isGlobalServiceActive) {
                val cfg = ofoqViewModel.config.value
                val keyCode = event.keyCode
                val isDown = event.action == KeyEvent.ACTION_DOWN

                // 1. Custom Virtual Mouse Toggle Key (blocks original key action!)
                if (cfg.mouseToggleKeyCode > 0 && keyCode == cfg.mouseToggleKeyCode) {
                    if (isDown && event.repeatCount == 0) {
                        ensureCursorCentered()
                        ofoqViewModel.toggleVirtualMouse()
                    }
                    return true
                }

                // 2. Custom Network Shortcut Key (blocks original key action!)
                if (cfg.networkShortcutKeyCode > 0 && keyCode == cfg.networkShortcutKeyCode) {
                    if (isDown && event.repeatCount == 0) {
                        ofoqViewModel.deviceBridge.openSystemSettings(Settings.ACTION_WIFI_SETTINGS)
                    }
                    return true
                }

                // 3. Instant In-App Mouse D-Pad Movement & OK Touch Injection
                if (MouseControlBus.isInAppMouseActive.value) {
                    val step = 18f + cfg.mouseSpeed.coerceIn(1, 5) * 9f
                    when (keyCode) {
                        KeyEvent.KEYCODE_DPAD_UP -> {
                            if (isDown) moveInAppCursor(0f, -step)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_DOWN -> {
                            if (isDown) moveInAppCursor(0f, step)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            if (isDown) moveInAppCursor(-step, 0f)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            if (isDown) moveInAppCursor(step, 0f)
                            return true
                        }
                        KeyEvent.KEYCODE_DPAD_CENTER, KeyEvent.KEYCODE_ENTER -> {
                            if (isDown && event.repeatCount == 0) {
                                injectInAppClick()
                            }
                            return true
                        }
                        KeyEvent.KEYCODE_BACK -> {
                            if (isDown && event.repeatCount == 0) {
                                MouseControlBus.setInAppMouseActive(false)
                            }
                            return true
                        }
                    }
                }
            }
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

private data class PendingPinGate(
    val title: String,
    val subtitle: String,
    val onAuthorized: () -> Unit
)

@Composable
private fun OfoqRootApp(
    viewModel: OfoqViewModel,
    activity: MainActivity
) {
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
    val isScanningTvs by viewModel.isScanningTvs.collectAsStateWithLifecycle()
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
    val isInAppMouseActive by viewModel.isInAppMouseActive.collectAsStateWithLifecycle()
    val isVpnConnected by viewModel.isVpnConnected.collectAsStateWithLifecycle()
    val vpnActiveDns by viewModel.vpnActiveDns.collectAsStateWithLifecycle()
    val vpnQueriesProtected by viewModel.vpnQueriesProtected.collectAsStateWithLifecycle()
    val vpnAdsBlockedCount by viewModel.vpnAdsBlockedCount.collectAsStateWithLifecycle()
    val ytAdsSkippedCount by viewModel.ytAdsSkippedCount.collectAsStateWithLifecycle()
    val isSmartTubeInstalled by viewModel.isSmartTubeInstalled.collectAsStateWithLifecycle()
    val smartTubeState by viewModel.smartTubeState.collectAsStateWithLifecycle()
    val focusedElementLabel by viewModel.focusedElementLabel.collectAsStateWithLifecycle()
    val sleepTimerRemainingSec by viewModel.sleepTimerRemainingSec.collectAsStateWithLifecycle()
    val updateState by viewModel.updateState.collectAsStateWithLifecycle()
    val showUpdatePromptDialog by viewModel.showUpdatePromptDialog.collectAsStateWithLifecycle()
    val activePrayerAlert by viewModel.activePrayerAlert.collectAsStateWithLifecycle()
    val currentAzkarPeriod by viewModel.currentAzkarPeriod.collectAsStateWithLifecycle()
    val isSpiritualAudioPlaying by viewModel.isSpiritualAudioPlaying.collectAsStateWithLifecycle()
    val effectiveNightDimAlpha by viewModel.effectiveNightDimAlpha.collectAsStateWithLifecycle()

    var pendingPinGate by remember { mutableStateOf<PendingPinGate?>(null) }

    LaunchedEffect(pendingPinGate, activePrayerAlert, showUpdatePromptDialog) {
        viewModel.isModalOverlayOpen = pendingPinGate != null || activePrayerAlert != null || showUpdatePromptDialog
        if (pendingPinGate != null || activePrayerAlert != null || showUpdatePromptDialog) viewModel.registerUserInteraction()
    }

    // CRITICAL FIX: Prevent TV on-screen keyboard from resizing/shaking the Compose window on Android TV,
    // AND keep screen active in TV mode when Screensaver Guard is enabled so the old factory screensaver never interrupts Ofoq TV!
    LaunchedEffect(appMode, config.blockOldScreensaverAndGuardWake) {
        val softMode = if (appMode == AppMode.TV) {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_NOTHING
        } else {
            WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        }
        runCatching { activity.window.setSoftInputMode(softMode) }
        runCatching {
            if (appMode == AppMode.TV && config.blockOldScreensaverAndGuardWake) {
                activity.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            } else {
                activity.window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }
        }
    }

    // Bridge REAL Phone Remote D-Pad / OK / Back keys directly into MainActivity's key dispatcher!
    LaunchedEffect(Unit) {
        MouseControlBus.remoteKeyEvents.collect { keyCode ->
            activity.injectRemoteKeyPress(keyCode)
        }
    }

    // Bridge Phone Remote trackpad moves/clicks/scrolls into Instant In-App Mouse when Accessibility service isn't active
    LaunchedEffect(isMouseServiceRunning) {
        if (!isMouseServiceRunning) {
            MouseControlBus.actions.collect { action ->
                when (action) {
                    is MouseActionEvent.Move -> {
                        if (!MouseControlBus.isInAppMouseActive.value) {
                            MouseControlBus.setInAppMouseActive(true)
                        }
                        activity.moveInAppCursor(action.dx, action.dy)
                    }
                    is MouseActionEvent.Click -> {
                        if (MouseControlBus.isInAppMouseActive.value) {
                            activity.injectInAppClick()
                        }
                    }
                    is MouseActionEvent.Scroll -> {
                        activity.injectInAppScroll(action.scrollDown)
                    }
                    else -> Unit
                }
            }
        }
    }

    val isAr = config.languageCode == "ar"

    val guardedNavigateScreen: (TvScreen) -> Unit = { target ->
        if (target == TvScreen.SETTINGS && config.parentalPinEnabled && config.lockSettingsWithPin && tvScreen != TvScreen.SETTINGS) {
            pendingPinGate = PendingPinGate(
                title = if (isAr) "الإعدادات محمية برقم سري" else "Settings Protected",
                subtitle = if (isAr) "أدخل الرقم السري (4 أرقام) لفتح إعدادات أفق TV" else "Enter 4-digit PIN to open Settings",
                onAuthorized = { viewModel.setTvScreen(TvScreen.SETTINGS) }
            )
        } else {
            viewModel.setTvScreen(target)
        }
    }

    val guardedReturnOriginalOs: () -> Unit = {
        if (config.parentalPinEnabled && config.lockOriginalOsWithPin) {
            pendingPinGate = PendingPinGate(
                title = if (isAr) "النظام الأصلي محمي برقم سري" else "Original OS Locked",
                subtitle = if (isAr) "أدخل الرقم السري للتبديل إلى نظام التلفاز الأصلي" else "Enter PIN to switch to original TV OS",
                onAuthorized = { viewModel.returnToOriginalTvSystemSafely() }
            )
        } else {
            viewModel.returnToOriginalTvSystemSafely()
        }
    }

    val guardedLaunchApp: (String) -> Unit = { pkg ->
        val isLocked = appPrefs.any { it.packageName == pkg && it.isLocked }
        if (config.parentalPinEnabled && isLocked) {
            val appName = installedApps.firstOrNull { it.packageName == pkg }?.label ?: pkg
            pendingPinGate = PendingPinGate(
                title = if (isAr) "تطبيق مقفول: $appName" else "Locked App: $appName",
                subtitle = if (isAr) "أدخل الرقم السري لفتح التطبيق" else "Enter 4-digit PIN to launch",
                onAuthorized = { viewModel.launchApp(pkg) }
            )
        } else {
            viewModel.launchApp(pkg)
        }
    }

    // Android 10+ official Default Home Launcher Role request launcher (Stage 1)
    val homeRoleLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        viewModel.refreshTelemetry()
        if (result.resultCode != Activity.RESULT_OK && !viewModel.deviceBridge.isDefaultHomeLauncher()) {
            viewModel.handleDefaultHomeSetupFallback()
        }
    }

    val requestSetDefaultHome: () -> Unit = {
        viewModel.registerUserInteraction()
        val roleIntent = viewModel.deviceBridge.createRequestHomeRoleIntent()
        if (roleIntent != null) {
            runCatching {
                homeRoleLauncher.launch(roleIntent)
            }.onFailure {
                viewModel.handleDefaultHomeSetupFallback()
            }
        } else {
            viewModel.handleDefaultHomeSetupFallback()
        }
    }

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

    val tvFocusController = remember(config.focusStyle, config.remoteFocusSounds, config.showRemoteGuideBar) {
        TvFocusStateController(
            style = TvFocusStyle.fromKey(config.focusStyle),
            soundsEnabled = config.remoteFocusSounds,
            showGuideBar = config.showRemoteGuideBar,
            onFocusChangedLabel = viewModel::setFocusedElementLabel,
            onPlayFocusSound = viewModel::playFocusSound
        )
    }

    OfoqTvTheme(
        languageCode = config.languageCode,
        accentKey = config.accentKey,
        ambientGlowLevel = config.ambientGlowLevel,
        ambientGlowAnimated = config.ambientGlowAnimated
    ) {
        CompositionLocalProvider(LocalTvFocusController provides tvFocusController) {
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
                            sleepTimerRemainingSec = sleepTimerRemainingSec,
                            currentAzkarPeriod = currentAzkarPeriod,
                            isSpiritualAudioPlaying = isSpiritualAudioPlaying,
                            onPlayAzkar = { viewModel.playCurrentAzkar() },
                            onStopSpiritualAudio = viewModel::stopSpiritualAudio,
                            onNavigateScreen = guardedNavigateScreen,
                            onSwitchAppMode = viewModel::setAppMode,
                            onLaunchApp = guardedLaunchApp,
                            onSetVolume = viewModel::setVolumePercent,
                            onToggleMute = viewModel::toggleMute,
                            onToggleAmbient = viewModel::setAmbientMode,
                            onToggleMouse = viewModel::toggleVirtualMouse,
                            onToggleVpn = requestToggleVpn,
                            onBoostRam = viewModel::boostRamNow,
                            onCycleSleepTimer = {
                                val nextMin = when {
                                    sleepTimerRemainingSec <= 0 -> 30
                                    sleepTimerRemainingSec <= 30 * 60 -> 60
                                    else -> 0
                                }
                                viewModel.setSleepTimerMinutes(nextMin)
                            },
                            onDeleteNote = viewModel::deleteNote,
                            onOpenSystemSettings = { action -> viewModel.deviceBridge.openSystemSettings(action) },
                            onReturnOriginalOs = guardedReturnOriginalOs,
                            onSetWallpaperFromMedia = viewModel::setSharedImageAsWallpaper,
                            onOpenSharedFile = { media -> viewModel.deviceBridge.openSharedFile(media.localPath, media.mimeType) },
                            onDismissIncomingPreview = viewModel::dismissIncomingMediaPreview
                        )

                        TvScreen.APPS -> TvAppsScreen(
                            config = config,
                            installedApps = installedApps,
                            appPrefs = appPrefs,
                            onBack = { viewModel.setTvScreen(TvScreen.HOME) },
                            onLaunchApp = guardedLaunchApp,
                            onToggleFavorite = viewModel::toggleFavoriteApp,
                            onToggleLockApp = viewModel::toggleLockedApp,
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
                            vpnAdsBlockedCount = vpnAdsBlockedCount,
                            ytAdsSkippedCount = ytAdsSkippedCount,
                            isSmartTubeInstalled = isSmartTubeInstalled,
                            smartTubeState = smartTubeState,
                            sleepTimerRemainingSec = sleepTimerRemainingSec,
                            phonePhotoCount = sharedMedia.count { it.isImage },
                            updateState = updateState,
                            currentVersionName = viewModel.appUpdater.currentVersionName(),
                            currentBuildCode = viewModel.appUpdater.currentVersionCode(),
                            installedCertShort = remember { viewModel.appUpdater.installedSigningFingerprintShort() },
                            onBack = { viewModel.setTvScreen(TvScreen.HOME) },
                            onSetLanguage = viewModel::setLanguage,
                            onSetWallpaper = viewModel::setWallpaper,
                            onSetAccent = viewModel::setAccent,
                            onUpdateAmbientLighting = viewModel::updateAmbientLighting,
                            onUpdateAdGuardSettings = viewModel::updateAdGuardSettings,
                            onLaunchOrInstallSmartTube = viewModel::launchOrInstallSmartTube,
                            onActivateAdGuardDns = {
                                viewModel.setVpnDnsProfile(com.example.service.VpnDnsProfile.ADGUARD.key, null)
                                if (!isVpnConnected) {
                                    requestToggleVpn()
                                }
                            },
                            onSetFocusStyle = viewModel::setFocusStyle,
                            onSetRemoteFocusSounds = viewModel::setRemoteFocusSounds,
                            onSetShowRemoteGuideBar = viewModel::setShowRemoteGuideBar,
                            onBoostRam = viewModel::boostRamNow,
                            onSetSleepTimer = viewModel::setSleepTimerMinutes,
                            onUpdateParentalPin = viewModel::updateParentalPin,
                            onSetAutoLaunchOnBoot = viewModel::setAutoLaunchOnBoot,
                            onSaveGithubRepo = viewModel::setGithubUpdateRepo,
                            onSetAutoCheckUpdates = viewModel::setAutoCheckUpdates,
                            onCheckUpdatesNow = { typedRepo ->
                                viewModel.checkForAppUpdates(
                                    silentIfUpToDate = false,
                                    overrideRepoInput = typedRepo
                                )
                            },
                            onDownloadInstallUpdate = viewModel::downloadAndInstallUpdate,
                            onUninstallForMigration = viewModel::openSafeUninstallForMigration,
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
                            onUpdateScreensaver = { timeout, slideSec, src, catsCsv, inclPhone, kb, clk, prayer, azkar, burnIn ->
                                viewModel.updateScreensaverConfig(
                                    timeoutMinutes = timeout,
                                    slideSeconds = slideSec,
                                    source = src,
                                    categoriesCsv = catsCsv,
                                    includePhonePhotos = inclPhone,
                                    kenBurns = kb,
                                    showClockWeather = clk,
                                    showPrayer = prayer,
                                    showAzkarNotes = azkar,
                                    burnInProtection = burnIn
                                )
                            },
                            onPreviewScreensaver = { viewModel.setAmbientMode(true) },
                            onOpenDreamSettings = { viewModel.deviceBridge.openDreamSettings() },
                            isSpiritualAudioPlaying = isSpiritualAudioPlaying,
                            onUpdateSpiritualSettings = { guardWake, adhanOn, preMins, khushu, floatOverlay, autoDim, manualDim, dimStr, autoAzkar, azkarVoice ->
                                viewModel.updateSpiritualAndComfortSettings(
                                    blockOldScreensaverAndGuardWake = guardWake,
                                    adhanAlertEnabled = adhanOn,
                                    preAdhanReminderMinutes = preMins,
                                    khushuAutoDuckEnabled = khushu,
                                    floatingAdhanOverlayEnabled = floatOverlay,
                                    autoNightDimEnabled = autoDim,
                                    manualNightDimActive = manualDim,
                                    nightDimStrength = dimStr,
                                    autoMorningEveningAzkar = autoAzkar,
                                    azkarVoiceEnabled = azkarVoice
                                )
                            },
                            onTestPreAdhan = viewModel::triggerTestPreAdhan,
                            onTestAdhan = viewModel::triggerTestAdhan,
                            onPlayCurrentAzkar = { viewModel.playCurrentAzkar() },
                            onStopSpiritualAudio = viewModel::stopSpiritualAudio,
                            onOpenSystemSettings = { action -> viewModel.deviceBridge.openSystemSettings(action) },
                            onReturnOriginalOs = guardedReturnOriginalOs,
                            onOpenHomeChooser = requestSetDefaultHome,
                            onOpenFallbackDefaults = viewModel::openFallbackLauncherDefaultsSafe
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
                        isScanningTvs = isScanningTvs,
                        pairedTvs = pairedTvs,
                        remoteStatusMessage = remoteStatusMessage,
                        gpsSyncStatus = gpsSyncStatus,
                        isMouseActive = remoteSnapshot?.mouseActive ?: isMouseActive,
                        isVpnConnected = remoteSnapshot?.vpnConnected ?: isVpnConnected,
                        hasLocationPermission = viewModel.phoneLocationSync.hasLocationPermission(),
                        isUploadingFile = isUploadingFile,
                        transferLogs = transferLogs,
                        aiState = aiState,
                        aiMessages = aiMessages,
                        userGeminiApiKey = config.userGeminiApiKey,
                        isFirebaseAiAvailable = viewModel.isFirebaseAiAvailable(),
                        onSelectTab = viewModel::setPhoneTab,
                        onSwitchAppMode = viewModel::setAppMode,
                        onScanTvs = viewModel::rescanLocalTvs,
                        onConnectTv = viewModel::connectToTv,
                        onSendCommand = viewModel::sendRemoteCommand,
                        onSyncGpsTime = viewModel::syncPhoneGpsAndTimeToTv,
                        onToggleVpn = requestToggleVpn,
                        onApplySchedule = viewModel::applySchedulePreset,
                        onShareUri = viewModel::shareFileToTv,
                        onSendAiPrompt = viewModel::sendAiPrompt,
                        onSaveGeminiApiKey = viewModel::setUserGeminiApiKey
                    )
                }

                // Bottom Remote Focus Guide Bar (shows exact focused item & mouse key on TV screens)
                if (appMode == AppMode.TV && config.showRemoteGuideBar && !config.isAmbientMode && pendingPinGate == null) {
                    TvFocusGuideBar(
                        focusedLabel = focusedElementLabel,
                        mouseToggleKeyCode = config.mouseToggleKeyCode,
                        isMouseActive = isMouseActive,
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .navigationBarsPadding()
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

                // Parental PIN Gate Modal
                val gate = pendingPinGate
                if (gate != null) {
                    TvPinLockDialog(
                        title = gate.title,
                        subtitle = gate.subtitle,
                        expectedPin = config.parentalPinCode,
                        onPinConfirmed = {
                            pendingPinGate = null
                            gate.onAuthorized()
                        },
                        onDismiss = { pendingPinGate = null }
                    )
                }

                // Instant In-App Luminous Mouse Cursor Overlay (works immediately with zero Settings redirect!)
                if (isInAppMouseActive && !isMouseServiceRunning) {
                    InAppMouseCursorOverlay(
                        cursorX = activity.inAppCursorX.floatValue,
                        cursorY = activity.inAppCursorY.floatValue,
                        clickFlashMs = activity.inAppClickFlashMs.longValue
                    )
                }

                // Khushu Fullscreen Adhan Overlay & Floating Pre-Adhan / Azkar Banner
                if (appMode == AppMode.TV) {
                    TvKhushuPrayerOverlay(
                        alert = activePrayerAlert,
                        isAudioPlaying = isSpiritualAudioPlaying,
                        onDismiss = viewModel::dismissActivePrayerAlert
                    )
                }

                // In-App Room-Friendly Night Comfort Dimming (rendered locally when Accessibility global filter isn't active)
                if (appMode == AppMode.TV && !isMouseServiceRunning) {
                    TvNightDimScrim(alpha = effectiveNightDimAlpha)
                }

                // Instant Update Confirmation & Download Dialog ("New Update Available — Install Now?")
                val shouldShowUpdateModal = showUpdatePromptDialog && (
                    updateState is AppUpdateState.UpdateAvailable ||
                        updateState is AppUpdateState.Downloading ||
                        updateState is AppUpdateState.ReadyToInstall ||
                        updateState is AppUpdateState.Error
                    )
                if (shouldShowUpdateModal) {
                    OfoqUpdatePromptDialog(
                        updateState = updateState,
                        currentVersionName = viewModel.appUpdater.currentVersionName(),
                        currentBuildCode = viewModel.appUpdater.currentVersionCode(),
                        onInstallNow = viewModel::downloadAndInstallUpdate,
                        onRetryCheck = { viewModel.checkForAppUpdates(silentIfUpToDate = false) },
                        onUninstallForMigration = viewModel::openSafeUninstallForMigration,
                        onDismiss = viewModel::dismissUpdatePromptDialog
                    )
                }
            }
        }
    }
}

@Composable
private fun InAppMouseCursorOverlay(
    cursorX: Float,
    cursorY: Float,
    clickFlashMs: Long
) {
    var showRipple by remember { mutableStateOf(false) }
    LaunchedEffect(clickFlashMs) {
        if (clickFlashMs > 0L) {
            showRipple = true
            delay(220L)
            showRipple = false
        }
    }

    // CRITICAL: Use absoluteOffset (physical Left-to-Right pixels) instead of offset()
    // so Arabic RTL mode NEVER mirrors Left/Right cursor movement or click position!
    Box(modifier = Modifier.fillMaxSize()) {
        Canvas(
            modifier = Modifier
                .absoluteOffset { IntOffset(cursorX.roundToInt() - 10, cursorY.roundToInt() - 10) }
                .size(44.dp)
        ) {
            val tip = Offset(10f, 10f)

            if (showRipple) {
                drawCircle(
                    color = Color(0xFF38BDF8).copy(alpha = 0.55f),
                    radius = 28f,
                    center = tip,
                    style = Stroke(width = 4f)
                )
            }

            // Soft cyan halo behind cursor tip so it's unmistakable on dark TV backgrounds
            drawCircle(
                color = Color(0xFF38BDF8).copy(alpha = 0.30f),
                radius = 18f,
                center = tip
            )

            // Crisp pointer arrow path
            val arrow = Path().apply {
                moveTo(tip.x, tip.y)
                lineTo(tip.x, tip.y + 34f)
                lineTo(tip.x + 9f, tip.y + 25f)
                lineTo(tip.x + 17f, tip.y + 38f)
                lineTo(tip.x + 22f, tip.y + 35f)
                lineTo(tip.x + 14f, tip.y + 22f)
                lineTo(tip.x + 25f, tip.y + 22f)
                close()
            }
            drawPath(arrow, color = Color(0xFF0A1020), style = Stroke(width = 5f))
            drawPath(arrow, color = Color.White)
            drawCircle(color = Color(0xFF38BDF8), radius = 4f, center = tip)
        }
    }
}
