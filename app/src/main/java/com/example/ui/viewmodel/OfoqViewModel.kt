package com.example.ui.viewmodel

import android.accessibilityservice.AccessibilityService
import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
import android.view.KeyEvent
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.ai.AiTvDirective
import com.example.ai.GeminiTvDirector
import com.example.data.local.AppPreferenceEntity
import com.example.data.local.CustomNoteEntity
import com.example.data.local.DailyScheduleEntity
import com.example.data.local.OfoqDatabase
import com.example.data.local.OfoqRepository
import com.example.data.local.PairedTvEntity
import com.example.data.local.SharedMediaEntity
import com.example.data.local.TvDashboardConfig
import com.example.data.local.WidgetConfigEntity
import com.example.domain.ActivePrayerAlert
import com.example.domain.AdhanAudioPlayer
import com.example.domain.ApkInstallResult
import com.example.domain.AppUpdateState
import com.example.domain.AzkarPeriod
import com.example.domain.DeviceBridge
import com.example.domain.DeviceTelemetry
import com.example.domain.HomeSetupResult
import com.example.domain.InstalledAppInfo
import com.example.domain.IslamicContentCatalog
import com.example.domain.OfoqAppUpdater
import com.example.domain.SmartTubeManager
import com.example.domain.SmartTubeState
import com.example.domain.OfoqScreensaverImageLoader
import com.example.domain.PhoneLocationTimeSync
import com.example.domain.PrayerAlertKind
import com.example.domain.PrayerSchedule
import com.example.domain.PrayerTimeEngine
import com.example.domain.WeatherFetcher
import java.util.Calendar
import com.example.network.DiscoveredTv
import com.example.network.OFOQ_LAN_PORT
import com.example.network.PhoneLanClient
import com.example.network.ReceivedFilePayload
import com.example.network.RemoteTvSnapshot
import com.example.network.TvLanServer
import com.example.service.AppInstallEvent
import com.example.service.AppInstallEventBus
import com.example.service.MouseActionEvent
import com.example.service.MouseControlBus
import com.example.service.OfoqVpnService
import com.example.service.TvRemoteInputBus
import com.example.service.VpnControlBus
import com.example.service.VpnDnsProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

private const val TAG = "OfoqViewModel"

enum class AppMode { TV, PHONE }
enum class TvScreen { HOME, APPS, WEB_HUB, MEDIA, SETTINGS }
enum class PhoneTab { REMOTE, CUSTOMIZE, SHARE, AI }

data class AiChatMessage(
    val id: Long = System.currentTimeMillis(),
    val isUser: Boolean,
    val text: String,
    val appliedSummary: List<String> = emptyList(),
    val isError: Boolean = false
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Error(val message: String) : AiUiState
}

data class TransferLogItem(
    val fileName: String,
    val sizeBytes: Long,
    val success: Boolean,
    val message: String,
    val timestampMs: Long = System.currentTimeMillis()
)

class OfoqViewModel(application: Application) : AndroidViewModel(application) {

    private val db = OfoqDatabase.getInstance(application)
    private val repository = OfoqRepository(db.ofoqDao())
    val deviceBridge = DeviceBridge(application)
    val phoneLocationSync = PhoneLocationTimeSync(application)
    val appUpdater = OfoqAppUpdater(application)
    val smartTubeManager = SmartTubeManager(application)
    private val adhanAudioPlayer = AdhanAudioPlayer(application)
    private val weatherFetcher = WeatherFetcher()
    private val phoneLanClient = PhoneLanClient(application)
    private val geminiDirector = GeminiTvDirector(application)

    val config: StateFlow<TvDashboardConfig> = repository.configFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), TvDashboardConfig()
    )
    val widgets: StateFlow<List<WidgetConfigEntity>> = repository.widgetsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val notes: StateFlow<List<CustomNoteEntity>> = repository.notesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val appPrefs: StateFlow<List<AppPreferenceEntity>> = repository.appPrefsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val schedules: StateFlow<List<DailyScheduleEntity>> = repository.schedulesFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val pairedTvs: StateFlow<List<PairedTvEntity>> = repository.pairedTvsFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )
    val sharedMedia: StateFlow<List<SharedMediaEntity>> = repository.sharedMediaFlow.stateIn(
        viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList()
    )

    val discoveredTvs: StateFlow<List<DiscoveredTv>> = phoneLanClient.discoveredTvs
    val isScanningTvs: StateFlow<Boolean> = phoneLanClient.isScanning
    val isMouseServiceRunning: StateFlow<Boolean> = MouseControlBus.isServiceRunning
    val isMouseActive: StateFlow<Boolean> = MouseControlBus.isMouseActive
    val isInAppMouseActive: StateFlow<Boolean> = MouseControlBus.isInAppMouseActive
    val isVpnConnected: StateFlow<Boolean> = VpnControlBus.isConnected
    val vpnActiveDns: StateFlow<String> = VpnControlBus.activeDns
    val vpnQueriesProtected: StateFlow<Long> = VpnControlBus.queriesProtected
    val vpnAdsBlockedCount: StateFlow<Long> = VpnControlBus.adsBlockedCount
    val ytAdsSkippedCount: StateFlow<Long> = MouseControlBus.ytAdsSkippedCount

    private val _isSmartTubeInstalled = MutableStateFlow(smartTubeManager.findInstalledSmartTubePackage() != null)
    val isSmartTubeInstalled: StateFlow<Boolean> = _isSmartTubeInstalled.asStateFlow()

    private val _smartTubeState = MutableStateFlow<SmartTubeState>(SmartTubeState.Idle)
    val smartTubeState: StateFlow<SmartTubeState> = _smartTubeState.asStateFlow()

    private val _appMode = MutableStateFlow(determineInitialAppMode(application))
    val appMode: StateFlow<AppMode> = _appMode.asStateFlow()

    private val _tvScreen = MutableStateFlow(TvScreen.HOME)
    val tvScreen: StateFlow<TvScreen> = _tvScreen.asStateFlow()

    private val _phoneTab = MutableStateFlow(PhoneTab.REMOTE)
    val phoneTab: StateFlow<PhoneTab> = _phoneTab.asStateFlow()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps.asStateFlow()

    private val _telemetry = MutableStateFlow(deviceBridge.readTelemetry())
    val telemetry: StateFlow<DeviceTelemetry> = _telemetry.asStateFlow()

    private val _nowMillis = MutableStateFlow(System.currentTimeMillis())
    val nowMillis: StateFlow<Long> = _nowMillis.asStateFlow()

    private val _prayerSchedule = MutableStateFlow(
        PrayerTimeEngine.calculateToday("riyadh", "UMM_AL_QURA", 0)
    )
    val prayerSchedule: StateFlow<PrayerSchedule> = _prayerSchedule.asStateFlow()

    private val _activePrayerAlert = MutableStateFlow<ActivePrayerAlert?>(null)
    val activePrayerAlert: StateFlow<ActivePrayerAlert?> = _activePrayerAlert.asStateFlow()

    private val _currentAzkarPeriod = MutableStateFlow(AzkarPeriod.GENERAL)
    val currentAzkarPeriod: StateFlow<AzkarPeriod> = _currentAzkarPeriod.asStateFlow()

    val isSpiritualAudioPlaying: StateFlow<Boolean> = adhanAudioPlayer.isSpeaking

    private val _effectiveNightDimAlpha = MutableStateFlow(0f)
    val effectiveNightDimAlpha: StateFlow<Float> = _effectiveNightDimAlpha.asStateFlow()

    // Prevents firing the same pre-Adhan / Adhan / Azkar trigger twice on the same day
    private val firedDailyAlertKeys = mutableSetOf<String>()
    private var alertAutoDismissJob: Job? = null

    private val _tvBannerMessage = MutableStateFlow<String?>(null)
    val tvBannerMessage: StateFlow<String?> = _tvBannerMessage.asStateFlow()

    private val _incomingMediaPreview = MutableStateFlow<SharedMediaEntity?>(null)
    val incomingMediaPreview: StateFlow<SharedMediaEntity?> = _incomingMediaPreview.asStateFlow()

    private val _remoteNavFocusIndex = MutableStateFlow(0)
    val remoteNavFocusIndex: StateFlow<Int> = _remoteNavFocusIndex.asStateFlow()

    private val _connectedTvIp = MutableStateFlow("")
    val connectedTvIp: StateFlow<String> = _connectedTvIp.asStateFlow()

    private val _remoteSnapshot = MutableStateFlow<RemoteTvSnapshot?>(null)
    val remoteSnapshot: StateFlow<RemoteTvSnapshot?> = _remoteSnapshot.asStateFlow()

    private val _remoteStatusMessage = MutableStateFlow<String?>(null)
    val remoteStatusMessage: StateFlow<String?> = _remoteStatusMessage.asStateFlow()

    private val _gpsSyncStatus = MutableStateFlow<String?>(null)
    val gpsSyncStatus: StateFlow<String?> = _gpsSyncStatus.asStateFlow()

    private val _isUploadingFile = MutableStateFlow(false)
    val isUploadingFile: StateFlow<Boolean> = _isUploadingFile.asStateFlow()

    private val _transferLogs = MutableStateFlow<List<TransferLogItem>>(emptyList())
    val transferLogs: StateFlow<List<TransferLogItem>> = _transferLogs.asStateFlow()

    private val _aiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val aiState: StateFlow<AiUiState> = _aiState.asStateFlow()

    private val _aiMessages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val aiMessages: StateFlow<List<AiChatMessage>> = _aiMessages.asStateFlow()

    private val _focusedElementLabel = MutableStateFlow("")
    val focusedElementLabel: StateFlow<String> = _focusedElementLabel.asStateFlow()

    private val _sleepTimerRemainingSec = MutableStateFlow(0)
    val sleepTimerRemainingSec: StateFlow<Int> = _sleepTimerRemainingSec.asStateFlow()

    private val _updateState = MutableStateFlow<AppUpdateState>(AppUpdateState.Idle)
    val updateState: StateFlow<AppUpdateState> = _updateState.asStateFlow()

    private val _showUpdatePromptDialog = MutableStateFlow(false)
    val showUpdatePromptDialog: StateFlow<Boolean> = _showUpdatePromptDialog.asStateFlow()

    @Volatile
    var isActivityInForeground: Boolean = true

    @Volatile
    var isModalOverlayOpen: Boolean = false

    private var sleepTimerJob: Job? = null

    private val tvLanServer = TvLanServer(
        context = application,
        scope = viewModelScope,
        tvNameProvider = { config.value.tvName },
        statusProvider = { buildServerStatusJson() },
        commandHandler = { action, payload -> handleIncomingRemoteCommand(action, payload) },
        fileHandler = { received -> handleIncomingSharedFile(received) }
    )

    private fun determineInitialAppMode(app: Application): AppMode {
        val saved = MouseControlBus.loadLastAppMode(app)
        if (saved == AppMode.PHONE.name) return AppMode.PHONE
        if (saved == AppMode.TV.name) return AppMode.TV
        val dm = app.resources.displayMetrics
        val looksLikeTv = deviceBridge.isRunningOnTvHardware() || dm.widthPixels >= dm.heightPixels
        return if (looksLikeTv) AppMode.TV else AppMode.PHONE
    }

    init {
        MouseControlBus.notifyUserInteraction()

        viewModelScope.launch {
            repository.ensureSeeded()
            val cfg = repository.getConfig()
            MouseControlBus.updateSettings(
                mouseKey = cfg.mouseToggleKeyCode,
                networkKey = cfg.networkShortcutKeyCode,
                speed = cfg.mouseSpeed,
                context = getApplication()
            )
            MouseControlBus.saveAutoLaunchOnBoot(getApplication(), cfg.autoLaunchOnBoot)
            refreshInstalledApps()
            refreshTelemetry()
            tvLanServer.start("OfoqTV")
            refreshWeatherIfOnline()

            if (_appMode.value == AppMode.PHONE) {
                startPhoneDiscoveryAndAutoConnect()
            }

            // Optional silent auto-check for GitHub Releases updates on startup
            if (cfg.autoCheckUpdates && cfg.githubUpdateRepo.isNotBlank()) {
                delay(5_500L)
                checkForAppUpdates(silentIfUpToDate = true)
            }
        }

        // Auto-connect to the first discovered real LAN TV when in Phone mode and not yet connected
        viewModelScope.launch {
            phoneLanClient.discoveredTvs.collect { list ->
                if (_appMode.value == AppMode.PHONE && _remoteSnapshot.value == null && list.isNotEmpty()) {
                    val best = list.first()
                    connectToTv(best.hostIp, best.name)
                }
            }
        }

        // Sync saved mouse key mappings & boot flag into SharedPreferences whenever Room config changes
        viewModelScope.launch {
            repository.configFlow.collect { cfg ->
                MouseControlBus.updateSettings(
                    mouseKey = cfg.mouseToggleKeyCode,
                    networkKey = cfg.networkShortcutKeyCode,
                    speed = cfg.mouseSpeed,
                    context = getApplication()
                )
                MouseControlBus.saveAutoLaunchOnBoot(getApplication(), cfg.autoLaunchOnBoot)
                MouseControlBus.saveWakeAndScreensaverGuard(getApplication(), cfg.blockOldScreensaverAndGuardWake)
                MouseControlBus.updateYoutubeAdGuardSettings(
                    autoSkip = cfg.ytAdAutoSkipEnabled,
                    autoMute = cfg.ytAdAutoMuteEnabled,
                    context = getApplication()
                )
                VpnControlBus.setLocalAdBlockEnabled(cfg.dnsLocalAdBlockEnabled)
                recomputeNightDimming(cfg, System.currentTimeMillis() + cfg.clockOffsetMs)
            }
        }

        // Observe Android PackageInstaller.Session installation callbacks for TV & Phone updates
        viewModelScope.launch {
            AppInstallEventBus.events.collect { event ->
                val isAr = config.value.languageCode == "ar"
                when (event) {
                    AppInstallEvent.PendingUserConfirmation -> {
                        showBanner(
                            if (isAr) "✓ اختر (تحديث / تثبيت) من نافذة النظام لإكمال التحديث."
                            else "✓ Tap Update / Install in the system prompt to finish."
                        )
                    }
                    AppInstallEvent.Success -> {
                        showBanner(
                            if (isAr) "✓ تم تثبيت التحديث بنجاح!"
                            else "✓ Update installed successfully!"
                        )
                    }
                    is AppInstallEvent.SignatureConflict -> {
                        _updateState.value = AppUpdateState.Error(
                            if (isAr) {
                                "تعارض توقيع الحزمة (لمرة واحدة فقط): النسخة القديمة المثبتة موقّعة بمفتاح مختلف عن المفتاح الثابت الجديد. احذف النسخة القديمة مرة واحدة فقط ثم ثبّت الجديدة، وبعدها ستعمل التحديثات تلقائياً بدون حذف أبداً."
                            } else {
                                "One-time signature conflict: the old installed app used a different key. Uninstall it once, install this release, and all future updates will install in-place."
                            }
                        )
                    }
                    is AppInstallEvent.Failed -> {
                        if (!event.rawMessage.equals("USER_CANCELLED", ignoreCase = true)) {
                            _updateState.value = AppUpdateState.Error(
                                if (isAr) "تعذر إكمال التثبيت (${event.rawMessage.ifBlank { "رمز ${event.statusCode}" }})"
                                else "Install failed (${event.rawMessage.ifBlank { "code ${event.statusCode}" }})"
                            )
                        }
                    }
                }
            }
        }

        // Live clock + prayer countdown + Adhan/Pre-Adhan/Azkar/NightDim scheduler (incorporating phone-synced clock offset!)
        viewModelScope.launch {
            while (isActive) {
                val cfg = config.value
                val effectiveNow = System.currentTimeMillis() + cfg.clockOffsetMs
                val schedule = calculatePrayerForConfig(cfg, effectiveNow)
                _nowMillis.value = effectiveNow
                _prayerSchedule.value = schedule
                _currentAzkarPeriod.value = IslamicContentCatalog.resolveAzkarPeriod(schedule, effectiveNow)
                recomputeNightDimming(cfg, effectiveNow)
                evaluatePrayerAndAzkarAlerts(cfg, schedule, effectiveNow)
                delay(15_000L)
            }
        }

        viewModelScope.launch {
            while (isActive) {
                delay(10_000L)
                refreshTelemetry()
            }
        }

        // Auto-Idle Cinematic Screensaver Watchdog
        // Strictly pauses while in Settings, PIN/capture dialogs, active update downloads, or background!
        viewModelScope.launch {
            while (isActive) {
                delay(5_000L)
                val cfg = config.value
                val timeoutMin = cfg.screensaverTimeoutMinutes
                val canAutoStart = timeoutMin > 0 &&
                    isActivityInForeground &&
                    _appMode.value == AppMode.TV &&
                    !cfg.isAmbientMode &&
                    _tvScreen.value != TvScreen.SETTINGS &&
                    !MouseControlBus.isCapturingKey.value &&
                    !isModalOverlayOpen &&
                    _incomingMediaPreview.value == null &&
                    _updateState.value !is AppUpdateState.Downloading

                if (canAutoStart) {
                    val idleMs = System.currentTimeMillis() - MouseControlBus.lastInteractionMs
                    if (idleMs >= timeoutMin * 60_000L) {
                        setAmbientMode(true)
                    }
                }
            }
        }
    }

    fun registerUserInteraction() {
        MouseControlBus.notifyUserInteraction()
    }

    fun isFirebaseAiAvailable(): Boolean = geminiDirector.isFirebaseAvailable()

    // --- GitHub Releases In-App Auto-Updater ---
    fun setGithubUpdateRepo(rawRepo: String) {
        registerUserInteraction()
        val normalized = appUpdater.normalizeRepoSlug(rawRepo)
        val toSave = if (normalized.isNotBlank()) normalized else rawRepo.trim()
        viewModelScope.launch {
            repository.updateConfig { it.copy(githubUpdateRepo = toSave) }
            val isAr = config.value.languageCode == "ar"
            showBanner(
                if (isAr) "✓ تم حفظ مستودع التحديثات: $toSave"
                else "✓ Saved update repo: $toSave"
            )
        }
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(autoCheckUpdates = enabled) }
        }
    }

    fun setAutoLaunchOnBoot(enabled: Boolean) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(autoLaunchOnBoot = enabled) }
            MouseControlBus.saveAutoLaunchOnBoot(getApplication(), enabled)
        }
    }

    fun handleDefaultHomeSetupFallback() {
        registerUserInteraction()
        val isAr = config.value.languageCode == "ar"
        when (deviceBridge.openHomeLauncherChooser()) {
            HomeSetupResult.OPENED_HOME_SETTINGS -> {
                showBanner(
                    if (isAr) "اختر (أفق TV) من القائمة — الواجهة القديمة تبقى سليمة دائماً للرجوع إليها متى شئت."
                    else "Select Ofoq TV from the list — your original launcher stays completely safe."
                )
            }
            HomeSetupResult.OPENED_CHOOSER_DIALOG -> {
                showBanner(
                    if (isAr) "اختر (أفق TV) ثم (دائماً) — الواجهة القديمة لا تُحذف أبداً."
                    else "Choose Ofoq TV -> Always — your original launcher is never deleted."
                )
            }
            HomeSetupResult.OPENED_FALLBACK_DEFAULTS -> {
                showBanner(
                    if (isAr) "اضغط (الفتح افتراضياً ← إلغاء الافتراضي) فقط بدون حذف، ثم اضغط Home واختر أفق TV."
                    else "Tap Open by default -> Clear defaults only (never uninstall), then press Home and pick Ofoq TV."
                )
            }
            HomeSetupResult.NEEDS_MANUAL_STEP -> {
                showBanner(
                    if (isAr) "افتح إعدادات التلفاز ← التطبيقات ← التطبيقات الافتراضية ← تطبيق الشاشة الرئيسية ← أفق TV."
                    else "Open TV Settings -> Apps -> Default Apps -> Home App -> Ofoq TV."
                )
            }
        }
        refreshTelemetry()
    }

    fun openFallbackLauncherDefaultsSafe() {
        registerUserInteraction()
        val isAr = config.value.languageCode == "ar"
        val opened = deviceBridge.openFallbackLauncherAppDetails()
        showBanner(
            if (opened) {
                if (isAr) "ملاحظة آمنة: اضغط (الفتح افتراضياً ← إلغاء الإعدادات الافتراضية) فقط — لا تحذف الواجهة القديمة أبداً!"
                else "Safe tip: tap Open by default -> Clear defaults ONLY — never uninstall the original launcher!"
            } else {
                if (isAr) "افتح إعدادات النظام ← التطبيقات ← التطبيقات الافتراضية لاختيار أفق TV."
                else "Open System Settings -> Apps -> Default Apps to pick Ofoq TV."
            }
        )
    }

    fun setUserGeminiApiKey(apiKey: String) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(userGeminiApiKey = apiKey.trim()) }
        }
    }

    fun dismissUpdatePromptDialog() {
        registerUserInteraction()
        _showUpdatePromptDialog.value = false
    }

    fun openUpdatePromptDialog() {
        registerUserInteraction()
        _showUpdatePromptDialog.value = true
    }

    fun checkForAppUpdates(
        silentIfUpToDate: Boolean = false,
        overrideRepoInput: String? = null
    ) {
        registerUserInteraction()
        viewModelScope.launch {
            var cfg = repository.getConfig()
            val isAr = cfg.languageCode == "ar"

            // Always auto-save whatever repo URL/slug the user just typed before checking!
            val rawOverride = overrideRepoInput?.trim().orEmpty()
            if (rawOverride.isNotBlank()) {
                val normalized = appUpdater.normalizeRepoSlug(rawOverride)
                val toSave = normalized.ifBlank { rawOverride }
                if (toSave != cfg.githubUpdateRepo) {
                    repository.updateConfig { it.copy(githubUpdateRepo = toSave) }
                    cfg = repository.getConfig()
                }
            }

            if (!silentIfUpToDate) {
                _updateState.value = AppUpdateState.Checking
            }
            val result = appUpdater.checkLatestRelease(cfg.githubUpdateRepo, isArabic = isAr)
            when (result) {
                is AppUpdateState.UpdateAvailable -> {
                    _updateState.value = result
                    _showUpdatePromptDialog.value = true
                    showBanner(
                        if (isAr) "🚀 يوجد تحديث جديد (${result.latestTag}) — اختر تثبيت الآن!"
                        else "🚀 New update (${result.latestTag}) available — tap Install Now!"
                    )
                }
                is AppUpdateState.UpToDate -> {
                    if (!silentIfUpToDate) {
                        _updateState.value = result
                        showBanner(
                            if (isAr) "✓ أنت تستخدم أحدث إصدار بالفعل (${result.latestTag})"
                            else "✓ Already on the latest release (${result.latestTag})"
                        )
                    }
                }
                is AppUpdateState.Error -> {
                    if (!silentIfUpToDate) {
                        _updateState.value = result
                        showBanner(result.message)
                    }
                }
                else -> _updateState.value = result
            }
        }
    }

    fun downloadAndInstallUpdate() {
        registerUserInteraction()
        val current = _updateState.value
        if (current is AppUpdateState.ReadyToInstall) {
            installReadyUpdate()
            return
        }
        val available = current as? AppUpdateState.UpdateAvailable ?: return
        val isAr = config.value.languageCode == "ar"
        _showUpdatePromptDialog.value = true
        viewModelScope.launch {
            _updateState.value = AppUpdateState.Downloading(
                latestTag = available.latestTag,
                progressPercent = 0,
                downloadedMb = 0f,
                totalMb = available.apkSizeBytes / (1024f * 1024f)
            )
            val result = appUpdater.downloadApk(
                apkUrl = available.apkUrl,
                latestTag = available.latestTag,
                isArabic = isAr
            ) { progress ->
                registerUserInteraction()
                _updateState.value = progress
            }
            _updateState.value = result
            if (result is AppUpdateState.ReadyToInstall && !result.signatureMismatch) {
                installReadyUpdate()
            }
        }
    }

    fun installReadyUpdate() {
        registerUserInteraction()
        val ready = _updateState.value as? AppUpdateState.ReadyToInstall ?: return
        val isAr = config.value.languageCode == "ar"
        viewModelScope.launch {
            when (appUpdater.installDownloadedApk(ready.apkFilePath)) {
                ApkInstallResult.LAUNCHED_SESSION,
                ApkInstallResult.LAUNCHED_INTENT_FALLBACK -> {
                    showBanner(
                        if (isAr) "✓ جاري فتح مثبّت التحديث (${ready.latestTag})..."
                        else "✓ Launching update installer (${ready.latestTag})..."
                    )
                }
                ApkInstallResult.NEEDS_PERMISSION -> {
                    showBanner(
                        if (isAr) "فعّل خيار (السماح بتثبيت التطبيقات من هذا المصدر) ثم اضغط تثبيت مرة أخرى."
                        else "Allow installing unknown apps for Ofoq TV, then press Install again."
                    )
                }
                ApkInstallResult.FAILED -> {
                    _updateState.value = AppUpdateState.Error(
                        if (isAr) "تعذر فتح مثبّت التحديث." else "Could not open APK installer."
                    )
                }
            }
        }
    }

    fun openSafeUninstallForMigration() {
        registerUserInteraction()
        appUpdater.openSafeUninstallDialog()
    }

    fun updateScreensaverConfig(
        timeoutMinutes: Int? = null,
        slideSeconds: Int? = null,
        source: String? = null,
        categoriesCsv: String? = null,
        includePhonePhotos: Boolean? = null,
        kenBurns: Boolean? = null,
        showClockWeather: Boolean? = null,
        showPrayer: Boolean? = null,
        showAzkarNotes: Boolean? = null,
        burnInProtection: Boolean? = null
    ) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { cur ->
                cur.copy(
                    screensaverTimeoutMinutes = timeoutMinutes ?: cur.screensaverTimeoutMinutes,
                    screensaverSlideSeconds = slideSeconds ?: cur.screensaverSlideSeconds,
                    screensaverSource = source ?: cur.screensaverSource,
                    screensaverCategoriesCsv = categoriesCsv ?: cur.screensaverCategoriesCsv,
                    screensaverIncludePhonePhotos = includePhonePhotos ?: cur.screensaverIncludePhonePhotos,
                    screensaverKenBurns = kenBurns ?: cur.screensaverKenBurns,
                    screensaverShowClockWeather = showClockWeather ?: cur.screensaverShowClockWeather,
                    screensaverShowPrayer = showPrayer ?: cur.screensaverShowPrayer,
                    screensaverShowAzkarNotes = showAzkarNotes ?: cur.screensaverShowAzkarNotes,
                    screensaverBurnInProtection = burnInProtection ?: cur.screensaverBurnInProtection
                )
            }
        }
    }

    // --- TV Remote Focus, Sounds, RAM Boost, Sleep Timer & Parental PIN ---
    fun setFocusedElementLabel(label: String) {
        _focusedElementLabel.value = label
    }

    fun playFocusSound(isClick: Boolean) {
        if (config.value.remoteFocusSounds) {
            deviceBridge.playNavigationSound(isClick = isClick)
        }
    }

    fun setFocusStyle(styleKey: String) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(focusStyle = styleKey) }
        }
    }

    fun setRemoteFocusSounds(enabled: Boolean) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(remoteFocusSounds = enabled) }
        }
    }

    fun setShowRemoteGuideBar(enabled: Boolean) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(showRemoteGuideBar = enabled) }
        }
    }

    fun boostRamNow() {
        registerUserInteraction()
        viewModelScope.launch(Dispatchers.IO) {
            OfoqScreensaverImageLoader.clearMemoryCache()
            val pkgs = _installedApps.value.map { it.packageName }
            val (freedMb, availMb) = deviceBridge.boostMemoryRam(pkgs)
            _telemetry.value = deviceBridge.readTelemetry()
            val isAr = config.value.languageCode == "ar"
            showBanner(
                if (isAr) {
                    if (freedMb > 0L) "⚡ تم تسريع التلفاز! تحرير $freedMb MB • الرام المتاح الآن: $availMb MB"
                    else "⚡ تم تنظيف الذاكرة المؤقتة • الرام المتاح الآن: $availMb MB"
                } else {
                    if (freedMb > 0L) "⚡ RAM Boosted! Freed $freedMb MB • Free RAM: $availMb MB"
                    else "⚡ Cache cleared • Free RAM: $availMb MB"
                }
            )
        }
    }

    fun setSleepTimerMinutes(minutes: Int) {
        registerUserInteraction()
        sleepTimerJob?.cancel()
        val isAr = config.value.languageCode == "ar"
        if (minutes <= 0) {
            _sleepTimerRemainingSec.value = 0
            showBanner(if (isAr) "تم إلغاء مؤقت النوم" else "Sleep timer cancelled")
            return
        }
        val totalSec = minutes * 60
        _sleepTimerRemainingSec.value = totalSec
        showBanner(
            if (isAr) "🌙 مؤقت النوم: سيتم كتم الصوت وتشغيل الشاشة الداكنة بعد $minutes دقيقة"
            else "🌙 Sleep timer set for $minutes min"
        )
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalSec
            while (remaining > 0 && isActive) {
                delay(1_000L)
                remaining -= 1
                _sleepTimerRemainingSec.value = remaining
            }
            if (isActive && remaining <= 0) {
                deviceBridge.muteAudio()
                refreshTelemetry()
                setAmbientMode(true)
                showBanner(
                    if (config.value.languageCode == "ar") "🌙 انتهى مؤقت النوم — تم كتم الصوت"
                    else "🌙 Sleep timer finished — Audio muted"
                )
            }
        }
    }

    fun updateParentalPin(
        enabled: Boolean? = null,
        pinCode: String? = null,
        lockSettings: Boolean? = null,
        lockOriginalOs: Boolean? = null
    ) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { cur ->
                cur.copy(
                    parentalPinEnabled = enabled ?: cur.parentalPinEnabled,
                    parentalPinCode = pinCode ?: cur.parentalPinCode,
                    lockSettingsWithPin = lockSettings ?: cur.lockSettingsWithPin,
                    lockOriginalOsWithPin = lockOriginalOs ?: cur.lockOriginalOsWithPin
                )
            }
        }
    }

    fun updateSpiritualAndComfortSettings(
        blockOldScreensaverAndGuardWake: Boolean? = null,
        adhanAlertEnabled: Boolean? = null,
        preAdhanReminderMinutes: Int? = null,
        khushuAutoDuckEnabled: Boolean? = null,
        floatingAdhanOverlayEnabled: Boolean? = null,
        autoNightDimEnabled: Boolean? = null,
        manualNightDimActive: Boolean? = null,
        nightDimStartHour: Int? = null,
        nightDimEndHour: Int? = null,
        nightDimStrength: Int? = null,
        autoMorningEveningAzkar: Boolean? = null,
        azkarVoiceEnabled: Boolean? = null
    ) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { cur ->
                cur.copy(
                    blockOldScreensaverAndGuardWake = blockOldScreensaverAndGuardWake ?: cur.blockOldScreensaverAndGuardWake,
                    adhanAlertEnabled = adhanAlertEnabled ?: cur.adhanAlertEnabled,
                    preAdhanReminderMinutes = (preAdhanReminderMinutes ?: cur.preAdhanReminderMinutes).coerceIn(0, 30),
                    khushuAutoDuckEnabled = khushuAutoDuckEnabled ?: cur.khushuAutoDuckEnabled,
                    floatingAdhanOverlayEnabled = floatingAdhanOverlayEnabled ?: cur.floatingAdhanOverlayEnabled,
                    autoNightDimEnabled = autoNightDimEnabled ?: cur.autoNightDimEnabled,
                    manualNightDimActive = manualNightDimActive ?: cur.manualNightDimActive,
                    nightDimStartHour = (nightDimStartHour ?: cur.nightDimStartHour).coerceIn(0, 23),
                    nightDimEndHour = (nightDimEndHour ?: cur.nightDimEndHour).coerceIn(0, 23),
                    nightDimStrength = (nightDimStrength ?: cur.nightDimStrength).coerceIn(1, 3),
                    autoMorningEveningAzkar = autoMorningEveningAzkar ?: cur.autoMorningEveningAzkar,
                    azkarVoiceEnabled = azkarVoiceEnabled ?: cur.azkarVoiceEnabled
                )
            }
            val updated = repository.getConfig()
            MouseControlBus.saveWakeAndScreensaverGuard(getApplication(), updated.blockOldScreensaverAndGuardWake)
            recomputeNightDimming(updated, System.currentTimeMillis() + updated.clockOffsetMs)
        }
    }

    fun toggleManualNightDim() {
        val cur = config.value.manualNightDimActive
        updateSpiritualAndComfortSettings(manualNightDimActive = !cur)
        val isAr = config.value.languageCode == "ar"
        showBanner(
            if (!cur) {
                if (isAr) "🌙 تم تفعيل التعتيم الليلي المريح للعين" else "🌙 Eye-comfort night dimming enabled"
            } else {
                if (isAr) "☀️ تم إيقاف التعتيم الليلي" else "☀️ Night dimming turned off"
            }
        )
    }

    fun triggerTestPreAdhan() {
        registerUserInteraction()
        val cfg = config.value
        val next = _prayerSchedule.value.nextPrayer
        val mins = cfg.preAdhanReminderMinutes.takeIf { it > 0 } ?: 10
        firePreAdhanAlert(
            prayerId = next.id,
            prayerNameAr = next.nameAr,
            prayerNameEn = next.nameEn,
            minutesBefore = mins,
            cfg = cfg
        )
    }

    fun triggerTestAdhan() {
        registerUserInteraction()
        val cfg = config.value
        val next = _prayerSchedule.value.nextPrayer
        fireFullAdhanAlert(
            prayerId = next.id,
            prayerNameAr = next.nameAr,
            prayerNameEn = next.nameEn,
            cfg = cfg
        )
    }

    fun playCurrentAzkar(forcedPeriod: AzkarPeriod? = null) {
        registerUserInteraction()
        val cfg = config.value
        val period = forcedPeriod ?: _currentAzkarPeriod.value
        val titleAr = when (period) {
            AzkarPeriod.MORNING -> "أذكار الصباح"
            AzkarPeriod.EVENING -> "أذكار المساء"
            AzkarPeriod.GENERAL -> "أذكار وطمأنينة"
        }
        val titleEn = when (period) {
            AzkarPeriod.MORNING -> "Morning Azkar"
            AzkarPeriod.EVENING -> "Evening Azkar"
            AzkarPeriod.GENERAL -> "Daily Remembrance"
        }
        val firstZikr = IslamicContentCatalog.azkarForPeriod(period).first()
        adhanAudioPlayer.playAzkarRecitation(
            period = period,
            duckMediaAudio = cfg.khushuAutoDuckEnabled
        )
        showAlertOverlay(
            alert = ActivePrayerAlert(
                kind = PrayerAlertKind.AZKAR,
                prayerId = period.name.lowercase(),
                titleAr = "📿 $titleAr",
                titleEn = "📿 $titleEn",
                subtitleAr = firstZikr.titleAr,
                subtitleEn = titleEn,
                duaaAr = firstZikr.textAr,
                duaaEn = firstZikr.textEn
            ),
            autoDismissMs = 35_000L,
            showOverExternalApps = cfg.floatingAdhanOverlayEnabled && !isActivityInForeground
        )
    }

    fun stopSpiritualAudio() {
        registerUserInteraction()
        adhanAudioPlayer.stopAll()
        dismissActivePrayerAlert()
    }

    fun dismissActivePrayerAlert() {
        registerUserInteraction()
        alertAutoDismissJob?.cancel()
        alertAutoDismissJob = null
        _activePrayerAlert.value = null
        adhanAudioPlayer.stopAll()
        MouseControlBus.dispatch(MouseActionEvent.HideFloatingPrayerBanner)
    }

    fun returnToOriginalTvSystemSafely() {
        registerUserInteraction()
        MouseControlBus.markOriginalOsEscape(true)
        deviceBridge.switchToOriginalLauncher()
    }

    private fun recomputeNightDimming(cfg: TvDashboardConfig, nowMs: Long) {
        val scheduledActive = cfg.autoNightDimEnabled &&
            IslamicContentCatalog.isNightDimWindowActive(nowMs, cfg.nightDimStartHour, cfg.nightDimEndHour)
        val active = _appMode.value == AppMode.TV && (cfg.manualNightDimActive || scheduledActive)
        val alpha = if (active) IslamicContentCatalog.nightDimAlphaForStrength(cfg.nightDimStrength) else 0f
        _effectiveNightDimAlpha.value = alpha
        if (MouseControlBus.isServiceRunning.value) {
            MouseControlBus.dispatch(MouseActionEvent.SetGlobalNightDim(active = active, alpha = alpha))
        }
    }

    private fun evaluatePrayerAndAzkarAlerts(
        cfg: TvDashboardConfig,
        schedule: PrayerSchedule,
        effectiveNowMs: Long
    ) {
        if (_appMode.value != AppMode.TV) return
        val cal = Calendar.getInstance().apply { timeInMillis = effectiveNowMs }
        val dayKey = "${cal.get(Calendar.YEAR)}_${cal.get(Calendar.DAY_OF_YEAR)}"
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)

        // Purge yesterday's keys so memory stays tiny
        if (firedDailyAlertKeys.size > 40) {
            firedDailyAlertKeys.removeAll { !it.startsWith(dayKey) }
        }

        val obligatoryIds = setOf("fajr", "dhuhr", "asr", "maghrib", "isha")
        val preMins = cfg.preAdhanReminderMinutes.coerceIn(0, 30)

        for (prayer in schedule.entries) {
            if (prayer.id !in obligatoryIds) continue

            // 1. Pre-Adhan Reminder (default 10 minutes before each prayer)
            if (preMins > 0) {
                val targetPreMin = (prayer.minutesFromMidnight - preMins + 1440) % 1440
                val preKey = "$dayKey:${prayer.id}:pre_$preMins"
                if (nowMin == targetPreMin && firedDailyAlertKeys.add(preKey)) {
                    firePreAdhanAlert(
                        prayerId = prayer.id,
                        prayerNameAr = prayer.nameAr,
                        prayerNameEn = prayer.nameEn,
                        minutesBefore = preMins,
                        cfg = cfg
                    )
                }
            }

            // 2. Full Adhan at exact prayer time
            if (cfg.adhanAlertEnabled) {
                val adhanKey = "$dayKey:${prayer.id}:adhan"
                if (nowMin == prayer.minutesFromMidnight && firedDailyAlertKeys.add(adhanKey)) {
                    fireFullAdhanAlert(
                        prayerId = prayer.id,
                        prayerNameAr = prayer.nameAr,
                        prayerNameEn = prayer.nameEn,
                        cfg = cfg
                    )
                }
            }
        }

        // 3. Automatic Morning & Evening Azkar prompts at their daily windows
        if (cfg.autoMorningEveningAzkar) {
            val fajrMin = schedule.entries.firstOrNull { it.id == "fajr" }?.minutesFromMidnight ?: 300
            val asrMin = schedule.entries.firstOrNull { it.id == "asr" }?.minutesFromMidnight ?: 930
            val morningTriggerMin = (fajrMin + 25) % 1440
            val eveningTriggerMin = (asrMin + 20) % 1440

            val morningKey = "$dayKey:azkar_morning"
            if (nowMin == morningTriggerMin && firedDailyAlertKeys.add(morningKey)) {
                triggerScheduledAzkar(AzkarPeriod.MORNING, cfg)
            }
            val eveningKey = "$dayKey:azkar_evening"
            if (nowMin == eveningTriggerMin && firedDailyAlertKeys.add(eveningKey)) {
                triggerScheduledAzkar(AzkarPeriod.EVENING, cfg)
            }
        }
    }

    private fun firePreAdhanAlert(
        prayerId: String,
        prayerNameAr: String,
        prayerNameEn: String,
        minutesBefore: Int,
        cfg: TvDashboardConfig
    ) {
        adhanAudioPlayer.playPreAdhanReminder(
            prayerNameAr = prayerNameAr,
            minutesBefore = minutesBefore,
            duckMediaAudio = cfg.khushuAutoDuckEnabled
        )
        showAlertOverlay(
            alert = ActivePrayerAlert(
                kind = PrayerAlertKind.PRE_ADHAN,
                prayerId = prayerId,
                titleAr = "⏰ تذكير قبل الأذان — صلاة $prayerNameAr",
                titleEn = "⏰ Pre-Adhan Reminder — $prayerNameEn",
                subtitleAr = "متبقي $minutesBefore دقائق على أذان $prayerNameAr • حيّ على الاستعداد للصلاة",
                subtitleEn = "$minutesBefore minutes remaining until $prayerNameEn Adhan",
                remainingMinutes = minutesBefore
            ),
            autoDismissMs = 20_000L,
            showOverExternalApps = cfg.floatingAdhanOverlayEnabled
        )
    }

    private fun fireFullAdhanAlert(
        prayerId: String,
        prayerNameAr: String,
        prayerNameEn: String,
        cfg: TvDashboardConfig
    ) {
        adhanAudioPlayer.playAdhanAnnouncement(
            prayerNameAr = prayerNameAr,
            includeDuaaAfterAdhan = cfg.khushuAutoDuckEnabled,
            duckMediaAudio = cfg.khushuAutoDuckEnabled
        )
        showAlertOverlay(
            alert = ActivePrayerAlert(
                kind = PrayerAlertKind.ADHAN,
                prayerId = prayerId,
                titleAr = "🕌 حان الآن موعد أذان $prayerNameAr",
                titleEn = "🕌 Time for $prayerNameEn Adhan",
                subtitleAr = "الله أكبر، الله أكبر • حيّ على الصلاة، حيّ على الفلاح",
                subtitleEn = "Allahu Akbar • Come to Prayer, Come to Success",
                duaaAr = IslamicContentCatalog.ADHAN_DUAA_AR,
                duaaEn = IslamicContentCatalog.ADHAN_DUAA_EN
            ),
            autoDismissMs = 38_000L,
            showOverExternalApps = cfg.floatingAdhanOverlayEnabled
        )
    }

    private fun triggerScheduledAzkar(period: AzkarPeriod, cfg: TvDashboardConfig) {
        if (cfg.azkarVoiceEnabled) {
            playCurrentAzkar(period)
        } else {
            val isMorning = period == AzkarPeriod.MORNING
            val first = IslamicContentCatalog.azkarForPeriod(period).first()
            showAlertOverlay(
                alert = ActivePrayerAlert(
                    kind = PrayerAlertKind.AZKAR,
                    prayerId = period.name.lowercase(),
                    titleAr = if (isMorning) "☀️ حان وقت أذكار الصباح" else "🌇 حان وقت أذكار المساء",
                    titleEn = if (isMorning) "☀️ Time for Morning Azkar" else "🌇 Time for Evening Azkar",
                    subtitleAr = first.titleAr,
                    subtitleEn = if (isMorning) "Morning Remembrance" else "Evening Remembrance",
                    duaaAr = first.textAr,
                    duaaEn = first.textEn
                ),
                autoDismissMs = 22_000L,
                showOverExternalApps = cfg.floatingAdhanOverlayEnabled && !isActivityInForeground
            )
        }
    }

    private fun showAlertOverlay(
        alert: ActivePrayerAlert,
        autoDismissMs: Long,
        showOverExternalApps: Boolean
    ) {
        _activePrayerAlert.value = alert
        alertAutoDismissJob?.cancel()
        alertAutoDismissJob = viewModelScope.launch {
            delay(autoDismissMs)
            if (_activePrayerAlert.value?.triggeredAtMs == alert.triggeredAtMs) {
                _activePrayerAlert.value = null
            }
        }
        val isAr = config.value.languageCode == "ar"
        if (showOverExternalApps && MouseControlBus.isServiceRunning.value) {
            MouseControlBus.dispatch(
                MouseActionEvent.ShowFloatingPrayerBanner(
                    title = if (isAr) alert.titleAr else alert.titleEn,
                    subtitle = if (isAr) alert.subtitleAr else alert.subtitleEn,
                    duaa = if (isAr) alert.duaaAr else alert.duaaEn,
                    durationMs = autoDismissMs.coerceAtMost(24_000L)
                )
            )
        }
    }

    override fun onCleared() {
        adhanAudioPlayer.release()
        tvLanServer.stop()
        phoneLanClient.stopDiscovery()
        super.onCleared()
    }

    private fun calculatePrayerForConfig(cfg: TvDashboardConfig, nowMs: Long): PrayerSchedule {
        return if (cfg.useCustomGpsLocation) {
            PrayerTimeEngine.calculateToday(
                cityKey = cfg.cityKey,
                methodKey = cfg.calculationMethod,
                hijriOffsetDays = cfg.hijriOffsetDays,
                nowMillis = nowMs,
                customLat = cfg.customLatitude,
                customLon = cfg.customLongitude,
                customTzHours = cfg.customTimezoneHours
            )
        } else {
            PrayerTimeEngine.calculateToday(
                cityKey = cfg.cityKey,
                methodKey = cfg.calculationMethod,
                hijriOffsetDays = cfg.hijriOffsetDays,
                nowMillis = nowMs
            )
        }
    }

    private fun startPhoneDiscoveryAndAutoConnect() {
        val selfIp = deviceBridge.getLocalLanIp()
        phoneLanClient.startDiscovery(viewModelScope, selfLocalIp = selfIp)
        // If we already have a saved real LAN TV IP, try reconnecting to it right away!
        viewModelScope.launch {
            delay(350L)
            val currentIp = _connectedTvIp.value
            if (currentIp.isNotBlank() && currentIp != "127.0.0.1") {
                refreshConnectedTvStatus()
            } else {
                val savedRealTv = pairedTvs.value.firstOrNull { it.hostIp != "127.0.0.1" && it.hostIp.isNotBlank() }
                if (savedRealTv != null && _remoteSnapshot.value == null) {
                    connectToTv(savedRealTv.hostIp, savedRealTv.tvName)
                }
            }
        }
    }

    fun setAppMode(mode: AppMode) {
        registerUserInteraction()
        _appMode.value = mode
        MouseControlBus.saveLastAppMode(getApplication(), mode.name)
        if (mode == AppMode.PHONE) {
            startPhoneDiscoveryAndAutoConnect()
        } else {
            phoneLanClient.stopDiscovery()
            if (!tvLanServer.isRunning) {
                tvLanServer.start("OfoqTV")
            }
        }
    }

    fun setTvScreen(screen: TvScreen) {
        registerUserInteraction()
        _tvScreen.value = screen
    }

    fun setPhoneTab(tab: PhoneTab) {
        _phoneTab.value = tab
    }

    fun dismissIncomingMediaPreview() {
        registerUserInteraction()
        _incomingMediaPreview.value = null
    }

    fun showBanner(message: String) {
        _tvBannerMessage.value = message
        viewModelScope.launch {
            delay(4_500L)
            if (_tvBannerMessage.value == message) {
                _tvBannerMessage.value = null
            }
        }
    }

    fun refreshInstalledApps() {
        viewModelScope.launch(Dispatchers.IO) {
            _installedApps.value = deviceBridge.queryInstalledApps()
        }
    }

    fun refreshTelemetry() {
        viewModelScope.launch(Dispatchers.IO) {
            _telemetry.value = deviceBridge.readTelemetry()
        }
    }

    fun refreshWeatherIfOnline() {
        viewModelScope.launch(Dispatchers.IO) {
            val cfg = repository.getConfig()
            val result = if (cfg.useCustomGpsLocation) {
                weatherFetcher.fetchForCoordinates(cfg.customLatitude, cfg.customLongitude)
            } else {
                weatherFetcher.fetchForCity(PrayerTimeEngine.cityByKey(cfg.cityKey))
            }
            if (result != null) {
                repository.updateConfig {
                    it.copy(
                        cachedTempC = result.tempC,
                        cachedWeatherAr = result.conditionAr,
                        cachedWeatherEn = result.conditionEn,
                        cachedWeatherUpdatedMs = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    // --- Virtual Mouse & Custom Remote Keys ---
    fun setMouseToggleKeyCode(keyCode: Int) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(mouseToggleKeyCode = keyCode) }
            showBanner(
                if (config.value.languageCode == "ar") {
                    "تم تعيين زر الماوس: ${MouseControlBus.keyCodeDisplayName(keyCode)}"
                } else {
                    "Mouse toggle button set: ${MouseControlBus.keyCodeDisplayName(keyCode)}"
                }
            )
        }
    }

    fun setNetworkShortcutKeyCode(keyCode: Int) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(networkShortcutKeyCode = keyCode) }
            showBanner(
                if (config.value.languageCode == "ar") {
                    "تم تعيين زر الشبكة: ${MouseControlBus.keyCodeDisplayName(keyCode)}"
                } else {
                    "Network shortcut set: ${MouseControlBus.keyCodeDisplayName(keyCode)}"
                }
            )
        }
    }

    fun setMouseSpeed(speed: Int) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(mouseSpeed = speed.coerceIn(1, 5)) }
        }
    }

    fun toggleVirtualMouse() {
        registerUserInteraction()
        val isAr = config.value.languageCode == "ar"
        if (MouseControlBus.isServiceRunning.value) {
            MouseControlBus.dispatch(MouseActionEvent.Toggle)
        } else {
            val next = !MouseControlBus.isInAppMouseActive.value
            MouseControlBus.setInAppMouseActive(next)
            showBanner(
                if (next) {
                    if (isAr) "🖱️ الماوس نشط الآن! حرّك بالأسهم واضغط OK للنقر"
                    else "🖱️ Mouse Active! Move with D-Pad, OK to click"
                } else {
                    if (isAr) "تم إيقاف الماوس الافتراضي" else "Virtual Mouse Off"
                }
            )
        }
    }

    // --- One-Tap VPN DNS Shield ---
    fun setVpnDnsProfile(profileKey: String, customDns: String? = null) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig {
                it.copy(
                    vpnDnsProfile = profileKey,
                    customDnsServer = customDns?.trim()?.ifBlank { it.customDnsServer } ?: it.customDnsServer
                )
            }
            if (VpnControlBus.isConnected.value) {
                startOfoqVpnService()
            }
        }
    }

    fun getResolvedDnsServer(): String {
        val cfg = config.value
        val profile = VpnDnsProfile.fromKey(cfg.vpnDnsProfile)
        return if (profile == VpnDnsProfile.CUSTOM && cfg.customDnsServer.isNotBlank()) {
            cfg.customDnsServer
        } else {
            profile.primaryDns
        }
    }

    fun startOfoqVpnService() {
        registerUserInteraction()
        val ctx = getApplication<Application>()
        val dns = getResolvedDnsServer()
        val intent = Intent(ctx, OfoqVpnService::class.java).apply {
            action = OfoqVpnService.ACTION_START
            putExtra(OfoqVpnService.EXTRA_DNS_SERVER, dns)
        }
        ctx.startService(intent)
        showBanner(
            if (config.value.languageCode == "ar") "تم تفعيل درع VPN ($dns)" else "VPN Shield Active ($dns)"
        )
    }

    fun stopOfoqVpnService() {
        registerUserInteraction()
        val ctx = getApplication<Application>()
        val intent = Intent(ctx, OfoqVpnService::class.java).apply {
            action = OfoqVpnService.ACTION_STOP
        }
        ctx.startService(intent)
        showBanner(
            if (config.value.languageCode == "ar") "تم إيقاف VPN" else "VPN Shield Disconnected"
        )
    }

    // --- Phone GPS Region & Exact Time Sync to TV ---
    fun syncPhoneGpsAndTimeToTv() {
        viewModelScope.launch {
            val isAr = config.value.languageCode == "ar"
            val host = _connectedTvIp.value
            if (host.isBlank()) {
                _gpsSyncStatus.value = if (isAr) "اتصل بالتلفاز أولاً لمزامنة الوقت والموقع" else "Connect to a TV first to sync GPS & clock"
                return@launch
            }
            _gpsSyncStatus.value = if (isAr) "جاري قراءة الموقع والوقت من الهاتف..." else "Reading phone GPS & time..."
            val gps = phoneLocationSync.readPhoneLocationAndTime()
            val payload = JSONObject().apply {
                put("latitude", gps.latitude)
                put("longitude", gps.longitude)
                put("cityName", gps.cityName)
                put("timezoneHours", gps.timezoneHours)
                put("phoneEpochMs", gps.phoneEpochMs)
            }
            val result = phoneLanClient.sendCommand(host, "SYNC_LOCATION_TIME", payload)
            if (result.isFailure) {
                _gpsSyncStatus.value = if (isAr) "⚠ تعذر إرسال الموقع للتلفاز ($host)" else "⚠ Failed to reach TV ($host)"
                return@launch
            } else {
                _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
            }
            _gpsSyncStatus.value = if (isAr) {
                "✓ تمت مزامنة المنطقة والوقت: ${gps.cityName} (UTC${if (gps.timezoneHours >= 0) "+" else ""}${"%.1f".format(gps.timezoneHours)})"
            } else {
                "✓ Synced GPS & Clock: ${gps.cityName} (UTC${if (gps.timezoneHours >= 0) "+" else ""}${"%.1f".format(gps.timezoneHours)})"
            }
        }
    }

    private suspend fun applyLocationTimeSyncLocally(payload: JSONObject) {
        val lat = payload.optDouble("latitude", 24.7136)
        val lon = payload.optDouble("longitude", 46.6753)
        val cityName = payload.optString("cityName", "").trim()
        val tzHours = payload.optDouble("timezoneHours", 3.0)
        val phoneEpochMs = payload.optLong("phoneEpochMs", System.currentTimeMillis())
        val driftOffset = phoneEpochMs - System.currentTimeMillis()

        repository.updateConfig {
            it.copy(
                useCustomGpsLocation = true,
                customLatitude = lat,
                customLongitude = lon,
                customCityName = cityName.ifBlank { "${"%.2f".format(lat)}, ${"%.2f".format(lon)}" },
                customTimezoneHours = tzHours,
                clockOffsetMs = driftOffset
            )
        }
        recalculatePrayerNow()
        refreshWeatherIfOnline()
        val isAr = config.value.languageCode == "ar"
        showBanner(
            if (isAr) "تمت مزامنة المنطقة والوقت من الهاتف: $cityName"
            else "Synced region & clock from phone: $cityName"
        )
    }

    // --- Local TV Dashboard Mutations ---
    fun setLanguage(code: String) {
        registerUserInteraction()
        viewModelScope.launch { repository.updateConfig { it.copy(languageCode = code) } }
    }

    fun setWallpaper(wallpaperKey: String) {
        registerUserInteraction()
        viewModelScope.launch { repository.updateConfig { it.copy(wallpaperKey = wallpaperKey) } }
    }

    fun setAccent(accentKey: String) {
        registerUserInteraction()
        viewModelScope.launch { repository.updateConfig { it.copy(accentKey = accentKey) } }
    }

    fun updateAmbientLighting(glowLevel: Int? = null, animated: Boolean? = null) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { cur ->
                cur.copy(
                    ambientGlowLevel = (glowLevel ?: cur.ambientGlowLevel).coerceIn(0, 3),
                    ambientGlowAnimated = animated ?: cur.ambientGlowAnimated
                )
            }
        }
    }

    fun updateAdGuardSettings(
        ytAutoSkip: Boolean? = null,
        ytAutoMute: Boolean? = null,
        dnsLocalBlock: Boolean? = null
    ) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { cur ->
                cur.copy(
                    ytAdAutoSkipEnabled = ytAutoSkip ?: cur.ytAdAutoSkipEnabled,
                    ytAdAutoMuteEnabled = ytAutoMute ?: cur.ytAdAutoMuteEnabled,
                    dnsLocalAdBlockEnabled = dnsLocalBlock ?: cur.dnsLocalAdBlockEnabled
                )
            }
            val updated = repository.getConfig()
            MouseControlBus.updateYoutubeAdGuardSettings(
                autoSkip = updated.ytAdAutoSkipEnabled,
                autoMute = updated.ytAdAutoMuteEnabled,
                context = getApplication()
            )
            VpnControlBus.setLocalAdBlockEnabled(updated.dnsLocalAdBlockEnabled)
        }
    }

    fun refreshSmartTubeStatus() {
        _isSmartTubeInstalled.value = smartTubeManager.findInstalledSmartTubePackage() != null
    }

    fun launchOrInstallSmartTube() {
        registerUserInteraction()
        val isAr = config.value.languageCode == "ar"
        if (smartTubeManager.launchInstalledSmartTube()) {
            _isSmartTubeInstalled.value = true
            return
        }
        _isSmartTubeInstalled.value = false
        val currentState = _smartTubeState.value
        if (currentState is SmartTubeState.Checking || currentState is SmartTubeState.Downloading) return

        viewModelScope.launch {
            if (currentState is SmartTubeState.ReadyToInstall) {
                val res = smartTubeManager.installSmartTubeApk(currentState.apkFilePath)
                if (res == ApkInstallResult.NEEDS_PERMISSION) {
                    showBanner(
                        if (isAr) "اسمح بتثبيت التطبيقات من أفق TV ثم اضغط تثبيت SmartTube مجدداً"
                        else "Allow install permission for Ofoq TV then tap Install SmartTube again"
                    )
                }
                return@launch
            }
            _smartTubeState.value = SmartTubeState.Checking
            val result = smartTubeManager.downloadLatestSmartTubeApk(isArabic = isAr) { progress ->
                _smartTubeState.value = progress
            }
            _smartTubeState.value = result
            if (result is SmartTubeState.ReadyToInstall) {
                val installRes = smartTubeManager.installSmartTubeApk(result.apkFilePath)
                when (installRes) {
                    ApkInstallResult.NEEDS_PERMISSION -> showBanner(
                        if (isAr) "فعّل إذن تثبيت التطبيقات لأفق TV ثم اضغط تثبيت SmartTube"
                        else "Enable Install Unknown Apps for Ofoq TV then tap Install SmartTube"
                    )
                    ApkInstallResult.LAUNCHED_SESSION, ApkInstallResult.LAUNCHED_INTENT_FALLBACK -> showBanner(
                        if (isAr) "✓ اختر (تثبيت) من نافذة النظام لإكمال تثبيت SmartTube بدون إعلانات"
                        else "✓ Confirm Install in the system prompt to finish SmartTube setup"
                    )
                    ApkInstallResult.FAILED -> showBanner(
                        if (isAr) "تعذر فتح المثبّت — حاول مرة أخرى" else "Could not open installer — try again"
                    )
                }
            }
        }
    }

    fun setAmbientMode(enabled: Boolean) {
        if (!enabled) registerUserInteraction()
        viewModelScope.launch { repository.updateConfig { it.copy(isAmbientMode = enabled) } }
    }

    fun setPrayerCity(cityKey: String) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig {
                it.copy(cityKey = cityKey, useCustomGpsLocation = false)
            }
            recalculatePrayerNow()
            refreshWeatherIfOnline()
        }
    }

    fun setCalculationMethod(methodKey: String) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(calculationMethod = methodKey) }
            recalculatePrayerNow()
        }
    }

    fun setHijriOffset(offsetDays: Int) {
        registerUserInteraction()
        viewModelScope.launch {
            repository.updateConfig { it.copy(hijriOffsetDays = offsetDays.coerceIn(-2, 2)) }
            recalculatePrayerNow()
        }
    }

    fun toggleWidget(widgetId: String, enabled: Boolean) {
        registerUserInteraction()
        viewModelScope.launch { repository.setWidgetEnabled(widgetId, enabled) }
    }

    fun deleteNote(id: Long) {
        registerUserInteraction()
        viewModelScope.launch { repository.deleteNote(id) }
    }

    fun toggleFavoriteApp(packageName: String) {
        registerUserInteraction()
        viewModelScope.launch {
            val cur = appPrefs.value.firstOrNull { it.packageName == packageName }
            repository.toggleFavoriteApp(
                packageName = packageName,
                currentlyFavorite = cur?.isFavorite == true,
                currentlyLocked = cur?.isLocked == true
            )
        }
    }

    fun toggleLockedApp(packageName: String) {
        registerUserInteraction()
        viewModelScope.launch {
            val cur = appPrefs.value.firstOrNull { it.packageName == packageName }
            val nextLocked = !(cur?.isLocked == true)
            repository.toggleLockedApp(
                packageName = packageName,
                currentlyFavorite = cur?.isFavorite == true,
                currentlyLocked = cur?.isLocked == true
            )
            val isAr = config.value.languageCode == "ar"
            showBanner(
                if (nextLocked) {
                    if (isAr) "🔒 تم قفل التطبيق برقم سري" else "🔒 App locked with PIN"
                } else {
                    if (isAr) "🔓 تم فك قفل التطبيق" else "🔓 App unlocked"
                }
            )
        }
    }

    fun launchApp(packageName: String) {
        registerUserInteraction()
        if (!deviceBridge.launchApp(packageName)) {
            showBanner(if (config.value.languageCode == "ar") "تعذر فتح التطبيق" else "Unable to launch app")
        }
    }

    fun setVolumePercent(percent: Int) {
        registerUserInteraction()
        deviceBridge.setVolumePercent(percent)
        refreshTelemetry()
    }

    fun toggleMute() {
        registerUserInteraction()
        deviceBridge.toggleMute()
        refreshTelemetry()
    }

    fun applySchedulePreset(schedule: DailyScheduleEntity) {
        registerUserInteraction()
        viewModelScope.launch {
            val widgetList = schedule.widgetsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            val payload = JSONObject().apply {
                put("sceneName", schedule.sceneTitle)
                put("accentKey", schedule.accentKey)
                put("wallpaperKey", schedule.wallpaperKey)
                if (widgetList.isNotEmpty()) {
                    put("enabledWidgets", JSONArray(widgetList))
                    put("orderedWidgets", JSONArray(widgetList))
                }
            }
            val host = _connectedTvIp.value
            if (_appMode.value == AppMode.PHONE && host.isNotBlank() && host != "127.0.0.1") {
                val res = phoneLanClient.sendCommand(host, "APPLY_AI_DIRECTIVE", payload)
                if (res.isSuccess) {
                    _remoteStatusMessage.value = "✓ ${schedule.sceneTitle}"
                    _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
                    return@launch
                }
            }
            applyDirectiveLocally(payload)
            showBanner("✓ ${schedule.sceneTitle}")
        }
    }

    fun deleteSharedMedia(media: SharedMediaEntity) {
        registerUserInteraction()
        viewModelScope.launch(Dispatchers.IO) {
            runCatching { File(media.localPath).delete() }
            repository.deleteSharedMedia(media.id)
        }
    }

    fun setSharedImageAsWallpaper(media: SharedMediaEntity) {
        if (!media.isImage) return
        setWallpaper("custom:${media.localPath}")
        showBanner(
            if (config.value.languageCode == "ar") "تم تعيين الصورة كخلفية للتلفاز" else "Photo set as TV wallpaper"
        )
    }

    private suspend fun recalculatePrayerNow() {
        val cfg = repository.getConfig()
        val effectiveNow = System.currentTimeMillis() + cfg.clockOffsetMs
        _nowMillis.value = effectiveNow
        _prayerSchedule.value = calculatePrayerForConfig(cfg, effectiveNow)
    }

    // --- Local LAN Server Handlers (TV Side) ---
    private suspend fun buildServerStatusJson(): JSONObject {
        val cfg = repository.getConfig()
        val wList = repository.getWidgets()
        val mediaList = repository.getSharedMediaOnce()
        val tel = deviceBridge.readTelemetry()
        val appsList = _installedApps.value.take(30)

        return JSONObject().apply {
            put("tvName", cfg.tvName)
            put("language", cfg.languageCode)
            put("wallpaper", cfg.wallpaperKey)
            put("accent", cfg.accentKey)
            put("sceneName", cfg.activeSceneName)
            put("cityKey", if (cfg.useCustomGpsLocation && cfg.customCityName.isNotBlank()) cfg.customCityName else cfg.cityKey)
            put("isAmbient", cfg.isAmbientMode)
            put("volume", tel.volumePercent)
            put("isMuted", tel.isMuted)
            put("mediaCount", mediaList.size)
            put("vpnConnected", VpnControlBus.isConnected.value)
            put("mouseActive", MouseControlBus.isMouseActive.value)
            put("screensaverTimeoutMinutes", cfg.screensaverTimeoutMinutes)
            put("screensaverSlideSeconds", cfg.screensaverSlideSeconds)
            put("screensaverCategoriesCsv", cfg.screensaverCategoriesCsv)
            put("screensaverIncludePhonePhotos", cfg.screensaverIncludePhonePhotos)
            put("screensaverKenBurns", cfg.screensaverKenBurns)
            put("screensaverBurnInProtection", cfg.screensaverBurnInProtection)
            put("githubUpdateRepo", cfg.githubUpdateRepo)
            put("activeInputFieldLabel", TvRemoteInputBus.activeFieldLabel.value)
            put("blockOldScreensaverAndGuardWake", cfg.blockOldScreensaverAndGuardWake)
            put("adhanAlertEnabled", cfg.adhanAlertEnabled)
            put("preAdhanReminderMinutes", cfg.preAdhanReminderMinutes)
            put("khushuAutoDuckEnabled", cfg.khushuAutoDuckEnabled)
            put("floatingAdhanOverlayEnabled", cfg.floatingAdhanOverlayEnabled)
            put("autoNightDimEnabled", cfg.autoNightDimEnabled)
            put("manualNightDimActive", cfg.manualNightDimActive)
            put("nightDimStrength", cfg.nightDimStrength)
            put("autoMorningEveningAzkar", cfg.autoMorningEveningAzkar)
            put("azkarVoiceEnabled", cfg.azkarVoiceEnabled)
            put("isSpiritualAudioPlaying", adhanAudioPlayer.isSpeaking.value)
            put("ambientGlowLevel", cfg.ambientGlowLevel)
            put("ambientGlowAnimated", cfg.ambientGlowAnimated)
            put("ytAdAutoSkipEnabled", cfg.ytAdAutoSkipEnabled)
            put("ytAdAutoMuteEnabled", cfg.ytAdAutoMuteEnabled)
            put("dnsLocalAdBlockEnabled", cfg.dnsLocalAdBlockEnabled)
            put("ytAdsSkippedCount", MouseControlBus.ytAdsSkippedCount.value)
            put("vpnAdsBlockedCount", VpnControlBus.adsBlockedCount.value)
            put("isSmartTubeInstalled", smartTubeManager.findInstalledSmartTubePackage() != null)
            val availTag = when (val u = _updateState.value) {
                is AppUpdateState.UpdateAvailable -> u.latestTag
                is AppUpdateState.ReadyToInstall -> u.latestTag
                else -> ""
            }
            put("updateAvailableTag", availTag)
            put("widgets", JSONArray().apply {
                wList.forEach { w ->
                    put(JSONObject().apply {
                        put("id", w.widgetId)
                        put("enabled", w.enabled)
                    })
                }
            })
            put("apps", JSONArray().apply {
                appsList.forEach { app ->
                    put(JSONObject().apply {
                        put("packageName", app.packageName)
                        put("label", app.label)
                    })
                }
            })
        }
    }

    private suspend fun handleIncomingRemoteCommand(
        action: String,
        payload: JSONObject
    ): Pair<Boolean, String> {
        registerUserInteraction()
        val isAr = config.value.languageCode == "ar"
        return when (action.uppercase()) {
            "NAV_UP" -> {
                if (config.value.isAmbientMode) {
                    repository.updateConfig { it.copy(isAmbientMode = false) }
                } else {
                    MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_DPAD_UP)
                }
                true to "UP"
            }
            "NAV_DOWN" -> {
                if (config.value.isAmbientMode) {
                    repository.updateConfig { it.copy(isAmbientMode = false) }
                } else {
                    MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_DPAD_DOWN)
                }
                true to "DOWN"
            }
            "NAV_LEFT" -> {
                if (config.value.isAmbientMode) {
                    repository.updateConfig { it.copy(isAmbientMode = false) }
                } else {
                    MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_DPAD_LEFT)
                }
                true to "LEFT"
            }
            "NAV_RIGHT" -> {
                if (config.value.isAmbientMode) {
                    repository.updateConfig { it.copy(isAmbientMode = false) }
                } else {
                    MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_DPAD_RIGHT)
                }
                true to "RIGHT"
            }
            "NAV_OK" -> {
                if (config.value.isAmbientMode) {
                    repository.updateConfig { it.copy(isAmbientMode = false) }
                } else if (MouseControlBus.isMouseActive.value) {
                    MouseControlBus.dispatch(MouseActionEvent.Click)
                } else {
                    MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_DPAD_CENTER)
                }
                true to "OK"
            }
            "NAV_HOME" -> {
                repository.updateConfig { it.copy(isAmbientMode = false) }
                _tvScreen.value = TvScreen.HOME
                if (!isActivityInForeground && MouseControlBus.isServiceRunning.value) {
                    MouseControlBus.dispatch(MouseActionEvent.GlobalAction(AccessibilityService.GLOBAL_ACTION_HOME))
                }
                true to "HOME"
            }
            "NAV_BACK" -> {
                when {
                    config.value.isAmbientMode -> repository.updateConfig { it.copy(isAmbientMode = false) }
                    !isActivityInForeground && MouseControlBus.isServiceRunning.value -> {
                        MouseControlBus.dispatch(MouseActionEvent.GlobalAction(AccessibilityService.GLOBAL_ACTION_BACK))
                    }
                    else -> MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_BACK)
                }
                true to "BACK"
            }
            "OPEN_SETTINGS" -> {
                repository.updateConfig { it.copy(isAmbientMode = false) }
                _tvScreen.value = TvScreen.SETTINGS
                true to "SETTINGS"
            }
            "OPEN_MEDIA" -> {
                repository.updateConfig { it.copy(isAmbientMode = false) }
                _tvScreen.value = TvScreen.MEDIA
                true to "MEDIA"
            }
            "OPEN_APPS" -> {
                repository.updateConfig { it.copy(isAmbientMode = false) }
                _tvScreen.value = TvScreen.APPS
                true to "APPS"
            }
            "OPEN_WEB_HUB" -> {
                repository.updateConfig { it.copy(isAmbientMode = false) }
                _tvScreen.value = TvScreen.WEB_HUB
                true to "WEB_HUB"
            }
            "MOUSE_TOGGLE" -> {
                toggleVirtualMouse()
                true to "Mouse toggled"
            }
            "MOUSE_MOVE" -> {
                val dx = payload.optDouble("dx", 0.0).toFloat()
                val dy = payload.optDouble("dy", 0.0).toFloat()
                MouseControlBus.dispatch(MouseActionEvent.Move(dx, dy))
                true to "Moved"
            }
            "MOUSE_CLICK" -> {
                MouseControlBus.dispatch(MouseActionEvent.Click)
                true to "Clicked"
            }
            "MOUSE_SCROLL" -> {
                val down = payload.optBoolean("down", true)
                MouseControlBus.dispatch(MouseActionEvent.Scroll(down))
                true to "Scrolled"
            }
            "SYNC_LOCATION_TIME" -> {
                applyLocationTimeSyncLocally(payload)
                true to "GPS & Clock synced"
            }
            "VPN_STOP" -> {
                stopOfoqVpnService()
                true to "VPN stopped"
            }
            "VOLUME_UP" -> {
                val vol = deviceBridge.adjustVolume(true)
                refreshTelemetry()
                showBanner(if (isAr) "الصوت: $vol%" else "Volume: $vol%")
                true to "Volume $vol%"
            }
            "VOLUME_DOWN" -> {
                val vol = deviceBridge.adjustVolume(false)
                refreshTelemetry()
                showBanner(if (isAr) "الصوت: $vol%" else "Volume: $vol%")
                true to "Volume $vol%"
            }
            "VOLUME_MUTE" -> {
                val muted = deviceBridge.toggleMute()
                refreshTelemetry()
                true to if (muted) "Muted" else "Unmuted"
            }
            "VOLUME_SET" -> {
                val vol = deviceBridge.setVolumePercent(payload.optInt("percent", 50))
                refreshTelemetry()
                true to "Volume $vol%"
            }
            "LAUNCH_APP" -> {
                val pkg = payload.optString("packageName", "")
                val query = payload.optString("query", "")
                val launched = if (pkg.isNotBlank()) {
                    deviceBridge.launchApp(pkg)
                } else {
                    deviceBridge.launchAppByName(query, _installedApps.value) != null
                }
                if (launched) true to "Launched" else false to "App not found"
            }
            "TOGGLE_WIDGET" -> {
                val id = payload.optString("widgetId", "")
                val enabled = payload.optBoolean("enabled", true)
                if (id.isNotBlank()) {
                    repository.setWidgetEnabled(id, enabled)
                    true to "Widget updated"
                } else false to "Missing widgetId"
            }
            "MOVE_WIDGET" -> {
                val id = payload.optString("widgetId", "")
                val moveUp = payload.optBoolean("moveUp", true)
                if (id.isNotBlank()) {
                    repository.moveWidget(id, moveUp)
                    true to "Widget moved"
                } else false to "Missing widgetId"
            }
            "SET_WALLPAPER" -> {
                val key = payload.optString("wallpaperKey", "aurora")
                repository.updateConfig { it.copy(wallpaperKey = key) }
                true to "Wallpaper updated"
            }
            "SET_ACCENT" -> {
                val key = payload.optString("accentKey", "sapphire")
                repository.updateConfig { it.copy(accentKey = key) }
                true to "Accent updated"
            }
            "UPDATE_AMBIENT_LIGHTING" -> {
                updateAmbientLighting(
                    glowLevel = if (payload.has("ambientGlowLevel")) payload.optInt("ambientGlowLevel") else null,
                    animated = if (payload.has("ambientGlowAnimated")) payload.optBoolean("ambientGlowAnimated") else null
                )
                true to if (isAr) "تم تحديث الإضاءة المحيطية" else "Ambient lighting updated"
            }
            "UPDATE_AD_GUARD" -> {
                updateAdGuardSettings(
                    ytAutoSkip = if (payload.has("ytAdAutoSkipEnabled")) payload.optBoolean("ytAdAutoSkipEnabled") else null,
                    ytAutoMute = if (payload.has("ytAdAutoMuteEnabled")) payload.optBoolean("ytAdAutoMuteEnabled") else null,
                    dnsLocalBlock = if (payload.has("dnsLocalAdBlockEnabled")) payload.optBoolean("dnsLocalAdBlockEnabled") else null
                )
                true to if (isAr) "تم تحديث حارس إعلانات يوتيوب والتلفاز" else "Ad Guard updated"
            }
            "LAUNCH_OR_INSTALL_SMARTTUBE" -> {
                launchOrInstallSmartTube()
                true to if (isAr) "جارٍ فتح/تثبيت SmartTube على التلفاز" else "Launching/installing SmartTube on TV"
            }
            "SET_ADGUARD_DNS_PROFILE" -> {
                setVpnDnsProfile(VpnDnsProfile.ADGUARD.key, null)
                true to if (isAr) "تم ضبط درع AdGuard DNS على التلفاز" else "AdGuard DNS profile selected"
            }
            "SET_LANGUAGE" -> {
                val lang = payload.optString("language", "ar")
                repository.updateConfig { it.copy(languageCode = lang) }
                true to "Language updated"
            }
            "SET_AMBIENT" -> {
                val enabled = payload.optBoolean("enabled", !config.value.isAmbientMode)
                if (!enabled) registerUserInteraction()
                repository.updateConfig { it.copy(isAmbientMode = enabled) }
                true to "Ambient updated"
            }
            "UPDATE_SCREENSAVER" -> {
                registerUserInteraction()
                repository.updateConfig { cur ->
                    cur.copy(
                        screensaverTimeoutMinutes = if (payload.has("timeoutMinutes")) payload.optInt("timeoutMinutes") else cur.screensaverTimeoutMinutes,
                        screensaverSlideSeconds = if (payload.has("slideSeconds")) payload.optInt("slideSeconds") else cur.screensaverSlideSeconds,
                        screensaverSource = if (payload.has("source")) payload.optString("source", cur.screensaverSource) else cur.screensaverSource,
                        screensaverCategoriesCsv = if (payload.has("categoriesCsv")) payload.optString("categoriesCsv", cur.screensaverCategoriesCsv) else cur.screensaverCategoriesCsv,
                        screensaverIncludePhonePhotos = if (payload.has("includePhonePhotos")) payload.optBoolean("includePhonePhotos") else cur.screensaverIncludePhonePhotos,
                        screensaverKenBurns = if (payload.has("kenBurns")) payload.optBoolean("kenBurns") else cur.screensaverKenBurns,
                        screensaverShowClockWeather = if (payload.has("showClockWeather")) payload.optBoolean("showClockWeather") else cur.screensaverShowClockWeather,
                        screensaverShowPrayer = if (payload.has("showPrayer")) payload.optBoolean("showPrayer") else cur.screensaverShowPrayer,
                        screensaverShowAzkarNotes = if (payload.has("showAzkarNotes")) payload.optBoolean("showAzkarNotes") else cur.screensaverShowAzkarNotes,
                        screensaverBurnInProtection = if (payload.has("burnInProtection")) payload.optBoolean("burnInProtection") else cur.screensaverBurnInProtection
                    )
                }
                true to "Screensaver updated"
            }
            "BOOST_RAM" -> {
                boostRamNow()
                true to "RAM Boosted"
            }
            "SET_SLEEP_TIMER" -> {
                val mins = payload.optInt("minutes", 0)
                setSleepTimerMinutes(mins)
                true to "Sleep timer: ${mins}m"
            }
            "SET_PRAYER_CITY" -> {
                val city = payload.optString("cityKey", "riyadh")
                repository.updateConfig { it.copy(cityKey = city, useCustomGpsLocation = false) }
                recalculatePrayerNow()
                refreshWeatherIfOnline()
                true to "City updated"
            }
            "PUSH_NOTE" -> {
                val title = payload.optString("title", if (isAr) "رسالة من الهاتف" else "From Phone")
                val body = payload.optString("body", "")
                if (body.isNotBlank()) {
                    repository.addNote(title, body, isPhoneNote = true, isPinned = true)
                    showBanner("$title: $body")
                    true to "Note displayed"
                } else false to "Empty note"
            }
            "SWITCH_ORIGINAL_OS" -> {
                returnToOriginalTvSystemSafely()
                true to "Switching to original launcher"
            }
            "UPDATE_SPIRITUAL_SETTINGS" -> {
                updateSpiritualAndComfortSettings(
                    blockOldScreensaverAndGuardWake = if (payload.has("blockOldScreensaverAndGuardWake")) payload.optBoolean("blockOldScreensaverAndGuardWake") else null,
                    adhanAlertEnabled = if (payload.has("adhanAlertEnabled")) payload.optBoolean("adhanAlertEnabled") else null,
                    preAdhanReminderMinutes = if (payload.has("preAdhanReminderMinutes")) payload.optInt("preAdhanReminderMinutes") else null,
                    khushuAutoDuckEnabled = if (payload.has("khushuAutoDuckEnabled")) payload.optBoolean("khushuAutoDuckEnabled") else null,
                    floatingAdhanOverlayEnabled = if (payload.has("floatingAdhanOverlayEnabled")) payload.optBoolean("floatingAdhanOverlayEnabled") else null,
                    autoNightDimEnabled = if (payload.has("autoNightDimEnabled")) payload.optBoolean("autoNightDimEnabled") else null,
                    manualNightDimActive = if (payload.has("manualNightDimActive")) payload.optBoolean("manualNightDimActive") else null,
                    nightDimStartHour = if (payload.has("nightDimStartHour")) payload.optInt("nightDimStartHour") else null,
                    nightDimEndHour = if (payload.has("nightDimEndHour")) payload.optInt("nightDimEndHour") else null,
                    nightDimStrength = if (payload.has("nightDimStrength")) payload.optInt("nightDimStrength") else null,
                    autoMorningEveningAzkar = if (payload.has("autoMorningEveningAzkar")) payload.optBoolean("autoMorningEveningAzkar") else null,
                    azkarVoiceEnabled = if (payload.has("azkarVoiceEnabled")) payload.optBoolean("azkarVoiceEnabled") else null
                )
                true to if (isAr) "تم تحديث إعدادات الأذان والراحة الليلية" else "Updated spiritual & comfort settings"
            }
            "TEST_PRE_ADHAN" -> {
                triggerTestPreAdhan()
                true to if (isAr) "تم تشغيل تجربة تذكير قبل الأذان" else "Triggered Pre-Adhan test"
            }
            "TEST_ADHAN" -> {
                triggerTestAdhan()
                true to if (isAr) "تم تشغيل تجربة الأذان ووضع الخشوع" else "Triggered Adhan & Khushu test"
            }
            "PLAY_AZKAR" -> {
                val periodStr = payload.optString("period", "").uppercase()
                val forced = when (periodStr) {
                    "MORNING" -> AzkarPeriod.MORNING
                    "EVENING" -> AzkarPeriod.EVENING
                    else -> null
                }
                playCurrentAzkar(forced)
                true to if (isAr) "جارٍ تشغيل الأذكار على التلفاز" else "Playing Azkar on TV"
            }
            "STOP_SPIRITUAL_AUDIO" -> {
                stopSpiritualAudio()
                true to if (isAr) "تم إيقاف الصوت والإشعار" else "Stopped audio & alert"
            }
            "TOGGLE_NIGHT_DIM" -> {
                toggleManualNightDim()
                true to if (isAr) "تم تبديل التعتيم الليلي" else "Toggled night dim"
            }
            "REMOTE_TEXT_INPUT" -> {
                val mode = payload.optString("mode", "SET").uppercase()
                val text = payload.optString("text", "")
                val handledInternally = TvRemoteInputBus.dispatchToInternalField(mode, text)
                if (handledInternally) {
                    true to if (isAr) "تمت الكتابة في التلفاز" else "Typed on TV"
                } else if (MouseControlBus.isServiceRunning.value) {
                    MouseControlBus.dispatch(MouseActionEvent.InjectText(mode, text))
                    true to if (isAr) "تم إرسال النص للتطبيق المفتوح" else "Typed into active TV app"
                } else {
                    if (mode == "SUBMIT") {
                        MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_ENTER)
                        true to "ENTER"
                    } else if (mode == "BACKSPACE") {
                        MouseControlBus.dispatchRemoteKey(KeyEvent.KEYCODE_DEL)
                        true to "DEL"
                    } else {
                        false to if (isAr) {
                            "حدد حقل الكتابة في التلفاز أولاً (أو فعّل إمكانية الوصول للكتابة داخل التطبيقات الخارجية)"
                        } else {
                            "Focus a text field on TV first (or enable Accessibility for external apps)"
                        }
                    }
                }
            }
            "SET_GITHUB_REPO" -> {
                val repo = payload.optString("repo", "").trim()
                if (repo.isNotBlank()) {
                    setGithubUpdateRepo(repo)
                    val normalized = appUpdater.normalizeRepoSlug(repo).ifBlank { repo }
                    true to if (isAr) "تم حفظ مستودع التحديثات: $normalized" else "Saved repo: $normalized"
                } else {
                    false to if (isAr) "أدخل اسم المستودع بصيغة username/repo" else "Enter repo as username/repo"
                }
            }
            "CHECK_APP_UPDATES" -> {
                val repoOverride = payload.optString("repo", "").trim().takeIf { it.isNotBlank() }
                checkForAppUpdates(silentIfUpToDate = false, overrideRepoInput = repoOverride)
                true to if (isAr) "جارٍ فحص التحديثات على التلفاز..." else "Checking updates on TV..."
            }
            "DOWNLOAD_INSTALL_UPDATE" -> {
                downloadAndInstallUpdate()
                true to if (isAr) "جارٍ تنزيل وتثبيت التحديث على التلفاز..." else "Downloading & installing update on TV..."
            }
            "APPLY_AI_DIRECTIVE" -> {
                applyDirectiveLocally(payload)
                true to "AI directive applied"
            }
            else -> false to "Unknown action: $action"
        }
    }

    private suspend fun handleIncomingSharedFile(received: ReceivedFilePayload) {
        registerUserInteraction()
        val id = repository.addSharedMedia(
            fileName = received.fileName,
            localPath = received.localPath,
            mimeType = received.mimeType,
            sizeBytes = received.sizeBytes
        )
        val entity = SharedMediaEntity(
            id = id,
            fileName = received.fileName,
            localPath = received.localPath,
            mimeType = received.mimeType,
            sizeBytes = received.sizeBytes
        )
        if (received.autoWallpaper && entity.isImage) {
            repository.updateConfig { it.copy(wallpaperKey = "custom:${received.localPath}") }
        }
        if (received.autoDisplay) {
            _incomingMediaPreview.value = entity
        }
        val isAr = config.value.languageCode == "ar"
        showBanner(
            if (isAr) "تم استلام ملف من الهاتف: ${received.fileName}"
            else "Received from phone: ${received.fileName}"
        )
    }

    // --- Phone Mode LAN Actions ---
    fun rescanLocalTvs() {
        val selfIp = deviceBridge.getLocalLanIp()
        phoneLanClient.stopDiscovery()
        phoneLanClient.startDiscovery(viewModelScope, selfLocalIp = selfIp)
        if (_connectedTvIp.value.isNotBlank()) {
            refreshConnectedTvStatus()
        }
    }

    fun connectToTv(hostIp: String, tvName: String? = null) {
        val cleanIp = hostIp.trim().substringBefore(":")
        val isAr = config.value.languageCode == "ar"
        if (cleanIp.isBlank()) {
            _remoteStatusMessage.value = if (isAr) "⚠ أدخل عنوان IP التلفاز الظاهر في إعدادات أفق TV" else "⚠ Enter the TV IP shown in Ofoq TV Settings"
            return
        }
        _connectedTvIp.value = cleanIp
        viewModelScope.launch {
            _remoteStatusMessage.value = if (isAr) "جاري الاتصال بـ $cleanIp..." else "Connecting to $cleanIp..."
            val snap = phoneLanClient.fetchStatus(cleanIp)
            _remoteSnapshot.value = snap
            if (snap != null) {
                if (cleanIp != "127.0.0.1") {
                    repository.savePairedTv(cleanIp, tvName ?: snap.tvName, OFOQ_LAN_PORT)
                }
                _remoteStatusMessage.value = if (cleanIp == "127.0.0.1") {
                    if (isAr) "وضع المعاينة المحلية (نفس الجهاز)" else "Local Preview Mode (same device)"
                } else {
                    if (isAr) "✓ متصل بالتلفاز: ${snap.tvName} ($cleanIp)" else "✓ Connected to TV: ${snap.tvName} ($cleanIp)"
                }
            } else {
                _remoteStatusMessage.value =
                    if (isAr) "⚠ تعذر الاتصال بـ $cleanIp — تأكد أن التلفاز والهاتف على نفس الواي فاي وأن أفق TV مفتوح على التلفاز"
                    else "⚠ Cannot reach $cleanIp — ensure both devices are on the same Wi-Fi and Ofoq TV is open"
            }
        }
    }

    fun refreshConnectedTvStatus() {
        val host = _connectedTvIp.value
        if (host.isBlank()) return
        viewModelScope.launch {
            _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
        }
    }

    fun sendRemoteCommand(action: String, payload: JSONObject = JSONObject()) {
        val host = _connectedTvIp.value
        val isAr = config.value.languageCode == "ar"
        if (host.isBlank()) {
            _remoteStatusMessage.value = if (isAr) {
                "⚠ لم يتم الاتصال بتلفاز بعد! اضغط بحث (تحديث) أو أدخل IP التلفاز بالأعلى."
            } else {
                "⚠ Not connected to a TV yet! Tap Scan or enter your TV IP above."
            }
            return
        }
        viewModelScope.launch {
            val res = phoneLanClient.sendCommand(host, action, payload)
            res.onSuccess { msg ->
                val isHighFreq = action.startsWith("MOUSE_MOVE") ||
                    (action == "REMOTE_TEXT_INPUT" && payload.optString("mode", "SET").uppercase() in setOf("SET", "BACKSPACE"))
                if (!isHighFreq) {
                    _remoteStatusMessage.value = "✓ $msg"
                    _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
                }
            }.onFailure { err ->
                _remoteStatusMessage.value = "⚠ ${err.localizedMessage ?: "Connection failed"}"
            }
        }
    }

    fun shareFileToTv(uri: Uri, autoDisplay: Boolean, autoWallpaper: Boolean) {
        val host = _connectedTvIp.value
        val isAr = config.value.languageCode == "ar"
        if (host.isBlank()) {
            _remoteStatusMessage.value = if (isAr) "⚠ اتصل بالتلفاز أولاً من تبويب الريموت" else "⚠ Connect to TV first in Remote tab"
            return
        }
        viewModelScope.launch {
            _isUploadingFile.value = true
            val res = phoneLanClient.uploadFileToTv(host, uri, autoDisplay, autoWallpaper)
            _isUploadingFile.value = false
            res.onSuccess { (name, size) ->
                val msg = if (isAr) "تم إرسال $name إلى التلفاز" else "Sent $name to TV"
                _remoteStatusMessage.value = "✓ $msg"
                _transferLogs.value = listOf(TransferLogItem(name, size, true, msg)) + _transferLogs.value
                _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Transfer failed"
                _remoteStatusMessage.value = "⚠ $msg"
                _transferLogs.value = listOf(TransferLogItem("File", 0L, false, msg)) + _transferLogs.value
            }
        }
    }

    // --- Hybrid AI Director (Personal Gemini Key + Firebase AI + Zero-Internet Offline Engine) ---
    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return

        _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = true, text = clean)
        _aiState.value = AiUiState.Loading

        viewModelScope.launch {
            try {
                val cfg = config.value
                val snap = _remoteSnapshot.value
                val wState = if (snap != null && snap.widgets.isNotEmpty()) {
                    snap.widgets.joinToString(", ") { "${it.first}=${if (it.second) "ON" else "OFF"}" }
                } else {
                    widgets.value.joinToString(", ") { "${it.widgetId}=${if (it.enabled) "ON" else "OFF"}" }
                }
                val appsSummary = if (snap != null && snap.apps.isNotEmpty()) {
                    snap.apps.take(20).joinToString(", ") { it.second }
                } else {
                    _installedApps.value.take(20).joinToString(", ") { it.label }
                }
                val contextSummary = """
                    Language: ${snap?.languageCode ?: cfg.languageCode}
                    Active Scene: ${snap?.sceneName ?: cfg.activeSceneName}
                    Wallpaper: ${snap?.wallpaperKey ?: cfg.wallpaperKey}
                    Accent: ${snap?.accentKey ?: cfg.accentKey}
                    Prayer City: ${snap?.cityKey ?: if (cfg.useCustomGpsLocation) cfg.customCityName else cfg.cityKey}
                    Ambient Mode: ${snap?.isAmbientMode ?: cfg.isAmbientMode}
                    Volume: ${snap?.volumePercent ?: _telemetry.value.volumePercent}%
                    Widgets: $wState
                    Sample Installed Apps: $appsSummary
                """.trimIndent()

                val directive = geminiDirector.processPrompt(
                    userPrompt = clean,
                    tvContextSummary = contextSummary,
                    userApiKey = cfg.userGeminiApiKey,
                    defaultArabic = cfg.languageCode == "ar"
                )
                executeAiDirective(directive)

                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    isUser = false,
                    text = directive.reply,
                    appliedSummary = directive.appliedSummary
                )
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI request timed out", e)
                val msg = if (config.value.languageCode == "ar") {
                    "انتهت مهلة الاتصال بالذكاء الاصطناعي. حاول مرة أخرى أو تحقق من الإنترنت."
                } else {
                    "AI request timed out. Please retry or check phone internet."
                }
                _aiState.value = AiUiState.Error(msg)
                _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = false, text = msg, isError = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI Director failed", e)
                val msg = e.localizedMessage ?: "AI request failed"
                _aiState.value = AiUiState.Error(msg)
                _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = false, text = msg, isError = true)
            }
        }
    }

    private suspend fun executeAiDirective(d: AiTvDirective) {
        if (d.dailySchedules.isNotEmpty()) {
            repository.replaceSchedules(d.dailySchedules)
        }
        val payload = JSONObject().apply {
            d.sceneName?.let { put("sceneName", it) }
            d.wallpaperKey?.let { put("wallpaperKey", it) }
            d.accentKey?.let { put("accentKey", it) }
            d.languageCode?.let { put("languageCode", it) }
            d.cityKey?.let { put("cityKey", it) }
            d.ambientMode?.let { put("ambientMode", it) }
            d.volumePercent?.let { put("volumePercent", it) }
            d.mute?.let { put("mute", it) }
            d.launchAppQuery?.let { put("launchAppQuery", it) }
            d.boostRam?.let { put("boostRam", it) }
            d.sleepTimerMinutes?.let { put("sleepTimerMinutes", it) }
            d.toggleMouse?.let { put("toggleMouse", it) }
            d.screensaverCategoriesCsv?.let { put("screensaverCategoriesCsv", it) }
            d.noteTitle?.let { put("noteTitle", it) }
            d.noteBody?.let { put("noteBody", it) }
            d.enabledWidgets?.let { put("enabledWidgets", JSONArray(it)) }
            d.orderedWidgets?.let { put("orderedWidgets", JSONArray(it)) }
        }
        if (payload.length() == 0) return

        val host = _connectedTvIp.value
        if (host.isNotBlank()) {
            val result = phoneLanClient.sendCommand(host, "APPLY_AI_DIRECTIVE", payload)
            if (result.isSuccess) {
                _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
                return
            }
        }
        applyDirectiveLocally(payload)
    }

    private suspend fun applyDirectiveLocally(payload: JSONObject) {
        repository.updateConfig { cur ->
            val newCity = payload.optString("cityKey", "").ifBlank { cur.cityKey }
            cur.copy(
                activeSceneName = payload.optString("sceneName", "").ifBlank { cur.activeSceneName },
                wallpaperKey = payload.optString("wallpaperKey", "").ifBlank { cur.wallpaperKey },
                accentKey = payload.optString("accentKey", "").ifBlank { cur.accentKey },
                languageCode = payload.optString("languageCode", "").ifBlank { cur.languageCode },
                cityKey = newCity,
                useCustomGpsLocation = if (payload.has("cityKey") && payload.optString("cityKey").isNotBlank()) false else cur.useCustomGpsLocation,
                isAmbientMode = if (payload.has("ambientMode")) payload.optBoolean("ambientMode") else cur.isAmbientMode,
                screensaverCategoriesCsv = payload.optString("screensaverCategoriesCsv", "").ifBlank { cur.screensaverCategoriesCsv }
            )
        }

        val enabledSet = payload.optJSONArray("enabledWidgets")?.let { arr ->
            (0 until arr.length()).map { arr.getString(it) }.toSet()
        }
        val orderedList = payload.optJSONArray("orderedWidgets")?.let { arr ->
            (0 until arr.length()).map { arr.getString(it) }
        }
        if (enabledSet != null || orderedList != null) {
            repository.setWidgetsState(enabledSet, orderedList)
        }

        val noteBody = payload.optString("noteBody", "")
        if (noteBody.isNotBlank()) {
            val title = payload.optString("noteTitle", "").ifBlank {
                if (config.value.languageCode == "ar") "تحديث الذكاء الاصطناعي" else "AI Note"
            }
            repository.addNote(title, noteBody, isPhoneNote = true, isPinned = true)
        }

        if (payload.has("volumePercent")) {
            deviceBridge.setVolumePercent(payload.optInt("volumePercent"))
            refreshTelemetry()
        }
        if (payload.has("mute")) {
            val wantMute = payload.optBoolean("mute")
            if (wantMute != deviceBridge.isMuted()) {
                deviceBridge.toggleMute()
            }
            refreshTelemetry()
        }
        if (payload.optBoolean("boostRam", false)) {
            boostRamNow()
        }
        if (payload.has("sleepTimerMinutes")) {
            setSleepTimerMinutes(payload.optInt("sleepTimerMinutes", 0))
        }
        if (payload.optBoolean("toggleMouse", false)) {
            toggleVirtualMouse()
        }
        val appQuery = payload.optString("launchAppQuery", "")
        if (appQuery.isNotBlank()) {
            deviceBridge.launchAppByName(appQuery, _installedApps.value)
        }

        recalculatePrayerNow()
        refreshWeatherIfOnline()
    }
}
