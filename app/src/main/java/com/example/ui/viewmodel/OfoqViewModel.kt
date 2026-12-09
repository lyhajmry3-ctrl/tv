package com.example.ui.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import android.util.Log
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
import com.example.domain.DeviceBridge
import com.example.domain.DeviceTelemetry
import com.example.domain.InstalledAppInfo
import com.example.domain.OfoqScreensaverImageLoader
import com.example.domain.PhoneLocationTimeSync
import com.example.domain.PrayerSchedule
import com.example.domain.PrayerTimeEngine
import com.example.domain.WeatherFetcher
import com.example.network.DiscoveredTv
import com.example.network.OFOQ_LAN_PORT
import com.example.network.PhoneLanClient
import com.example.network.ReceivedFilePayload
import com.example.network.RemoteTvSnapshot
import com.example.network.TvLanServer
import com.example.service.MouseActionEvent
import com.example.service.MouseControlBus
import com.example.service.OfoqVpnService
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
    private val weatherFetcher = WeatherFetcher()
    private val phoneLanClient = PhoneLanClient(application)
    private val geminiDirector = GeminiTvDirector()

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
    val isMouseServiceRunning: StateFlow<Boolean> = MouseControlBus.isServiceRunning
    val isMouseActive: StateFlow<Boolean> = MouseControlBus.isMouseActive
    val isInAppMouseActive: StateFlow<Boolean> = MouseControlBus.isInAppMouseActive
    val isVpnConnected: StateFlow<Boolean> = VpnControlBus.isConnected
    val vpnActiveDns: StateFlow<String> = VpnControlBus.activeDns
    val vpnQueriesProtected: StateFlow<Long> = VpnControlBus.queriesProtected

    private val _appMode = MutableStateFlow(
        if (deviceBridge.isRunningOnTvHardware()) AppMode.TV else AppMode.TV
    )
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

    private val _tvBannerMessage = MutableStateFlow<String?>(null)
    val tvBannerMessage: StateFlow<String?> = _tvBannerMessage.asStateFlow()

    private val _incomingMediaPreview = MutableStateFlow<SharedMediaEntity?>(null)
    val incomingMediaPreview: StateFlow<SharedMediaEntity?> = _incomingMediaPreview.asStateFlow()

    private val _remoteNavFocusIndex = MutableStateFlow(0)
    val remoteNavFocusIndex: StateFlow<Int> = _remoteNavFocusIndex.asStateFlow()

    private val _connectedTvIp = MutableStateFlow("127.0.0.1")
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

    private var sleepTimerJob: Job? = null

    @Volatile
    private var lastUserInteractionMs: Long = System.currentTimeMillis()

    private val tvLanServer = TvLanServer(
        context = application,
        scope = viewModelScope,
        statusProvider = { buildServerStatusJson() },
        commandHandler = { action, payload -> handleIncomingRemoteCommand(action, payload) },
        fileHandler = { received -> handleIncomingSharedFile(received) }
    )

    init {
        viewModelScope.launch {
            repository.ensureSeeded()
            val cfg = repository.getConfig()
            MouseControlBus.updateSettings(
                mouseKey = cfg.mouseToggleKeyCode,
                networkKey = cfg.networkShortcutKeyCode,
                speed = cfg.mouseSpeed,
                context = getApplication()
            )
            refreshInstalledApps()
            refreshTelemetry()
            tvLanServer.start("OfoqTV")
            phoneLanClient.startDiscovery()
            refreshWeatherIfOnline()
            connectToTv("127.0.0.1")
        }

        // Sync saved mouse key mappings into MouseControlBus & SharedPreferences whenever Room config changes
        viewModelScope.launch {
            repository.configFlow.collect { cfg ->
                MouseControlBus.updateSettings(
                    mouseKey = cfg.mouseToggleKeyCode,
                    networkKey = cfg.networkShortcutKeyCode,
                    speed = cfg.mouseSpeed,
                    context = getApplication()
                )
            }
        }

        // Live clock + prayer countdown ticker (incorporating phone-synced clock drift offset!)
        viewModelScope.launch {
            while (isActive) {
                val cfg = config.value
                val effectiveNow = System.currentTimeMillis() + cfg.clockOffsetMs
                _nowMillis.value = effectiveNow
                _prayerSchedule.value = calculatePrayerForConfig(cfg, effectiveNow)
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
        viewModelScope.launch {
            while (isActive) {
                delay(5_000L)
                val cfg = config.value
                val timeoutMin = cfg.screensaverTimeoutMinutes
                if (timeoutMin > 0 && _appMode.value == AppMode.TV && !cfg.isAmbientMode) {
                    val idleMs = System.currentTimeMillis() - lastUserInteractionMs
                    if (idleMs >= timeoutMin * 60_000L) {
                        setAmbientMode(true)
                    }
                }
            }
        }
    }

    fun registerUserInteraction() {
        lastUserInteractionMs = System.currentTimeMillis()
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
        viewModelScope.launch {
            repository.updateConfig { it.copy(focusStyle = styleKey) }
        }
    }

    fun setRemoteFocusSounds(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateConfig { it.copy(remoteFocusSounds = enabled) }
        }
    }

    fun setShowRemoteGuideBar(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateConfig { it.copy(showRemoteGuideBar = enabled) }
        }
    }

    fun boostRamNow() {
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

    override fun onCleared() {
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

    fun setAppMode(mode: AppMode) {
        _appMode.value = mode
        if (mode == AppMode.PHONE) {
            phoneLanClient.startDiscovery()
            refreshConnectedTvStatus()
            // Automatically sync region & time from Phone GPS when permission is already granted
            if (phoneLocationSync.hasLocationPermission()) {
                syncPhoneGpsAndTimeToTv()
            }
        }
    }

    fun setTvScreen(screen: TvScreen) {
        _tvScreen.value = screen
    }

    fun setPhoneTab(tab: PhoneTab) {
        _phoneTab.value = tab
    }

    fun dismissIncomingMediaPreview() {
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
        viewModelScope.launch {
            repository.updateConfig { it.copy(mouseSpeed = speed.coerceIn(1, 5)) }
        }
    }

    /**
     * NEVER dumps the user into Android Settings when they press the Mouse button!
     * - If the global Accessibility Service is enabled -> toggles the system-wide mouse over all apps.
     * - Otherwise -> immediately activates the Instant In-App Mouse overlay inside Ofoq TV & Web Hub.
     */
    fun toggleVirtualMouse() {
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
            _gpsSyncStatus.value = if (isAr) "جاري قراءة الموقع والوقت من الهاتف..." else "Reading phone GPS & time..."
            val gps = phoneLocationSync.readPhoneLocationAndTime()
            val payload = JSONObject().apply {
                put("latitude", gps.latitude)
                put("longitude", gps.longitude)
                put("cityName", gps.cityName)
                put("timezoneHours", gps.timezoneHours)
                put("phoneEpochMs", gps.phoneEpochMs)
            }
            val host = _connectedTvIp.value
            val result = phoneLanClient.sendCommand(host, "SYNC_LOCATION_TIME", payload)
            if (result.isFailure) {
                applyLocationTimeSyncLocally(payload)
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
        viewModelScope.launch { repository.updateConfig { it.copy(languageCode = code) } }
    }

    fun setWallpaper(wallpaperKey: String) {
        viewModelScope.launch { repository.updateConfig { it.copy(wallpaperKey = wallpaperKey) } }
    }

    fun setAccent(accentKey: String) {
        viewModelScope.launch { repository.updateConfig { it.copy(accentKey = accentKey) } }
    }

    fun setAmbientMode(enabled: Boolean) {
        viewModelScope.launch { repository.updateConfig { it.copy(isAmbientMode = enabled) } }
    }

    fun setPrayerCity(cityKey: String) {
        viewModelScope.launch {
            repository.updateConfig {
                it.copy(cityKey = cityKey, useCustomGpsLocation = false)
            }
            recalculatePrayerNow()
            refreshWeatherIfOnline()
        }
    }

    fun setCalculationMethod(methodKey: String) {
        viewModelScope.launch {
            repository.updateConfig { it.copy(calculationMethod = methodKey) }
            recalculatePrayerNow()
        }
    }

    fun setHijriOffset(offsetDays: Int) {
        viewModelScope.launch {
            repository.updateConfig { it.copy(hijriOffsetDays = offsetDays.coerceIn(-2, 2)) }
            recalculatePrayerNow()
        }
    }

    fun toggleWidget(widgetId: String, enabled: Boolean) {
        viewModelScope.launch { repository.setWidgetEnabled(widgetId, enabled) }
    }

    fun deleteNote(id: Long) {
        viewModelScope.launch { repository.deleteNote(id) }
    }

    fun toggleFavoriteApp(packageName: String) {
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
        if (!deviceBridge.launchApp(packageName)) {
            showBanner(if (config.value.languageCode == "ar") "تعذر فتح التطبيق" else "Unable to launch app")
        }
    }

    fun setVolumePercent(percent: Int) {
        deviceBridge.setVolumePercent(percent)
        refreshTelemetry()
    }

    fun toggleMute() {
        deviceBridge.toggleMute()
        refreshTelemetry()
    }

    fun applySchedulePreset(schedule: DailyScheduleEntity) {
        viewModelScope.launch {
            val widgetList = schedule.widgetsCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }
            repository.updateConfig {
                it.copy(
                    activeSceneName = schedule.sceneTitle,
                    accentKey = schedule.accentKey,
                    wallpaperKey = schedule.wallpaperKey
                )
            }
            if (widgetList.isNotEmpty()) {
                repository.setWidgetsState(enabledIds = widgetList.toSet(), orderedIds = widgetList)
            }
            showBanner("✓ ${schedule.sceneTitle}")
        }
    }

    fun deleteSharedMedia(media: SharedMediaEntity) {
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
        val isAr = config.value.languageCode == "ar"
        return when (action.uppercase()) {
            "NAV_UP" -> {
                _remoteNavFocusIndex.value = (_remoteNavFocusIndex.value - 1).coerceAtLeast(0)
                true to "NAV_UP"
            }
            "NAV_DOWN" -> {
                _remoteNavFocusIndex.value = (_remoteNavFocusIndex.value + 1).coerceAtMost(5)
                true to "NAV_DOWN"
            }
            "NAV_LEFT" -> {
                _tvScreen.value = when (_tvScreen.value) {
                    TvScreen.HOME -> TvScreen.APPS
                    TvScreen.APPS -> TvScreen.WEB_HUB
                    TvScreen.WEB_HUB -> TvScreen.MEDIA
                    TvScreen.MEDIA -> TvScreen.SETTINGS
                    TvScreen.SETTINGS -> TvScreen.HOME
                }
                true to "NAV_LEFT"
            }
            "NAV_RIGHT" -> {
                _tvScreen.value = when (_tvScreen.value) {
                    TvScreen.HOME -> TvScreen.SETTINGS
                    TvScreen.SETTINGS -> TvScreen.MEDIA
                    TvScreen.MEDIA -> TvScreen.WEB_HUB
                    TvScreen.WEB_HUB -> TvScreen.APPS
                    TvScreen.APPS -> TvScreen.HOME
                }
                true to "NAV_RIGHT"
            }
            "NAV_OK" -> {
                if (MouseControlBus.isMouseActive.value) {
                    MouseControlBus.dispatch(MouseActionEvent.Click)
                } else {
                    showBanner(if (isAr) "ريموت الهاتف: تأكيد (OK)" else "Phone Remote: OK")
                }
                true to "NAV_OK"
            }
            "NAV_HOME" -> {
                repository.updateConfig { it.copy(isAmbientMode = false) }
                _tvScreen.value = TvScreen.HOME
                true to "HOME"
            }
            "NAV_BACK" -> {
                if (config.value.isAmbientMode) {
                    repository.updateConfig { it.copy(isAmbientMode = false) }
                } else {
                    _tvScreen.value = TvScreen.HOME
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
                deviceBridge.switchToOriginalLauncher()
                true to "Switching to original launcher"
            }
            "APPLY_AI_DIRECTIVE" -> {
                applyDirectiveLocally(payload)
                true to "AI directive applied"
            }
            else -> false to "Unknown action: $action"
        }
    }

    private suspend fun handleIncomingSharedFile(received: ReceivedFilePayload) {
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
        phoneLanClient.stopDiscovery()
        phoneLanClient.startDiscovery()
        refreshConnectedTvStatus()
    }

    fun connectToTv(hostIp: String, tvName: String? = null) {
        val cleanIp = hostIp.trim().ifBlank { "127.0.0.1" }
        _connectedTvIp.value = cleanIp
        viewModelScope.launch {
            val snap = phoneLanClient.fetchStatus(cleanIp)
            _remoteSnapshot.value = snap
            if (snap != null) {
                repository.savePairedTv(cleanIp, tvName ?: snap.tvName, OFOQ_LAN_PORT)
                _remoteStatusMessage.value =
                    if (config.value.languageCode == "ar") "متصل بـ ${snap.tvName} ($cleanIp)"
                    else "Connected to ${snap.tvName} ($cleanIp)"
            } else {
                _remoteStatusMessage.value =
                    if (config.value.languageCode == "ar") "تعذر الاتصال بـ $cleanIp — تأكد من نفس الشبكة"
                    else "Cannot reach $cleanIp — verify same Wi-Fi/Hotspot"
            }
        }
    }

    fun refreshConnectedTvStatus() {
        viewModelScope.launch {
            _remoteSnapshot.value = phoneLanClient.fetchStatus(_connectedTvIp.value)
        }
    }

    fun sendRemoteCommand(action: String, payload: JSONObject = JSONObject()) {
        val host = _connectedTvIp.value
        viewModelScope.launch {
            val res = phoneLanClient.sendCommand(host, action, payload)
            res.onSuccess { msg ->
                if (!action.startsWith("MOUSE_MOVE")) {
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
        viewModelScope.launch {
            _isUploadingFile.value = true
            val res = phoneLanClient.uploadFileToTv(host, uri, autoDisplay, autoWallpaper)
            _isUploadingFile.value = false
            res.onSuccess { (name, size) ->
                val msg = if (config.value.languageCode == "ar") "تم إرسال $name إلى التلفاز" else "Sent $name to TV"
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

    // --- Gemini AI Director ---
    fun sendAiPrompt(prompt: String) {
        val clean = prompt.trim()
        if (clean.isEmpty()) return

        _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = true, text = clean)
        _aiState.value = AiUiState.Loading

        viewModelScope.launch {
            try {
                val cfg = config.value
                val wState = widgets.value.joinToString(", ") { "${it.widgetId}=${if (it.enabled) "ON" else "OFF"}" }
                val appsSummary = _installedApps.value.take(20).joinToString(", ") { it.label }
                val contextSummary = """
                    Language: ${cfg.languageCode}
                    Active Scene: ${cfg.activeSceneName}
                    Wallpaper: ${cfg.wallpaperKey}
                    Accent: ${cfg.accentKey}
                    Prayer City: ${if (cfg.useCustomGpsLocation) cfg.customCityName else cfg.cityKey}
                    Ambient Mode: ${cfg.isAmbientMode}
                    Volume: ${_telemetry.value.volumePercent}%
                    Widgets: $wState
                    Sample Installed Apps: $appsSummary
                """.trimIndent()

                val directive = geminiDirector.processPrompt(clean, contextSummary)
                executeAiDirective(directive)

                _aiMessages.value = _aiMessages.value + AiChatMessage(
                    isUser = false,
                    text = directive.reply,
                    appliedSummary = directive.appliedSummary
                )
                _aiState.value = AiUiState.Idle
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Gemini request timed out", e)
                val msg = if (config.value.languageCode == "ar") {
                    "انتهت مهلة الاتصال بالذكاء الاصطناعي. حاول مرة أخرى أو تحقق من الإنترنت على الهاتف."
                } else {
                    "AI request timed out. Please retry or check phone internet."
                }
                _aiState.value = AiUiState.Error(msg)
                _aiMessages.value = _aiMessages.value + AiChatMessage(isUser = false, text = msg, isError = true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Gemini AI Director failed", e)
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
            d.noteTitle?.let { put("noteTitle", it) }
            d.noteBody?.let { put("noteBody", it) }
            d.enabledWidgets?.let { put("enabledWidgets", JSONArray(it)) }
            d.orderedWidgets?.let { put("orderedWidgets", JSONArray(it)) }
        }

        val host = _connectedTvIp.value
        val result = phoneLanClient.sendCommand(host, "APPLY_AI_DIRECTIVE", payload)
        if (result.isFailure) {
            applyDirectiveLocally(payload)
        } else {
            _remoteSnapshot.value = phoneLanClient.fetchStatus(host)
        }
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
                isAmbientMode = if (payload.has("ambientMode")) payload.optBoolean("ambientMode") else cur.isAmbientMode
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
        if (payload.has("mute") && payload.optBoolean("mute")) {
            if (!deviceBridge.isMuted()) deviceBridge.toggleMute()
            refreshTelemetry()
        }
        val appQuery = payload.optString("launchAppQuery", "")
        if (appQuery.isNotBlank()) {
            deviceBridge.launchAppByName(appQuery, _installedApps.value)
        }

        recalculatePrayerNow()
        refreshWeatherIfOnline()
    }
}
