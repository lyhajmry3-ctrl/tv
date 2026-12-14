package com.example.service

import android.content.Context
import android.view.KeyEvent
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface MouseActionEvent {
    data object Toggle : MouseActionEvent
    data class Move(val dx: Float, val dy: Float) : MouseActionEvent
    data object Click : MouseActionEvent
    data class Scroll(val scrollDown: Boolean) : MouseActionEvent
    data class GlobalAction(val actionId: Int) : MouseActionEvent
    data class InjectText(val mode: String, val text: String) : MouseActionEvent
    data class ShowFloatingPrayerBanner(
        val title: String,
        val subtitle: String,
        val duaa: String = "",
        val durationMs: Long = 18_000L
    ) : MouseActionEvent
    data object HideFloatingPrayerBanner : MouseActionEvent
    data class SetGlobalNightDim(val active: Boolean, val alpha: Float) : MouseActionEvent
}

object MouseControlBus {
    private const val PREFS_NAME = "ofoq_mouse_prefs"
    private const val KEY_MOUSE = "mouse_toggle_key"
    private const val KEY_NET = "network_shortcut_key"
    private const val KEY_SPEED = "mouse_speed"
    private const val KEY_YT_AD_AUTO_SKIP = "yt_ad_auto_skip"
    private const val KEY_YT_AD_AUTO_MUTE = "yt_ad_auto_mute"
    private const val KEY_YT_ADS_SKIPPED = "yt_ads_skipped_count"

    const val BOOT_PREFS_NAME = "ofoq_boot_prefs"
    const val KEY_AUTO_LAUNCH_BOOT = "auto_launch_on_boot"
    const val KEY_GUARD_WAKE_SCREENSAVER = "guard_wake_and_screensaver"
    const val KEY_LAST_APP_MODE = "last_app_mode"

    // Respects user's deliberate "Return to Original TV OS" tap so the wake/screensaver guard never fights them
    @Volatile
    private var originalOsEscapeActive: Boolean = false

    fun markOriginalOsEscape(active: Boolean) {
        originalOsEscapeActive = active
    }

    fun isOriginalOsEscapeActive(): Boolean = originalOsEscapeActive

    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    // Accessibility-level mouse active (works everywhere over external apps)
    private val _isGlobalMouseActive = MutableStateFlow(false)
    val isGlobalMouseActive: StateFlow<Boolean> = _isGlobalMouseActive.asStateFlow()

    // Instant in-app mouse active (works immediately inside Ofoq TV & Web Hub without Settings!)
    private val _isInAppMouseActive = MutableStateFlow(false)
    val isInAppMouseActive: StateFlow<Boolean> = _isInAppMouseActive.asStateFlow()

    // Combined active flag for UI pills & indicators
    private val _isMouseActive = MutableStateFlow(false)
    val isMouseActive: StateFlow<Boolean> = _isMouseActive.asStateFlow()

    private val _isCapturingKey = MutableStateFlow(false)
    val isCapturingKey: StateFlow<Boolean> = _isCapturingKey.asStateFlow()

    private val _mouseToggleKeyCode = MutableStateFlow(KeyEvent.KEYCODE_MENU)
    val mouseToggleKeyCode: StateFlow<Int> = _mouseToggleKeyCode.asStateFlow()

    private val _networkShortcutKeyCode = MutableStateFlow(0)
    val networkShortcutKeyCode: StateFlow<Int> = _networkShortcutKeyCode.asStateFlow()

    private val _mouseSpeed = MutableStateFlow(3) // 1..5
    val mouseSpeed: StateFlow<Int> = _mouseSpeed.asStateFlow()

    // YouTube Official Ad Auto-Skip & Auto-Mute Guard state
    private val _ytAdAutoSkipEnabled = MutableStateFlow(true)
    val ytAdAutoSkipEnabled: StateFlow<Boolean> = _ytAdAutoSkipEnabled.asStateFlow()

    private val _ytAdAutoMuteEnabled = MutableStateFlow(true)
    val ytAdAutoMuteEnabled: StateFlow<Boolean> = _ytAdAutoMuteEnabled.asStateFlow()

    private val _ytAdsSkippedCount = MutableStateFlow(0L)
    val ytAdsSkippedCount: StateFlow<Long> = _ytAdsSkippedCount.asStateFlow()

    private val _isYoutubeAdMutedNow = MutableStateFlow(false)
    val isYoutubeAdMutedNow: StateFlow<Boolean> = _isYoutubeAdMutedNow.asStateFlow()

    private val _actions = MutableSharedFlow<MouseActionEvent>(extraBufferCapacity = 64)
    val actions: SharedFlow<MouseActionEvent> = _actions.asSharedFlow()

    // Real TV KeyEvent bridge from Phone Remote -> MainActivity
    private val _remoteKeyEvents = MutableSharedFlow<Int>(extraBufferCapacity = 64)
    val remoteKeyEvents: SharedFlow<Int> = _remoteKeyEvents.asSharedFlow()

    // Unified last user interaction timestamp across hardware keys, touch, mouse service & phone remote
    @Volatile
    var lastInteractionMs: Long = System.currentTimeMillis()
        private set

    fun notifyUserInteraction() {
        lastInteractionMs = System.currentTimeMillis()
    }

    fun dispatchRemoteKey(keyCode: Int) {
        notifyUserInteraction()
        _remoteKeyEvents.tryEmit(keyCode)
    }

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _isGlobalMouseActive.value = false
            syncCombinedActive()
        }
    }

    fun setGlobalMouseActive(active: Boolean) {
        notifyUserInteraction()
        _isGlobalMouseActive.value = active
        if (active) _isInAppMouseActive.value = false
        syncCombinedActive()
    }

    fun setInAppMouseActive(active: Boolean) {
        notifyUserInteraction()
        _isInAppMouseActive.value = active
        syncCombinedActive()
    }

    fun setCapturingKey(capturing: Boolean) {
        notifyUserInteraction()
        _isCapturingKey.value = capturing
    }

    private fun syncCombinedActive() {
        _isMouseActive.value = _isGlobalMouseActive.value || _isInAppMouseActive.value
    }

    fun updateSettings(mouseKey: Int, networkKey: Int, speed: Int, context: Context? = null) {
        val clampedSpeed = speed.coerceIn(1, 5)
        _mouseToggleKeyCode.value = mouseKey
        _networkShortcutKeyCode.value = networkKey
        _mouseSpeed.value = clampedSpeed
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putInt(KEY_MOUSE, mouseKey)
            ?.putInt(KEY_NET, networkKey)
            ?.putInt(KEY_SPEED, clampedSpeed)
            ?.apply()
    }

    fun saveAutoLaunchOnBoot(context: Context, enabled: Boolean) {
        context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_AUTO_LAUNCH_BOOT, enabled)
            .apply()
    }

    fun saveWakeAndScreensaverGuard(context: Context, enabled: Boolean) {
        context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putBoolean(KEY_GUARD_WAKE_SCREENSAVER, enabled)
            .apply()
    }

    fun saveLastAppMode(context: Context, modeName: String) {
        context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE).edit()
            .putString(KEY_LAST_APP_MODE, modeName)
            .apply()
    }

    fun loadLastAppMode(context: Context): String? {
        return context.getSharedPreferences(BOOT_PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_LAST_APP_MODE, null)
    }

    fun updateYoutubeAdGuardSettings(autoSkip: Boolean, autoMute: Boolean, context: Context? = null) {
        _ytAdAutoSkipEnabled.value = autoSkip
        _ytAdAutoMuteEnabled.value = autoMute
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putBoolean(KEY_YT_AD_AUTO_SKIP, autoSkip)
            ?.putBoolean(KEY_YT_AD_AUTO_MUTE, autoMute)
            ?.apply()
    }

    fun incrementYoutubeAdsSkipped(context: Context? = null) {
        val next = _ytAdsSkippedCount.value + 1L
        _ytAdsSkippedCount.value = next
        context?.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)?.edit()
            ?.putLong(KEY_YT_ADS_SKIPPED, next)
            ?.apply()
    }

    fun setYoutubeAdMutedNow(muted: Boolean) {
        _isYoutubeAdMutedNow.value = muted
    }

    fun loadSettings(context: Context) {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        if (prefs.contains(KEY_MOUSE)) {
            _mouseToggleKeyCode.value = prefs.getInt(KEY_MOUSE, KeyEvent.KEYCODE_MENU)
        }
        if (prefs.contains(KEY_NET)) {
            _networkShortcutKeyCode.value = prefs.getInt(KEY_NET, 0)
        }
        if (prefs.contains(KEY_SPEED)) {
            _mouseSpeed.value = prefs.getInt(KEY_SPEED, 3).coerceIn(1, 5)
        }
        if (prefs.contains(KEY_YT_AD_AUTO_SKIP)) {
            _ytAdAutoSkipEnabled.value = prefs.getBoolean(KEY_YT_AD_AUTO_SKIP, true)
        }
        if (prefs.contains(KEY_YT_AD_AUTO_MUTE)) {
            _ytAdAutoMuteEnabled.value = prefs.getBoolean(KEY_YT_AD_AUTO_MUTE, true)
        }
        if (prefs.contains(KEY_YT_ADS_SKIPPED)) {
            _ytAdsSkippedCount.value = prefs.getLong(KEY_YT_ADS_SKIPPED, 0L)
        }
    }

    fun dispatch(action: MouseActionEvent) {
        notifyUserInteraction()
        _actions.tryEmit(action)
    }

    fun keyCodeDisplayName(keyCode: Int): String {
        if (keyCode <= 0) return "—"
        val raw = KeyEvent.keyCodeToString(keyCode)
        return if (raw.startsWith("KEYCODE_")) {
            raw.removePrefix("KEYCODE_")
        } else {
            "KEY #$keyCode"
        }
    }
}
