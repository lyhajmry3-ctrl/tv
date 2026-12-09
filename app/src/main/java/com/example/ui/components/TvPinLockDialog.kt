package com.example.ui.components

import android.view.KeyEvent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextSecondary

@Composable
fun TvPinLockDialog(
    title: String,
    subtitle: String,
    expectedPin: String?, // null means "Set New PIN" mode
    onPinConfirmed: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val strings = LocalAppStrings.current
    var entered by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val firstDigitFocus = remember { FocusRequester() }

    fun pushDigit(d: String) {
        errorMsg = null
        if (entered.length < 4) {
            val next = entered + d
            entered = next
            if (next.length == 4) {
                if (expectedPin == null) {
                    onPinConfirmed(next)
                } else if (next == expectedPin) {
                    onPinConfirmed(next)
                } else {
                    errorMsg = if (strings.isArabic) "الرقم السري غير صحيح، حاول مرة أخرى" else "Wrong PIN, please try again"
                    entered = ""
                }
            }
        }
    }

    fun backspace() {
        errorMsg = null
        if (entered.isNotEmpty()) entered = entered.dropLast(1)
    }

    LaunchedEffect(Unit) {
        runCatching { firstDigitFocus.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg.copy(alpha = 0.88f))
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    val code = ev.nativeKeyEvent.keyCode
                    when (code) {
                        in KeyEvent.KEYCODE_0..KeyEvent.KEYCODE_9 -> {
                            pushDigit((code - KeyEvent.KEYCODE_0).toString())
                            true
                        }
                        in KeyEvent.KEYCODE_NUMPAD_0..KeyEvent.KEYCODE_NUMPAD_9 -> {
                            pushDigit((code - KeyEvent.KEYCODE_NUMPAD_0).toString())
                            true
                        }
                        KeyEvent.KEYCODE_DEL -> {
                            backspace()
                            true
                        }
                        KeyEvent.KEYCODE_BACK -> {
                            onDismiss()
                            true
                        }
                        else -> false
                    }
                } else false
            }
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        GlassCard(
            modifier = Modifier.widthIn(max = 420.dp).fillMaxWidth().testTag("tv_pin_dialog"),
            isHighlighted = true,
            contentPadding = 22.dp
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(OfoqIcons.Lock, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(34.dp))
                Text(title, style = MaterialTheme.typography.headlineSmall, color = Color.White)
                Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)

                // 4 PIN Dots
                Row(
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.padding(vertical = 8.dp)
                ) {
                    for (i in 0 until 4) {
                        val filled = i < entered.length
                        Box(
                            modifier = Modifier
                                .size(20.dp)
                                .clip(CircleShape)
                                .background(if (filled) AccentAmber else Color.White.copy(alpha = 0.16f))
                        )
                    }
                }

                if (errorMsg != null) {
                    Text(errorMsg!!, style = MaterialTheme.typography.labelLarge, color = StatusError)
                }

                // Remote-friendly 3x4 Numeric Keypad
                val rows = listOf(
                    listOf("1", "2", "3"),
                    listOf("4", "5", "6"),
                    listOf("7", "8", "9"),
                    listOf("⌫", "0", "✕")
                )
                rows.forEachIndexed { rIdx, row ->
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        row.forEachIndexed { cIdx, key ->
                            val isFirst = rIdx == 0 && cIdx == 0
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = Color.White.copy(alpha = 0.10f),
                                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f)),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(54.dp)
                                    .then(if (isFirst) Modifier.focusRequester(firstDigitFocus) else Modifier)
                                    .tvFocusFrame(
                                        label = key,
                                        shape = RoundedCornerShape(14.dp),
                                        onClick = {
                                            when (key) {
                                                "⌫" -> backspace()
                                                "✕" -> onDismiss()
                                                else -> pushDigit(key)
                                            }
                                        }
                                    )
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = key,
                                        fontFamily = SpaceGroteskFontFamily,
                                        fontSize = 22.sp,
                                        fontWeight = FontWeight.Bold,
                                        color = if (key == "✕") StatusError else Color.White
                                    )
                                }
                            }
                        }
                    }
                }

                Spacer(Modifier.height(4.dp))
                OutlinedButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusFrame(label = if (strings.isArabic) "إلغاء" else "Cancel", shape = RoundedCornerShape(24.dp))
                ) {
                    Text(if (strings.isArabic) "إلغاء" else "Cancel")
                }
            }
        }
    }
}
