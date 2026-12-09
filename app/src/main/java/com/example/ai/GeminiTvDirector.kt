package com.example.ai

import android.util.Log
import com.example.data.local.DailyScheduleEntity
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "GeminiTvDirector"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class AiTvDirective(
    val reply: String,
    val sceneName: String? = null,
    val wallpaperKey: String? = null,
    val accentKey: String? = null,
    val languageCode: String? = null,
    val cityKey: String? = null,
    val ambientMode: Boolean? = null,
    val volumePercent: Int? = null,
    val mute: Boolean? = null,
    val launchAppQuery: String? = null,
    val enabledWidgets: List<String>? = null,
    val orderedWidgets: List<String>? = null,
    val noteTitle: String? = null,
    val noteBody: String? = null,
    val dailySchedules: List<DailyScheduleEntity> = emptyList(),
    val appliedSummary: List<String> = emptyList()
)

class GeminiTvDirector {

    private val directiveSchema = Schema.obj(
        properties = mapOf(
            "reply" to Schema.string(
                description = "Friendly, concise explanation of the TV changes or suggestions in the user's language (Arabic or English)."
            ),
            "sceneName" to Schema.string(
                description = "Optional cinematic scene title to display on the TV top bar.",
                nullable = true
            ),
            "wallpaperKey" to Schema.enumeration(
                values = listOf("aurora", "desert", "cinema"),
                description = "Optional TV wallpaper preset."
            ),
            "accentKey" to Schema.enumeration(
                values = listOf("sapphire", "gold", "emerald", "crimson"),
                description = "Optional UI accent color theme."
            ),
            "languageCode" to Schema.enumeration(
                values = listOf("ar", "en"),
                description = "Optional interface language switch."
            ),
            "cityKey" to Schema.string(
                description = "Optional city key for prayer & weather (riyadh, makkah, madinah, damascus, amman, cairo, dubai, baghdad, istanbul, casablanca, algiers, beirut, doha, kuwait, berlin, london).",
                nullable = true
            ),
            "ambientMode" to Schema.boolean(
                description = "Optional toggle for full-screen calm ambient clock/prayer mode.",
                nullable = true
            ),
            "volumePercent" to Schema.integer(
                description = "Optional volume percentage between 0 and 100.",
                nullable = true
            ),
            "mute" to Schema.boolean(
                description = "Optional mute toggle.",
                nullable = true
            ),
            "launchAppQuery" to Schema.string(
                description = "Optional app name to launch on the TV (e.g. YouTube, Netflix, Settings).",
                nullable = true
            ),
            "enabledWidgets" to Schema.array(
                items = Schema.enumeration(
                    values = listOf("PRAYER", "CLOCK_WEATHER", "APPS", "DEVICE", "AZKAR_NOTES", "MEDIA")
                ),
                description = "Optional exact list of widgets to keep visible on the TV home screen.",
                nullable = true
            ),
            "orderedWidgets" to Schema.array(
                items = Schema.enumeration(
                    values = listOf("PRAYER", "CLOCK_WEATHER", "APPS", "DEVICE", "AZKAR_NOTES", "MEDIA")
                ),
                description = "Optional preferred display order of widgets.",
                nullable = true
            ),
            "noteTitle" to Schema.string(
                description = "Optional custom note title to pin on the TV.",
                nullable = true
            ),
            "noteBody" to Schema.string(
                description = "Optional custom note body or daily reminder/zikr text to pin on the TV.",
                nullable = true
            ),
            "dailySchedules" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "timeSlot" to Schema.string(description = "Time label e.g. 07:00 صباحاً / 07:00 AM"),
                        "sceneTitle" to Schema.string(description = "Scene name for this time slot"),
                        "description" to Schema.string(description = "Short description of recommended TV setup"),
                        "accentKey" to Schema.enumeration(values = listOf("sapphire", "gold", "emerald", "crimson")),
                        "wallpaperKey" to Schema.enumeration(values = listOf("aurora", "desert", "cinema")),
                        "widgets" to Schema.array(
                            items = Schema.enumeration(
                                values = listOf("PRAYER", "CLOCK_WEATHER", "APPS", "DEVICE", "AZKAR_NOTES", "MEDIA")
                            )
                        )
                    )
                ),
                description = "Optional array of 3-4 daily smart TV scene schedules when the user asks for a daily schedule or time-based routine.",
                nullable = true
            ),
            "appliedSummary" to Schema.array(
                items = Schema.string(),
                description = "Short bullet items (in user's language) summarizing each applied change."
            )
        ),
        optionalProperties = listOf(
            "sceneName",
            "wallpaperKey",
            "accentKey",
            "languageCode",
            "cityKey",
            "ambientMode",
            "volumePercent",
            "mute",
            "launchAppQuery",
            "enabledWidgets",
            "orderedWidgets",
            "noteTitle",
            "noteBody",
            "dailySchedules"
        )
    )

    private val systemPrompt = content {
        text(
            """
            You are the AI TV Director inside "Ofoq TV" (أفق TV), a modern smart TV OS and offline phone remote.
            You handle three unified user capabilities:
            1. Customize the TV home screen layout, visible widgets, order, wallpapers (aurora, desert, cinema), accents (sapphire, gold, emerald, crimson), and custom notes/Azkar.
            2. Suggest smart daily TV schedules (morning, afternoon, family evening, cinema night) with time-appropriate scenes and widgets.
            3. Directly control TV settings and actions: volume (0-100), mute, ambient mode, language (ar/en), prayer city, or launching installed apps.

            Widget IDs:
            - PRAYER: Prayer times & Adhan countdown
            - CLOCK_WEATHER: Digital clock, Hijri/Gregorian date, weather
            - APPS: Installed apps & favorites dock
            - DEVICE: Device status, Wi-Fi, storage, quick settings
            - AZKAR_NOTES: Daily Azkar & custom notes from phone
            - MEDIA: Shared photos and files from phone

            Always reply in the same language as the user's message (Arabic by default if Arabic).
            Only populate optional action fields that the user asked for or that directly fulfill their mood/schedule request.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = directiveSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        createModel("gemini-4-hydrogen", ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel("gemini-3.5-flash-lite", ThinkingLevel.MINIMAL)
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun processPrompt(
        userPrompt: String,
        tvContextSummary: String
    ): AiTvDirective {
        val fullPrompt = """
            Current TV State:
            $tvContextSummary

            User Request:
            $userPrompt
        """.trimIndent()

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(fullPrompt).collect { chunk ->
                val text = chunk.text
                if (!text.isNullOrEmpty()) {
                    buffer.append(text)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            error("Empty response from AI model.")
        }

        return parseDirective(JSONObject(rawJson))
    }

    private fun parseDirective(json: JSONObject): AiTvDirective {
        fun optNullableString(key: String): String? {
            if (!json.has(key) || json.isNull(key)) return null
            return json.optString(key, "").takeIf { it.isNotBlank() && it != "null" }
        }

        fun optStringList(key: String): List<String>? {
            if (!json.has(key) || json.isNull(key)) return null
            val arr = json.optJSONArray(key) ?: return null
            return (0 until arr.length()).mapNotNull { idx ->
                arr.optString(idx, "").takeIf { it.isNotBlank() }
            }
        }

        val schedules = buildList {
            val arr = json.optJSONArray("dailySchedules")
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val item = arr.optJSONObject(i) ?: continue
                    val wArr = item.optJSONArray("widgets")
                    val wCsv = buildList {
                        if (wArr != null) {
                            for (j in 0 until wArr.length()) {
                                val id = wArr.optString(j)
                                if (id.isNotBlank()) add(id)
                            }
                        }
                    }.joinToString(",").ifBlank { "PRAYER,CLOCK_WEATHER,APPS,AZKAR_NOTES" }

                    add(
                        DailyScheduleEntity(
                            timeSlot = item.optString("timeSlot", ""),
                            sceneTitle = item.optString("sceneTitle", ""),
                            description = item.optString("description", ""),
                            accentKey = item.optString("accentKey", "sapphire"),
                            wallpaperKey = item.optString("wallpaperKey", "aurora"),
                            widgetsCsv = wCsv
                        )
                    )
                }
            }
        }

        return AiTvDirective(
            reply = json.optString("reply", "تم تطبيق التغييرات."),
            sceneName = optNullableString("sceneName"),
            wallpaperKey = optNullableString("wallpaperKey"),
            accentKey = optNullableString("accentKey"),
            languageCode = optNullableString("languageCode"),
            cityKey = optNullableString("cityKey"),
            ambientMode = if (json.has("ambientMode") && !json.isNull("ambientMode")) json.optBoolean("ambientMode") else null,
            volumePercent = if (json.has("volumePercent") && !json.isNull("volumePercent")) json.optInt("volumePercent").coerceIn(0, 100) else null,
            mute = if (json.has("mute") && !json.isNull("mute")) json.optBoolean("mute") else null,
            launchAppQuery = optNullableString("launchAppQuery"),
            enabledWidgets = optStringList("enabledWidgets"),
            orderedWidgets = optStringList("orderedWidgets"),
            noteTitle = optNullableString("noteTitle"),
            noteBody = optNullableString("noteBody"),
            dailySchedules = schedules,
            appliedSummary = optStringList("appliedSummary") ?: emptyList()
        )
    }
}
