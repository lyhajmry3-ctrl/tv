package com.example.ui.phone

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.StatusError
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiUiState

@Composable
fun PhoneAiDirectorTab(
    aiState: AiUiState,
    messages: List<AiChatMessage>,
    userGeminiApiKey: String,
    isFirebaseAiAvailable: Boolean,
    onSendPrompt: (String) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var inputText by remember { mutableStateOf("") }
    var showKeyPanel by remember { mutableStateOf(false) }
    var keyDraft by remember(userGeminiApiKey) { mutableStateOf(userGeminiApiKey) }

    val quickPrompts = if (strings.isArabic) {
        listOf(
            "جهّز وضع المساء الهادئ باللون الذهبي وأظهر أوقات الصلاة والأذكار فقط",
            "اقترح جدولاً يومياً ذكياً للعائلة من الصباح حتى الليل",
            "اخفض الصوت إلى 35% وأضف ملاحظة: وقت العشاء الساعة 8 مساءً",
            "تسريع الرام ومؤقت نوم 30 دقيقة",
            "أظهر جميع البطاقات واختر خلفية الصحراء الليلية"
        )
    } else {
        listOf(
            "Set calm evening gold theme and show Prayer & Notes only",
            "Create a smart daily family TV schedule from morning to night",
            "Lower volume to 35% and pin note: Dinner at 8 PM",
            "Boost RAM and set sleep timer 30 min",
            "Show all widgets with the starlit desert wallpaper"
        )
    }

    val engineStatusText = when {
        userGeminiApiKey.isNotBlank() ->
            if (strings.isArabic) "✓ مفتاح Gemini الشخصي نشط + المحرك المحلي"
            else "✓ Personal Gemini Key active + Offline Engine"
        isFirebaseAiAvailable ->
            if (strings.isArabic) "✓ محرك Firebase AI نشط + المحرك المحلي"
            else "✓ Firebase AI active + Offline Engine"
        else ->
            if (strings.isArabic) "⚡ المحرك الذكي بدون إنترنت نشط (أضف مفتاح Gemini مجاني للمحادثة الحرة)"
            else "⚡ Offline Smart Engine active (add free Gemini key for open chat)"
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = OfoqIcons.Sparkle,
                            contentDescription = null,
                            tint = AccentAmber,
                            modifier = Modifier.size(26.dp)
                        )
                        Column {
                            Text(strings.aiDirectorTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(
                                text = engineStatusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (userGeminiApiKey.isNotBlank() || isFirebaseAiAvailable) StatusOnline else AccentEmerald
                            )
                        }
                    }
                    TextButton(
                        onClick = { showKeyPanel = !showKeyPanel },
                        modifier = Modifier.testTag("toggle_gemini_key_panel_btn")
                    ) {
                        Text(
                            text = if (strings.isArabic) {
                                if (showKeyPanel) "إخفاء" else "مفتاح Gemini"
                            } else {
                                if (showKeyPanel) "Hide" else "Gemini Key"
                            },
                            color = AccentAmber
                        )
                    }
                }

                AnimatedVisibility(visible = showKeyPanel) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = if (strings.isArabic) {
                                "يعمل التحكم الذكي فوراً بدون إنترنت وبدون مفتاح. إذا أردت محادثة حرة عبر Gemini في نسخة GitHub، الصق مفتاحك المجاني من aistudio.google.com هنا (يُحفظ على هاتفك فقط):"
                            } else {
                                "Offline smart commands work immediately with zero setup. For open-ended Gemini chat in GitHub builds, paste your free Google AI Studio key here (saved locally on phone):"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        OutlinedTextField(
                            value = keyDraft,
                            onValueChange = { keyDraft = it },
                            placeholder = { Text("AIzaSy...") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation(),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().testTag("user_gemini_api_key_input")
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    onSaveGeminiApiKey(keyDraft)
                                    showKeyPanel = false
                                },
                                modifier = Modifier.weight(1f).testTag("save_gemini_api_key_btn")
                            ) {
                                Text(if (strings.isArabic) "حفظ المفتاح" else "Save Key")
                            }
                            if (userGeminiApiKey.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        keyDraft = ""
                                        onSaveGeminiApiKey("")
                                    }
                                ) {
                                    Text(if (strings.isArabic) "مسح" else "Clear")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick Suggestion Chips
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(quickPrompts) { prompt ->
                SuggestionChip(
                    onClick = { if (aiState !is AiUiState.Loading) onSendPrompt(prompt) },
                    label = { Text(prompt, maxLines = 1) }
                )
            }
        }

        // Chat Feed
        LazyColumn(
            modifier = Modifier.weight(1f).fillMaxWidth(),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            contentPadding = PaddingValues(vertical = 4.dp)
        ) {
            if (messages.isEmpty()) {
                item {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (strings.isArabic) {
                                "جرّب أن تطلب تعديل شكل الشاشة، تسريع الرام، مؤقت النوم، إنشاء جدول يومي، أو التحكم بصوت وتطبيقات التلفاز مباشرة (يعمل حتى بدون إنترنت!)."
                            } else {
                                "Try asking to redesign your TV layout, boost RAM, set a sleep timer, create a daily schedule, or control volume & apps (works even offline!)."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = TextSecondary
                        )
                    }
                }
            }

            items(messages, key = { it.id }) { msg ->
                val alignment = if (msg.isUser) Alignment.CenterEnd else Alignment.CenterStart
                val bubbleColor = when {
                    msg.isError -> StatusError.copy(alpha = 0.2f)
                    msg.isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    else -> Color.White.copy(alpha = 0.08f)
                }

                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = alignment) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = bubbleColor,
                        border = androidx.compose.foundation.BorderStroke(
                            1.dp,
                            when {
                                msg.isError -> StatusError.copy(alpha = 0.6f)
                                msg.isUser -> MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
                                else -> Color.White.copy(alpha = 0.14f)
                            }
                        ),
                        modifier = Modifier.fillMaxWidth(0.9f)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = msg.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White
                            )
                            if (msg.appliedSummary.isNotEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(ObsidianBg.copy(alpha = 0.5f), RoundedCornerShape(12.dp))
                                        .padding(10.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = strings.aiAppliedActions,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = StatusOnline
                                    )
                                    msg.appliedSummary.forEach { bullet ->
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Icon(
                                                OfoqIcons.CheckCircle,
                                                contentDescription = null,
                                                tint = StatusOnline,
                                                modifier = Modifier.size(14.dp)
                                            )
                                            Text(
                                                text = bullet,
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
            }

            if (aiState is AiUiState.Loading) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text(strings.aiThinking, style = MaterialTheme.typography.bodyMedium, color = AccentAmber)
                    }
                }
            }
        }

        // Input Composer
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            OutlinedTextField(
                value = inputText,
                onValueChange = { inputText = it },
                placeholder = { Text(strings.aiInputHint) },
                maxLines = 3,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier.weight(1f).testTag("ai_prompt_input")
            )
            Button(
                enabled = inputText.isNotBlank() && aiState !is AiUiState.Loading,
                onClick = {
                    val text = inputText
                    inputText = ""
                    onSendPrompt(text)
                },
                modifier = Modifier.height(54.dp).testTag("ai_send_button")
            ) {
                Icon(OfoqIcons.Send, contentDescription = strings.send)
            }
        }
    }
}
