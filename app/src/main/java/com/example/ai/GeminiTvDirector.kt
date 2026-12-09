package com.example.ai

import android.content.Context
import android.util.Log
import com.example.data.local.DailyScheduleEntity
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "GeminiTvDirector"
private const val PRIMARY_TIMEOUT_MS = 22_000L
private const val FALLBACK_TIMEOUT_MS = 30_000L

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
    val boostRam: Boolean? = null,
    val sleepTimerMinutes: Int? = null,
    val toggleMouse: Boolean? = null,
    val screensaverCategoriesCsv: String? = null,
    val dailySchedules: List<DailyScheduleEntity> = emptyList(),
    val appliedSummary: List<String> = emptyList(),
    val engineSource: String = "AI"
)

class GeminiTvDirector(private val context: Context) {

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(25, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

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
                values = listOf("aurora", "desert", "cinema", "arch", "ocean"),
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
            "boostRam" to Schema.boolean(
                description = "Optional flag to run RAM Boost cleaner on TV.",
                nullable = true
            ),
            "sleepTimerMinutes" to Schema.integer(
                description = "Optional sleep timer duration in minutes (0 to cancel).",
                nullable = true
            ),
            "toggleMouse" to Schema.boolean(
                description = "Optional flag to toggle virtual mouse cursor.",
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
                        "wallpaperKey" to Schema.enumeration(values = listOf("aurora", "desert", "cinema", "arch", "ocean")),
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
            "boostRam",
            "sleepTimerMinutes",
            "toggleMouse",
            "enabledWidgets",
            "orderedWidgets",
            "noteTitle",
            "noteBody",
            "dailySchedules"
        )
    )

    private val systemPromptText = """
        You are the AI TV Director inside "Ofoq TV" (أفق TV), a modern smart TV OS and offline phone remote.
        You handle three unified user capabilities:
        1. Customize the TV home screen layout, visible widgets, order, wallpapers (aurora, desert, cinema, arch, ocean), accents (sapphire, gold, emerald, crimson), and custom notes/Azkar.
        2. Suggest smart daily TV schedules (morning, afternoon, family evening, cinema night) with time-appropriate scenes and widgets.
        3. Directly control TV settings and actions: volume (0-100), mute, ambient mode, language (ar/en), prayer city, RAM boost, sleep timer, virtual mouse, or launching installed apps.

        Widget IDs: PRAYER, CLOCK_WEATHER, APPS, DEVICE, AZKAR_NOTES, MEDIA.
        Always reply in the same language as the user's message (Arabic by default if Arabic).
        Only populate optional action fields that the user asked for or that directly fulfill their request.
        Return ONLY valid JSON with fields: reply (string), appliedSummary (array of strings), and optional fields:
        sceneName, wallpaperKey, accentKey, languageCode, cityKey, ambientMode, volumePercent, mute, launchAppQuery, boostRam, sleepTimerMinutes, toggleMouse, enabledWidgets, orderedWidgets, noteTitle, noteBody, dailySchedules.
    """.trimIndent()

    private val systemPrompt = content { text(systemPromptText) }

    fun isFirebaseAvailable(): Boolean {
        return runCatching { FirebaseApp.getApps(context).isNotEmpty() }.getOrDefault(false)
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

    /**
     * Hybrid 3-Tier AI Execution:
     * 1. User-supplied personal free Gemini API key (works on GitHub-built Release APKs without Firebase).
     * 2. Firebase AI Logic (works automatically when built inside AI Studio with google-services.json).
     * 3. Instant Offline Arabic/English Smart Command Engine (always works with zero internet & zero keys).
     */
    suspend fun processPrompt(
        userPrompt: String,
        tvContextSummary: String,
        userApiKey: String = "",
        defaultArabic: Boolean = true
    ): AiTvDirective {
        val fullPrompt = """
            Current TV State:
            $tvContextSummary

            User Request:
            $userPrompt
        """.trimIndent()

        // Tier 1: If user explicitly entered their personal Gemini API key (e.g. on GitHub-built APKs)
        val trimmedKey = userApiKey.trim()
        if (trimmedKey.isNotEmpty()) {
            try {
                return callPersonalGeminiRest(trimmedKey, fullPrompt)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Personal Gemini REST key call failed; checking Firebase / Offline engine", e)
                // If offline parser understands the command, execute seamlessly instead of failing!
                OfflineTvIntentParser.parse(userPrompt, defaultArabic)?.let { return it }
                val isAr = userPrompt.any { it in '\u0600'..'\u06FF' } || defaultArabic
                val detail = e.localizedMessage?.take(120) ?: "Error"
                error(
                    if (isAr) "تعذر الاتصال بمفتاح Gemini الشخصي ($detail). تأكد من صحة المفتاح والإنترنت."
                    else "Personal Gemini key call failed ($detail). Verify your key and internet."
                )
            }
        }

        // Tier 2: Firebase AI Logic (only if FirebaseApp is initialized with google-services.json)
        if (isFirebaseAvailable()) {
            try {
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
                if (rawJson.isNotBlank()) {
                    return parseDirective(JSONObject(extractJsonObject(rawJson)), engineSource = "FIREBASE_AI")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Firebase AI unavailable; falling back to Offline Smart Engine", e)
            }
        }

        // Tier 3: Instant Zero-Internet Smart Arabic/English Command Engine
        OfflineTvIntentParser.parse(userPrompt, defaultArabic)?.let { return it }

        // Helpful guidance when user asks an open-ended question without cloud key
        val isAr = userPrompt.any { it in '\u0600'..'\u06FF' } || defaultArabic
        return AiTvDirective(
            reply = if (isAr) {
                "أنا أعمل حالياً بالوضع المحلي بدون إنترنت. جرّب أوامر مثل:\n• «اخفض الصوت إلى 35%»\n• «جهّز وضع المساء الهادئ باللون الذهبي»\n• «افتح يوتيوب» أو «تسريع الرام» أو «مؤقت نوم 30 دقيقة»\n• «اقترح جدول يومي للعائلة»\nوللمحادثة الحرة بالذكاء الاصطناعي، يمكنك لصق مفتاح Gemini المجاني من Google AI Studio في الخانة بالأعلى."
            } else {
                "Running in Offline Smart Mode. Try commands like:\n• \"Lower volume to 35%\"\n• \"Calm evening gold theme\"\n• \"Open YouTube\", \"Boost RAM\", or \"Sleep timer 30\"\n• \"Create a daily family schedule\"\nFor open-ended AI chat, paste your free Google AI Studio Gemini API key above."
            },
            engineSource = "OFFLINE_HELP"
        )
    }

    private suspend fun callPersonalGeminiRest(apiKey: String, fullPrompt: String): AiTvDirective =
        withContext(Dispatchers.IO) {
            val modelsToTry = listOf("gemini-3.5-flash-lite", "gemini-2.5-flash")
            var lastError: Exception? = null

            for (modelId in modelsToTry) {
                try {
                    val url = "https://generativelanguage.googleapis.com/v1beta/models/$modelId:generateContent?key=$apiKey"
                    val reqJson = JSONObject().apply {
                        put(
                            "system_instruction",
                            JSONObject().put(
                                "parts",
                                JSONArray().put(JSONObject().put("text", systemPromptText))
                            )
                        )
                        put(
                            "contents",
                            JSONArray().put(
                                JSONObject().put(
                                    "parts",
                                    JSONArray().put(JSONObject().put("text", fullPrompt))
                                )
                            )
                        )
                        put(
                            "generationConfig",
                            JSONObject().apply {
                                put("responseMimeType", "application/json")
                                put("temperature", 0.4)
                                put("maxOutputTokens", 2048)
                            }
                        )
                    }

                    val request = Request.Builder()
                        .url(url)
                        .post(reqJson.toString().toRequestBody("application/json; charset=utf-8".toMediaType()))
                        .build()

                    httpClient.newCall(request).execute().use { response ->
                        val bodyText = response.body?.string().orEmpty()
                        if (!response.isSuccessful) {
                            if (response.code == 404 && modelId != modelsToTry.last()) {
                                // Model not enabled for this key; try next model
                                throw IllegalStateException("HTTP 404 for $modelId")
                            }
                            val errMsg = runCatching {
                                JSONObject(bodyText).optJSONObject("error")?.optString("message")
                            }.getOrNull() ?: "HTTP ${response.code}"
                            error(errMsg)
                        }

                        val root = JSONObject(bodyText)
                        val text = root.optJSONArray("candidates")
                            ?.optJSONObject(0)
                            ?.optJSONObject("content")
                            ?.optJSONArray("parts")
                            ?.optJSONObject(0)
                            ?.optString("text", "")
                            .orEmpty()

                        if (text.isBlank()) error("Empty Gemini response")
                        return@withContext parseDirective(
                            JSONObject(extractJsonObject(text)),
                            engineSource = "GEMINI_KEY"
                        )
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    lastError = e
                    if (e.message?.contains("404") == true && modelId != modelsToTry.last()) {
                        continue
                    }
                    throw e
                }
            }
            throw (lastError ?: IllegalStateException("Gemini REST request failed"))
        }

    private fun extractJsonObject(raw: String): String {
        val trimmed = raw.trim()
            .removePrefix("```json")
            .removePrefix("```")
            .removeSuffix("```")
            .trim()
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        return if (start >= 0 && end > start) trimmed.substring(start, end + 1) else trimmed
    }

    private fun parseDirective(json: JSONObject, engineSource: String): AiTvDirective {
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
            boostRam = if (json.has("boostRam") && !json.isNull("boostRam")) json.optBoolean("boostRam") else null,
            sleepTimerMinutes = if (json.has("sleepTimerMinutes") && !json.isNull("sleepTimerMinutes")) json.optInt("sleepTimerMinutes") else null,
            toggleMouse = if (json.has("toggleMouse") && !json.isNull("toggleMouse")) json.optBoolean("toggleMouse") else null,
            enabledWidgets = optStringList("enabledWidgets"),
            orderedWidgets = optStringList("orderedWidgets"),
            noteTitle = optNullableString("noteTitle"),
            noteBody = optNullableString("noteBody"),
            dailySchedules = schedules,
            appliedSummary = optStringList("appliedSummary") ?: emptyList(),
            engineSource = engineSource
        )
    }
}
