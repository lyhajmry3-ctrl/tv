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
}

object MouseControlBus {
    private const val PREFS_NAME = "ofoq_mouse_prefs"
    private const val KEY_MOUSE = "mouse_toggle_key"
    private const val KEY_NET = "network_shortcut_key"
    private const val KEY_SPEED = "mouse_speed"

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

    private val _actions = MutableSharedFlow<MouseActionEvent>(extraBufferCapacity = 32)
    val actions: SharedFlow<MouseActionEvent> = _actions.asSharedFlow()

    fun setServiceRunning(running: Boolean) {
        _isServiceRunning.value = running
        if (!running) {
            _isGlobalMouseActive.value = false
            syncCombinedActive()
        }
    }

    fun setGlobalMouseActive(active: Boolean) {
        _isGlobalMouseActive.value = active
        if (active) _isInAppMouseActive.value = false
        syncCombinedActive()
    }

    fun setInAppMouseActive(active: Boolean) {
        _isInAppMouseActive.value = active
        syncCombinedActive()
    }

    fun setCapturingKey(capturing: Boolean) {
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
    }

    fun dispatch(action: MouseActionEvent) {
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
