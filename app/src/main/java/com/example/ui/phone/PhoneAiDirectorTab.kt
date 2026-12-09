package com.example.ui.phone

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.OfoqIcons
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.ui.components.GlassCard
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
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
    onSendPrompt: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var inputText by remember { mutableStateOf("") }

    val quickPrompts = if (strings.isArabic) {
        listOf(
            "جهّز وضع المساء الهادئ باللون الذهبي وأظهر أوقات الصلاة والأذكار فقط",
            "اقترح جدولاً يومياً ذكياً للعائلة من الصباح حتى الليل",
            "اخفض الصوت إلى 35% وأضف ملاحظة: وقت العشاء الساعة 8 مساءً",
            "أظهر جميع البطاقات واختر خلفية الصحراء الليلية"
        )
    } else {
        listOf(
            "Set calm evening gold theme and show Prayer & Notes only",
            "Create a smart daily family TV schedule from morning to night",
            "Lower volume to 35% and pin note: Dinner at 8 PM",
            "Show all widgets with the starlit desert wallpaper"
        )
    }

    Column(
        modifier = Modifier.fillMaxSize(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        GlassCard(modifier = Modifier.fillMaxWidth(), contentPadding = 14.dp) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = OfoqIcons.Sparkle,
                    contentDescription = null,
                    tint = AccentAmber,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text(strings.aiDirectorTitle, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    Text(strings.aiDirectorSubtitle, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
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
                        modifier = Modifier.fillMaxWidth().padding(vertical = 28.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = if (strings.isArabic) {
                                "جرّب أن تطلب تعديل شكل الشاشة، إنشاء جدول يومي، أو التحكم بصوت ولغة التلفاز مباشرة."
                            } else {
                                "Try asking to redesign your TV layout, create a daily schedule, or control volume & apps."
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
