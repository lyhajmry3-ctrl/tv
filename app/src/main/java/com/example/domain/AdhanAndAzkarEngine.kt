package com.example.domain

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioTrack
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.util.Calendar
import java.util.Locale
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin

private const val TAG = "AdhanAndAzkarEngine"

enum class PrayerAlertKind {
    PRE_ADHAN,
    ADHAN,
    AZKAR
}

enum class AzkarPeriod {
    MORNING,
    EVENING,
    GENERAL
}

data class ActivePrayerAlert(
    val kind: PrayerAlertKind,
    val prayerId: String,
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val duaaAr: String = "",
    val duaaEn: String = "",
    val remainingMinutes: Int = 0,
    val triggeredAtMs: Long = System.currentTimeMillis()
)

data class AzkarItem(
    val titleAr: String,
    val textAr: String,
    val repeatHintAr: String,
    val textEn: String
)

object IslamicContentCatalog {

    const val ADHAN_DUAA_AR =
        "اللَّهُمَّ رَبَّ هَذِهِ الدَّعْوَةِ التَّامَّةِ، وَالصَّلَاةِ الْقَائِمَةِ، آتِ مُحَمَّداً الْوَسِيلَةَ وَالْفَضِيلَةَ، وَابْعَثْهُ مَقَاماً مَحْمُوداً الَّذِي وَعَدْتَهُ."

    const val ADHAN_DUAA_EN =
        "O Allah, Lord of this perfect call and established prayer, grant Muhammad Al-Wasilah and Al-Fadilah, and raise him to the praised station You promised him."

    val morningAzkar = listOf(
        AzkarItem(
            titleAr = "ذكر الاستفتاح الصباحي",
            textAr = "أَصْبَحْنَا وَأَصْبَحَ الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.",
            repeatHintAr = "مرة واحدة",
            textEn = "We have entered a new morning and with it all dominion belongs to Allah."
        ),
        AzkarItem(
            titleAr = "سيد الاستغفار",
            textAr = "اللَّهُمَّ أَنْتَ رَبِّي لَا إِلَهَ إِلَّا أَنْتَ، خَلَقْتَنِي وَأَنَا عَبْدُكَ، وَأَنَا عَلَى عَهْدِكَ وَوَعْدِكَ مَا اسْتَطَعْتُ، أَعُوذُ بِكَ مِنْ شَرِّ مَا صَنَعْتُ، أَبُوءُ لَكَ بِنِعْمَتِكَ عَلَيَّ وَأَبُوءُ بِذَنْبِي فَاغْفِرْ لِي.",
            repeatHintAr = "مرة واحدة",
            textEn = "O Allah, You are my Lord, none has the right to be worshipped except You."
        ),
        AzkarItem(
            titleAr = "دعاء العافية والحفظ",
            textAr = "بِسْمِ اللَّهِ الَّذِي لَا يَضُرُّ مَعَ اسْمِهِ شَيْءٌ فِي الْأَرْضِ وَلَا فِي السَّمَاءِ وَهُوَ السَّمِيعُ الْعَلِيمُ.",
            repeatHintAr = "٣ مرات",
            textEn = "In the name of Allah, with whose name nothing on earth or in heaven can harm."
        ),
        AzkarItem(
            titleAr = "الرضا والتوكل",
            textAr = "رَضِيتُ بِاللَّهِ رَبّاً، وَبِالْإِسْلَامِ دِيناً، وَبِمُحَمَّدٍ صَلَّى اللَّهُ عَلَيْهِ وَسَلَّمَ نَبِيّاً وَرَسُولاً.",
            repeatHintAr = "٣ مرات",
            textEn = "I am pleased with Allah as my Lord, Islam as my religion, and Muhammad as my Prophet."
        ),
        AzkarItem(
            titleAr = "تسبيح الصباح",
            textAr = "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ عَدَدَ خَلْقِهِ، وَرِضَا نَفْسِهِ، وَزِنَةَ عَرْشِهِ، وَمِدَادَ كَلِمَاتِهِ.",
            repeatHintAr = "٣ مرات",
            textEn = "Glory and praise be to Allah as many times as the number of His creation."
        )
    )

    val eveningAzkar = listOf(
        AzkarItem(
            titleAr = "ذكر الاستفتاح المسائي",
            textAr = "أَمْسَيْنَا وَأَمْسَى الْمُلْكُ لِلَّهِ، وَالْحَمْدُ لِلَّهِ، لَا إِلَهَ إِلَّا اللَّهُ وَحْدَهُ لَا شَرِيكَ لَهُ، لَهُ الْمُلْكُ وَلَهُ الْحَمْدُ وَهُوَ عَلَى كُلِّ شَيْءٍ قَدِيرٌ.",
            repeatHintAr = "مرة واحدة",
            textEn = "We have reached the evening and at this very time all sovereignty belongs to Allah."
        ),
        AzkarItem(
            titleAr = "التحصين المسائي",
            textAr = "أَعُوذُ بِكَلِمَاتِ اللَّهِ التَّامَّاتِ مِنْ شَرِّ مَا خَلَقَ.",
            repeatHintAr = "٣ مرات",
            textEn = "I seek refuge in the perfect words of Allah from the evil of what He has created."
        ),
        AzkarItem(
            titleAr = "دعاء السكينة والعافية",
            textAr = "اللَّهُمَّ بِكَ أَمْسَيْنَا وَبِكَ أَصْبَحْنَا، وَبِكَ نَحْيَا وَبِكَ نَمُوتُ وَإِلَيْكَ الْمَصِيرُ.",
            repeatHintAr = "مرة واحدة",
            textEn = "O Allah, by You we enter the evening and by You we enter the morning."
        ),
        AzkarItem(
            titleAr = "حسبي الله",
            textAr = "حَسْبِيَ اللَّهُ لَا إِلَهَ إِلَّا هُوَ عَلَيْهِ تَوَكَّلْتُ وَهُوَ رَبُّ الْعَرْشِ الْعَظِيمِ.",
            repeatHintAr = "٧ مرات",
            textEn = "Allah is sufficient for me. There is none worthy of worship but Him; in Him I trust."
        ),
        AzkarItem(
            titleAr = "الصلاة على النبي ﷺ",
            textAr = "اللَّهُمَّ صَلِّ وَسَلِّمْ وَبَارِكْ عَلَى نَبِيِّنَا مُحَمَّدٍ وَعَلَى آلِهِ وَصَحْبِهِ أَجْمَعِينَ.",
            repeatHintAr = "١٠ مرات",
            textEn = "O Allah, send peace and blessings upon our Prophet Muhammad and his family."
        )
    )

    val generalAzkar = listOf(
        AzkarItem(
            titleAr = "الباقيات الصالحات",
            textAr = "سُبْحَانَ اللَّهِ، وَالْحَمْدُ لِلَّهِ، وَلَا إِلَهَ إِلَّا اللَّهُ، وَاللَّهُ أَكْبَرُ، وَلَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ.",
            repeatHintAr = "ذكر عام",
            textEn = "Glory be to Allah, all praise is for Allah, there is no deity but Allah, and Allah is the Greatest."
        ),
        AzkarItem(
            titleAr = "الاستغفار",
            textAr = "أَسْتَغْفِرُ اللَّهَ الْعَظِيمَ الَّذِي لَا إِلَهَ إِلَّا هُوَ الْحَيُّ الْقَيُّومُ وَأَتُوبُ إِلَيْهِ.",
            repeatHintAr = "ذكر عام",
            textEn = "I seek forgiveness from Allah the Almighty, the Ever-Living, the Sustainer, and I repent to Him."
        ),
        AzkarItem(
            titleAr = "ذكر الطمأنينة",
            textAr = "لَا إِلَهَ إِلَّا أَنْتَ سُبْحَانَكَ إِنِّي كُنْتُ مِنَ الظَّالِمِينَ.",
            repeatHintAr = "ذكر عام",
            textEn = "There is no deity except You; exalted are You. Indeed, I have been of the wrongdoers."
        )
    )

    fun resolveAzkarPeriod(schedule: PrayerSchedule, nowMillis: Long): AzkarPeriod {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val fajrMin = schedule.entries.firstOrNull { it.id == "fajr" }?.minutesFromMidnight ?: 300
        val asrMin = schedule.entries.firstOrNull { it.id == "asr" }?.minutesFromMidnight ?: 930
        val maghribMin = schedule.entries.firstOrNull { it.id == "maghrib" }?.minutesFromMidnight ?: 1080
        val morningEnd = maxOf(fajrMin + 240, 10 * 60 + 30) // until ~10:30 AM

        return when {
            nowMin in fajrMin..morningEnd -> AzkarPeriod.MORNING
            nowMin in asrMin..(maghribMin + 30) -> AzkarPeriod.EVENING
            else -> AzkarPeriod.GENERAL
        }
    }

    fun azkarForPeriod(period: AzkarPeriod): List<AzkarItem> = when (period) {
        AzkarPeriod.MORNING -> morningAzkar
        AzkarPeriod.EVENING -> eveningAzkar
        AzkarPeriod.GENERAL -> generalAzkar
    }

    fun isNightDimWindowActive(
        nowMillis: Long,
        startHour: Int,
        endHour: Int
    ): Boolean {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val hour = cal.get(Calendar.HOUR_OF_DAY)
        val s = startHour.coerceIn(0, 23)
        val e = endHour.coerceIn(0, 23)
        return if (s == e) {
            false
        } else if (s > e) {
            // Spans midnight (e.g. 22:00 -> 05:00)
            hour >= s || hour < e
        } else {
            hour in s until e
        }
    }

    fun nightDimAlphaForStrength(strength: Int): Float = when (strength.coerceIn(1, 3)) {
        1 -> 0.22f
        2 -> 0.38f
        else -> 0.54f
    }
}

/**
 * Zero-bloat (~0 KB APK size) spiritual audio engine for Ofoq TV.
 * - Synthesizes warm harmonic bell chimes via PCM AudioTrack (no MP3 assets required).
 * - Uses Android's built-in Arabic TextToSpeech for Pre-Adhan reminders, Adhan call + Duaa,
 *   and Morning/Evening Azkar recitation.
 * - Automatically manages transient Audio Focus ("وضع الخشوع") to pause/duck TV media during Adhan.
 */
class AdhanAudioPlayer(private val context: Context) {

    private val audioManager = context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private var tts: TextToSpeech? = null
    @Volatile
    private var ttsReady = false
    private var pendingSpeech: String? = null
    private var activeJob: Job? = null
    private var focusRequest: AudioFocusRequest? = null
    private var hasAudioFocus = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    init {
        initTts()
    }

    private fun initTts() {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val engine = tts ?: return@TextToSpeech
                    val arLocale = Locale("ar")
                    val res = engine.setLanguage(arLocale)
                    if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
                        Log.w(TAG, "Arabic TTS language data unavailable; falling back to default locale.")
                    }
                    engine.setSpeechRate(0.88f)
                    engine.setPitch(0.96f)
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                            abandonAudioFocus()
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                            abandonAudioFocus()
                        }
                    })
                    ttsReady = true
                    pendingSpeech?.let { queued ->
                        pendingSpeech = null
                        speakNow(queued)
                    }
                } else {
                    Log.w(TAG, "TextToSpeech init failed with status=$status")
                }
            }
        }.onFailure {
            Log.w(TAG, "Failed to initialize TextToSpeech", it)
        }
    }

    fun playPreAdhanReminder(
        prayerNameAr: String,
        minutesBefore: Int,
        duckMediaAudio: Boolean
    ) {
        val speech = "اقترب موعد صلاة $prayerNameAr، بعد $minutesBefore دقائق. حيّ على الاستعداد للصلاة."
        playChimeThenSpeak(
            chimeNotesHz = doubleArrayOf(523.25, 659.25, 783.99), // Warm C5-E5-G5 gentle reminder
            noteDurationMs = 420,
            speechText = speech,
            duckMediaAudio = duckMediaAudio
        )
    }

    fun playAdhanAnnouncement(
        prayerNameAr: String,
        includeDuaaAfterAdhan: Boolean,
        duckMediaAudio: Boolean
    ) {
        val baseCall = "الله أكبر، الله أكبر. أشهد أن لا إله إلا الله، وأشهد أن محمداً رسول الله. " +
            "حان الآن موعد أذان $prayerNameAr. حيّ على الصلاة، حيّ على الفلاح. الله أكبر، الله أكبر، لا إله إلا الله."
        val fullSpeech = if (includeDuaaAfterAdhan) {
            "$baseCall ... ${IslamicContentCatalog.ADHAN_DUAA_AR}"
        } else {
            baseCall
        }
        playChimeThenSpeak(
            chimeNotesHz = doubleArrayOf(440.0, 554.37, 659.25, 880.0), // Resonant warm chord
            noteDurationMs = 520,
            speechText = fullSpeech,
            duckMediaAudio = duckMediaAudio
        )
    }

    fun playAzkarRecitation(
        period: AzkarPeriod,
        duckMediaAudio: Boolean
    ) {
        val header = when (period) {
            AzkarPeriod.MORNING -> "أذكار الصباح. "
            AzkarPeriod.EVENING -> "أذكار المساء. "
            AzkarPeriod.GENERAL -> "أذكار وطمأنينة. "
        }
        val items = IslamicContentCatalog.azkarForPeriod(period)
        val combined = header + items.joinToString(" ... ") { it.textAr }
        playChimeThenSpeak(
            chimeNotesHz = doubleArrayOf(523.25, 659.25),
            noteDurationMs = 360,
            speechText = combined,
            duckMediaAudio = duckMediaAudio
        )
    }

    fun stopAll() {
        activeJob?.cancel()
        activeJob = null
        pendingSpeech = null
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        abandonAudioFocus()
    }

    fun release() {
        stopAll()
        runCatching { tts?.shutdown() }
        tts = null
        ttsReady = false
        scope.cancel()
    }

    private fun playChimeThenSpeak(
        chimeNotesHz: DoubleArray,
        noteDurationMs: Int,
        speechText: String,
        duckMediaAudio: Boolean
    ) {
        stopAll()
        activeJob = scope.launch {
            if (duckMediaAudio) {
                requestTransientAudioFocus()
            }
            _isSpeaking.value = true
            playHarmonicChimeBlocking(chimeNotesHz, noteDurationMs)
            if (!isActive) return@launch
            delay(180L)
            if (!isActive) return@launch
            if (ttsReady) {
                speakNow(speechText)
            } else {
                pendingSpeech = speechText
                // Ensure audio focus doesn't stay held forever if TTS never initializes
                delay(6_000L)
                if (!ttsReady) {
                    _isSpeaking.value = false
                    abandonAudioFocus()
                }
            }
        }
    }

    private fun speakNow(text: String) {
        runCatching {
            val engine = tts ?: return
            val utteranceId = "ofoq_utt_${System.currentTimeMillis()}"
            engine.speak(text, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
        }.onFailure {
            Log.w(TAG, "TTS speak failed", it)
            _isSpeaking.value = false
            abandonAudioFocus()
        }
    }

    private fun playHarmonicChimeBlocking(notesHz: DoubleArray, noteDurationMs: Int) {
        runCatching {
            val sampleRate = 22050
            val samplesPerNote = (sampleRate * noteDurationMs) / 1000
            val totalSamples = samplesPerNote * notesHz.size
            val pcm = ShortArray(totalSamples)

            for (nIdx in notesHz.indices) {
                val freq = notesHz[nIdx]
                val offset = nIdx * samplesPerNote
                for (i in 0 until samplesPerNote) {
                    val t = i.toDouble() / sampleRate.toDouble()
                    val progress = i.toDouble() / samplesPerNote.toDouble()
                    // Smooth attack + exponential bell decay
                    val attack = (progress * 18.0).coerceAtMost(1.0)
                    val decay = exp(-4.2 * progress)
                    val fundamental = sin(2.0 * PI * freq * t)
                    val overtone = 0.28 * sin(2.0 * PI * (freq * 2.0) * t)
                    val sample = (fundamental + overtone) * attack * decay * 0.42
                    pcm[offset + i] = (sample * Short.MAX_VALUE).toInt()
                        .coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
                }
            }

            val attrs = AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_NOTIFICATION_EVENT)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()
            val format = AudioFormat.Builder()
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                .setSampleRate(sampleRate)
                .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                .build()
            val minBuf = AudioTrack.getMinBufferSize(
                sampleRate,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
            ).coerceAtLeast(pcm.size * 2)

            val track = AudioTrack(
                attrs,
                format,
                minBuf,
                AudioTrack.MODE_STATIC,
                AudioManager.AUDIO_SESSION_ID_GENERATE
            )
            try {
                track.write(pcm, 0, pcm.size)
                track.play()
                val sleepMs = (noteDurationMs.toLong() * notesHz.size) + 120L
                Thread.sleep(sleepMs)
                track.stop()
            } finally {
                track.release()
            }
        }.onFailure {
            Log.w(TAG, "Synthesized harmonic chime failed", it)
        }
    }

    private fun requestTransientAudioFocus() {
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val attrs = AudioAttributes.Builder()
                    .setUsage(AudioAttributes.USAGE_ASSISTANT)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
                val req = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                    .setAudioAttributes(attrs)
                    .setWillPauseWhenDucked(true)
                    .build()
                focusRequest = req
                am.requestAudioFocus(req)
            } else {
                @Suppress("DEPRECATION")
                am.requestAudioFocus(null, AudioManager.STREAM_MUSIC, AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
            }
            hasAudioFocus = true
        }
    }

    private fun abandonAudioFocus() {
        if (!hasAudioFocus) return
        val am = audioManager ?: return
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                focusRequest?.let { am.abandonAudioFocusRequest(it) }
                focusRequest = null
            } else {
                @Suppress("DEPRECATION")
                am.abandonAudioFocus(null)
            }
        }
        hasAudioFocus = false
    }
}
