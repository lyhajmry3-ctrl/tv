package com.example.service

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
    private val _isServiceRunning = MutableStateFlow(false)
    val isServiceRunning: StateFlow<Boolean> = _isServiceRunning.asStateFlow()

    private val _isMouseActive = MutableStateFlow(false)
    val isMouseActive: StateFlow<Boolean> = _isMouseActive.asStateFlow()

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
        if (!running) _isMouseActive.value = false
    }

    fun setMouseActive(active: Boolean) {
        _isMouseActive.value = active
    }

    fun updateSettings(mouseKey: Int, networkKey: Int, speed: Int) {
        _mouseToggleKeyCode.value = mouseKey
        _networkShortcutKeyCode.value = networkKey
        _mouseSpeed.value = speed.coerceIn(1, 5)
    }

    fun dispatch(action: MouseActionEvent) {
        _actions.tryEmit(action)
    }

    fun keyCodeDisplayName(keyCode: Int): String {
        if (keyCode <= 0) return "—"
        return KeyEvent.keyCodeToString(keyCode).removePrefix("KEYCODE_")
    }
}
