package com.example.service

import android.os.Handler
import android.os.Looper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.dp
import com.example.ui.components.LocalTvFocusController
import com.example.ui.components.TvFocusStyle
import com.example.ui.theme.AccentAmber
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Direct Phone-to-TV text input bridge for all text fields inside Ofoq TV.
 * Works immediately over LAN without requiring Accessibility permission when typing inside Ofoq TV,
 * and smoothly falls back to OfoqMouseAccessibilityService when typing inside external TV apps (YouTube, Browser, etc.).
 */
object TvRemoteInputBus {

    private data class ActiveFieldHandler(
        val fieldId: String,
        val label: String,
        val onSetText: (String) -> Unit,
        val onBackspace: () -> Unit,
        val onClear: () -> Unit,
        val onSubmit: () -> Unit
    )

    private val mainHandler = Handler(Looper.getMainLooper())

    @Volatile
    private var activeHandler: ActiveFieldHandler? = null

    private val _activeFieldLabel = MutableStateFlow("")
    val activeFieldLabel: StateFlow<String> = _activeFieldLabel.asStateFlow()

    fun registerActiveField(
        fieldId: String,
        label: String,
        onSetText: (String) -> Unit,
        onBackspace: () -> Unit,
        onClear: () -> Unit,
        onSubmit: () -> Unit
    ) {
        activeHandler = ActiveFieldHandler(
            fieldId = fieldId,
            label = label,
            onSetText = onSetText,
            onBackspace = onBackspace,
            onClear = onClear,
            onSubmit = onSubmit
        )
        _activeFieldLabel.value = label
    }

    fun unregisterActiveField(fieldId: String) {
        if (activeHandler?.fieldId == fieldId) {
            activeHandler = null
            _activeFieldLabel.value = ""
        }
    }

    fun hasActiveInternalField(): Boolean = activeHandler != null

    /**
     * Dispatches incoming remote phone keyboard input into the currently focused Ofoq TV text field.
     * Returns true if an internal Ofoq TV field consumed the event, false if external app injection should run instead.
     */
    fun dispatchToInternalField(mode: String, text: String): Boolean {
        val handler = activeHandler ?: return false
        MouseControlBus.notifyUserInteraction()
        mainHandler.post {
            val current = activeHandler ?: return@post
            when (mode.uppercase()) {
                "SET" -> current.onSetText(text)
                "BACKSPACE" -> current.onBackspace()
                "CLEAR" -> current.onClear()
                "SUBMIT" -> {
                    if (text.isNotEmpty()) {
                        current.onSetText(text)
                    }
                    current.onSubmit()
                }
            }
        }
        return true
    }
}

/**
 * Zero-shake TV text input modifier:
 * 1. Draws a crisp high-contrast static focus border WITHOUT scale() animation (eliminates TV keyboard bounce/shake).
 * 2. Registers the field with TvRemoteInputBus while focused so Phone Live Keyboard writes directly into it.
 * 3. Fires optional onFocusLost callback (used to auto-save Settings fields reliably).
 */
fun Modifier.tvRemoteTextInputTarget(
    fieldId: String,
    label: String,
    shape: Shape = RoundedCornerShape(14.dp),
    currentTextProvider: () -> String,
    onTextChanged: (String) -> Unit,
    onSubmit: () -> Unit = {},
    onFocusLost: () -> Unit = {}
): Modifier = composed {
    val controller = LocalTvFocusController.current
    var isFocused by remember { mutableStateOf(false) }

    val latestTextProvider by rememberUpdatedState(currentTextProvider)
    val latestOnTextChanged by rememberUpdatedState(onTextChanged)
    val latestOnSubmit by rememberUpdatedState(onSubmit)
    val latestOnFocusLost by rememberUpdatedState(onFocusLost)

    DisposableEffect(fieldId) {
        onDispose {
            TvRemoteInputBus.unregisterActiveField(fieldId)
        }
    }

    val focusBorderColor = when (controller.style) {
        TvFocusStyle.GLOW_ZOOM -> Color.White
        TvFocusStyle.GOLD_CRISP -> AccentAmber
        TvFocusStyle.NEON_CYAN -> Color(0xFF38BDF8)
    }

    var modifier = this.onFocusChanged { focusState ->
        val nowFocused = focusState.isFocused
        if (nowFocused && !isFocused) {
            MouseControlBus.notifyUserInteraction()
            if (label.isNotBlank()) controller.onFocusChangedLabel(label)
            if (controller.soundsEnabled) controller.onPlayFocusSound(false)
            TvRemoteInputBus.registerActiveField(
                fieldId = fieldId,
                label = label,
                onSetText = { incoming -> latestOnTextChanged(incoming) },
                onBackspace = {
                    val cur = latestTextProvider()
                    if (cur.isNotEmpty()) latestOnTextChanged(cur.dropLast(1))
                },
                onClear = { latestOnTextChanged("") },
                onSubmit = { latestOnSubmit() }
            )
        } else if (!nowFocused && isFocused) {
            TvRemoteInputBus.unregisterActiveField(fieldId)
            latestOnFocusLost()
        }
        isFocused = nowFocused
    }

    if (isFocused) {
        modifier = modifier
            .background(focusBorderColor.copy(alpha = 0.08f), shape)
            .border(2.5.dp, focusBorderColor, shape)
    }

    modifier
}
