package com.example.ai

import com.example.data.local.DailyScheduleEntity
import com.example.data.local.WidgetIds
import com.example.domain.PrayerTimeEngine

/**
 * Zero-latency, 100% offline Arabic & English Smart TV Command Engine.
 * Works on GitHub-built APKs with zero Firebase config, zero API keys, and zero internet.
 */
object OfflineTvIntentParser {

    fun parse(rawPrompt: String, defaultArabic: Boolean = true): AiTvDirective? {
        val text = rawPrompt.trim()
        if (text.isBlank()) return null
        val lower = text.lowercase()
        val isAr = text.any { it in '\u0600'..'\u06FF' } || defaultArabic

        var sceneName: String? = null
        var wallpaperKey: String? = null
        var accentKey: String? = null
        var languageCode: String? = null
        var cityKey: String? = null
        var ambientMode: Boolean? = null
        var volumePercent: Int? = null
        var mute: Boolean? = null
        var launchAppQuery: String? = null
        var enabledWidgets: List<String>? = null
        var noteTitle: String? = null
        var noteBody: String? = null
        var boostRam: Boolean? = null
        var sleepTimerMinutes: Int? = null
        var toggleMouse: Boolean? = null
        var screensaverCategoriesCsv: String? = null
        val schedules = mutableListOf<DailyScheduleEntity>()
        val summary = mutableListOf<String>()

        // 1. Daily Schedule generation
        if (containsAny(lower, "جدول يومي", "جدولاً يومياً", "جدول للعائلة", "روتين", "daily schedule", "family schedule", "routine")) {
            if (isAr) {
                schedules += listOf(
                    DailyScheduleEntity(
                        timeSlot = "07:00 صباحاً",
                        sceneTitle = "إشراقة الصباح والأذكار",
                        description = "الساعة والطقس، أوقات الصلاة وأذكار الصباح بلون زمردي هادئ",
                        accentKey = "emerald",
                        wallpaperKey = "arch",
                        widgetsCsv = "CLOCK_WEATHER,PRAYER,AZKAR_NOTES"
                    ),
                    DailyScheduleEntity(
                        timeSlot = "02:00 ظهراً",
                        sceneTitle = "واجهة العائلة والتطبيقات",
                        description = "إظهار التطبيقات المفضلة والصور المشتركة وأوقات الصلاة",
                        accentKey = "sapphire",
                        wallpaperKey = "aurora",
                        widgetsCsv = "APPS,CLOCK_WEATHER,PRAYER,MEDIA"
                    ),
                    DailyScheduleEntity(
                        timeSlot = "07:30 مساءً",
                        sceneTitle = "جلسة المساء الذهبية",
                        description = "خلفية الصحراء الليلية ولون ذهبي دافئ مع الأذكار والملاحظات",
                        accentKey = "gold",
                        wallpaperKey = "desert",
                        widgetsCsv = "PRAYER,AZKAR_NOTES,CLOCK_WEATHER,APPS"
                    ),
                    DailyScheduleEntity(
                        timeSlot = "10:00 ليلاً",
                        sceneTitle = "وضع السينما الليلي",
                        description = "خلفية سينمائية داكنة وتطبيقات المشاهدة وحالة الجهاز فقط",
                        accentKey = "crimson",
                        wallpaperKey = "cinema",
                        widgetsCsv = "APPS,DEVICE,CLOCK_WEATHER"
                    )
                )
                summary += "إنشاء جدول يومي ذكي من 4 فترات (يمكنك تفعيله من تبويب التخصيص)"
            } else {
                schedules += listOf(
                    DailyScheduleEntity(
                        timeSlot = "07:00 AM",
                        sceneTitle = "Morning Calm & Azkar",
                        description = "Clock, weather, prayer times & morning reminders in emerald theme",
                        accentKey = "emerald",
                        wallpaperKey = "arch",
                        widgetsCsv = "CLOCK_WEATHER,PRAYER,AZKAR_NOTES"
                    ),
                    DailyScheduleEntity(
                        timeSlot = "02:00 PM",
                        sceneTitle = "Family Apps Hub",
                        description = "Favorite apps, shared phone photos & live clock",
                        accentKey = "sapphire",
                        wallpaperKey = "aurora",
                        widgetsCsv = "APPS,CLOCK_WEATHER,PRAYER,MEDIA"
                    ),
                    DailyScheduleEntity(
                        timeSlot = "07:30 PM",
                        sceneTitle = "Golden Evening Lounge",
                        description = "Starlit desert backdrop with warm gold accent & family notes",
                        accentKey = "gold",
                        wallpaperKey = "desert",
                        widgetsCsv = "PRAYER,AZKAR_NOTES,CLOCK_WEATHER,APPS"
                    ),
                    DailyScheduleEntity(
                        timeSlot = "10:00 PM",
                        sceneTitle = "Cinema Night Mode",
                        description = "Obsidian cinema theme focused on streaming apps",
                        accentKey = "crimson",
                        wallpaperKey = "cinema",
                        widgetsCsv = "APPS,DEVICE,CLOCK_WEATHER"
                    )
                )
                summary += "Created 4-slot smart daily TV schedule (apply anytime in Customize tab)"
            }
        }

        // 2. Volume & Mute
        val percentMatch = Regex("""(\d{1,3})\s*%?""").find(lower)
        if (containsAny(lower, "اكتم", "كتم", "صامت", "mute") && !containsAny(lower, "فك الكتم", "الغاء الكتم", "unmute")) {
            mute = true
            summary += if (isAr) "كتم صوت التلفاز" else "Muted TV audio"
        } else if (containsAny(lower, "فك الكتم", "إلغاء الكتم", "الغاء الكتم", "unmute")) {
            mute = false
            summary += if (isAr) "إلغاء كتم الصوت" else "Unmuted TV audio"
        } else if (containsAny(lower, "صوت", "الصوت", "volume", "vol")) {
            val explicit = percentMatch?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 100)
            volumePercent = when {
                explicit != null -> explicit
                containsAny(lower, "ارفع", "علي", "أعلى", "زود", "زيادة", "up", "louder", "increase", "max") -> 80
                containsAny(lower, "اخفض", "خفض", "نقص", "وطي", "هادئ", "down", "lower", "quieter", "decrease") -> 30
                else -> 50
            }
            summary += if (isAr) "ضبط الصوت إلى $volumePercent%" else "Set volume to $volumePercent%"
        }

        // 3. Sleep Timer
        if (containsAny(lower, "مؤقت نوم", "مؤقت النوم", "النوم", "sleep timer", "sleep")) {
            val mins = when {
                containsAny(lower, "إلغاء", "الغاء", "أوقف", "ايقاف", "cancel", "off", "stop") -> 0
                else -> Regex("""(\d{1,3})""").find(lower)?.groupValues?.getOrNull(1)?.toIntOrNull()?.coerceIn(5, 180) ?: 30
            }
            sleepTimerMinutes = mins
            summary += if (mins == 0) {
                if (isAr) "إلغاء مؤقت النوم" else "Cancelled sleep timer"
            } else {
                if (isAr) "ضبط مؤقت النوم على $mins دقيقة" else "Set sleep timer to $mins min"
            }
        }

        // 4. RAM Boost Cleaner
        if (containsAny(lower, "رام", "الرام", "تسريع", "تنظيف الذاكرة", "نظف", "boost ram", "clean ram", "speed up")) {
            boostRam = true
            summary += if (isAr) "تشغيل منظف الرام وتسريع الشاشة" else "Triggered Quick RAM Boost"
        }

        // 5. Virtual Mouse Toggle
        if (containsAny(lower, "ماوس", "الماوس", "فأرة", "الفأرة", "mouse", "cursor")) {
            toggleMouse = true
            summary += if (isAr) "تبديل وضع الماوس الافتراضي" else "Toggled Virtual Mouse"
        }

        // 6. Wallpapers
        when {
            containsAny(lower, "صحراء", "الصحراء", "desert") -> {
                wallpaperKey = "desert"
                summary += if (isAr) "خلفية الصحراء الليلية" else "Wallpaper: Starlit Desert"
            }
            containsAny(lower, "سينما", "سينمائي", "cinema") -> {
                wallpaperKey = "cinema"
                summary += if (isAr) "خلفية الزجاج السينمائي" else "Wallpaper: Obsidian Cinema"
            }
            containsAny(lower, "شفق", "جبال", "aurora") -> {
                wallpaperKey = "aurora"
                summary += if (isAr) "خلفية شفق الجبال" else "Wallpaper: Aurora Peaks"
            }
            containsAny(lower, "أندلس", "اندلس", "معمار", "arch", "andalus") -> {
                wallpaperKey = "arch"
                summary += if (isAr) "خلفية المعمار الأندلسي" else "Wallpaper: Andalusian Art"
            }
            containsAny(lower, "شاطئ", "بحر", "محيط", "قمر", "ocean", "beach") -> {
                wallpaperKey = "ocean"
                summary += if (isAr) "خلفية شاطئ القمر" else "Wallpaper: Moonlit Ocean"
            }
        }

        // 7. Accent Theme & Mood presets
        when {
            containsAny(lower, "ذهبي", "الذهبي", "مساء هادئ", "المساء الهادئ", "gold", "evening", "warm") -> {
                accentKey = "gold"
                if (sceneName == null) sceneName = if (isAr) "وضع المساء الهادئ" else "Calm Evening"
                summary += if (isAr) "اللون الذهبي الدافئ" else "Accent: Warm Gold"
            }
            containsAny(lower, "أخضر", "اخضر", "زمردي", "emerald", "green") -> {
                accentKey = "emerald"
                summary += if (isAr) "اللون الزمردي" else "Accent: Emerald"
            }
            containsAny(lower, "أحمر", "احمر", "قرمزي", "crimson", "red") -> {
                accentKey = "crimson"
                summary += if (isAr) "اللون القرمزي" else "Accent: Crimson"
            }
            containsAny(lower, "أزرق", "ازرق", "سماوي", "sapphire", "blue") -> {
                accentKey = "sapphire"
                summary += if (isAr) "اللون الياقوتي الأزرق" else "Accent: Sapphire Blue"
            }
        }

        // 8. Language Switch
        when {
            containsAny(lower, "انجليزي", "إنجليزي", "انكليزي", "english") -> {
                languageCode = "en"
                summary += "Switched interface language to English"
            }
            containsAny(lower, "عربي", "العربية", "arabic") && containsAny(lower, "لغة", "اللغة", "حول", "language", "switch") -> {
                languageCode = "ar"
                summary += "تغيير لغة الواجهة إلى العربية"
            }
        }

        // 9. Prayer City matching
        for (city in PrayerTimeEngine.cities) {
            if (lower.contains(city.nameAr.lowercase()) || lower.contains(city.nameEn.lowercase()) || lower.contains(city.key)) {
                cityKey = city.key
                summary += if (isAr) "تعيين مدينة الصلاة والطقس: ${city.nameAr}" else "Prayer city set to ${city.nameEn}"
                break
            }
        }

        // 10. Screensaver / Ambient Mode & Categories
        val cats = mutableListOf<String>()
        if (containsAny(lower, "مناظر طبيعية", "طبيعة", "nature")) cats += "NATURE"
        if (containsAny(lower, "حيوانات", "animals")) cats += "ANIMALS"
        if (containsAny(lower, "أشكال", "اشكال", "shapes")) cats += "SHAPES"
        if (containsAny(lower, "مقدسة", "مساجد", "مكة", "sacred")) cats += "SACRED"
        if (containsAny(lower, "سياحية", "معالم", "landmarks", "tourist")) cats += "LANDMARKS"
        if (cats.isNotEmpty()) {
            screensaverCategoriesCsv = cats.joinToString(",")
            summary += if (isAr) "تحديث قوائم شاشة التوقف" else "Updated screensaver galleries"
        }

        if (containsAny(lower, "شاشة التوقف", "وضع السكون", "سكون", "screensaver", "ambient")) {
            val stop = containsAny(lower, "أوقف", "ايقاف", "إيقاف", "أغلق", "اغلق", "stop", "off", "exit", "disable")
            ambientMode = !stop
            summary += if (ambientMode == true) {
                if (isAr) "تشغيل شاشة التوقف السينمائية" else "Started Cinematic Screensaver"
            } else {
                if (isAr) "إيقاف شاشة التوقف" else "Stopped Screensaver"
            }
        }

        // 11. Widgets Visibility
        if (containsAny(lower, "جميع البطاقات", "كل البطاقات", "show all widgets", "all widgets")) {
            enabledWidgets = WidgetIds.defaultOrder
            summary += if (isAr) "إظهار جميع بطاقات الشاشة الرئيسية" else "Enabled all home widgets"
        } else if (containsAny(lower, "فقط", "only") && containsAny(lower, "صلاة", "أذكار", "اذكار", "تطبيقات", "ساعة", "prayer", "notes", "apps", "clock")) {
            val selected = mutableListOf<String>()
            if (containsAny(lower, "صلاة", "الصلاة", "prayer")) selected += WidgetIds.PRAYER
            if (containsAny(lower, "أذكار", "اذكار", "ملاحظات", "notes", "azkar")) selected += WidgetIds.AZKAR_NOTES
            if (containsAny(lower, "ساعة", "طقس", "clock", "weather")) selected += WidgetIds.CLOCK_WEATHER
            if (containsAny(lower, "تطبيقات", "apps")) selected += WidgetIds.APPS
            if (containsAny(lower, "جهاز", "device")) selected += WidgetIds.DEVICE
            if (containsAny(lower, "صور", "ملفات", "media")) selected += WidgetIds.MEDIA
            if (selected.isNotEmpty()) {
                enabledWidgets = selected
                summary += if (isAr) "تخصيص البطاقات الظاهرة على الشاشة" else "Updated visible home widgets"
            }
        }

        // 12. Pin Custom Note / Reminder
        val noteRegex = Regex("""(?:ملاحظة|رسالة|تذكير|note|remind(?:er)?)\s*[:：\-]?\s*(.+)""", RegexOption.IGNORE_CASE)
        if (containsAny(lower, "أضف ملاحظة", "اضف ملاحظة", "ثبت ملاحظة", "ثبّت ملاحظة", "ملاحظة:", "pin note", "add note")) {
            val extracted = noteRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
            if (!extracted.isNullOrBlank()) {
                noteTitle = if (isAr) "تذكير من الذكاء الاصطناعي" else "AI Pinned Note"
                noteBody = extracted
                summary += if (isAr) "تثبيت ملاحظة: $extracted" else "Pinned note: $extracted"
            }
        }

        // 13. Launch App by Name
        if (containsAny(lower, "افتح", "شغل تطبيق", "شغّل تطبيق", "open ", "launch ")) {
            val knownApps = listOf(
                "يوتيوب" to "youtube",
                "youtube" to "youtube",
                "نتفلكس" to "netflix",
                "netflix" to "netflix",
                "شاهد" to "shahid",
                "shahid" to "shahid",
                "كروم" to "chrome",
                "chrome" to "chrome",
                "متصفح" to "browser",
                "إعدادات" to "settings",
                "الاعدادات" to "settings",
                "settings" to "settings",
                "تيك توك" to "tiktok",
                "سبوتيفاي" to "spotify",
                "spotify" to "spotify",
                "تيليجرام" to "telegram",
                "telegram" to "telegram",
                "واتساب" to "whatsapp"
            )
            val matchedKnown = knownApps.firstOrNull { lower.contains(it.first) }?.second
            val regexApp = Regex("""(?:افتح|شغّل|شغل|open|launch)\s+(?:تطبيق\s+)?([\p{L}0-9 ._-]{2,25})""", RegexOption.IGNORE_CASE)
                .find(text)?.groupValues?.getOrNull(1)?.trim()
            val candidate = matchedKnown ?: regexApp
            if (!candidate.isNullOrBlank() && !containsAny(candidate.lowercase(), "شاشة التوقف", "الماوس", "ماوس")) {
                launchAppQuery = candidate
                summary += if (isAr) "فتح تطبيق: $candidate" else "Launching app: $candidate"
            }
        }

        if (summary.isEmpty()) return null

        val reply = if (isAr) {
            "⚡ تم التنفيذ فوراً عبر محرك أفق الذكي (بدون إنترنت): ${summary.joinToString(" • ")}."
        } else {
            "⚡ Executed instantly via Ofoq Offline Smart Engine: ${summary.joinToString(" • ")}."
        }

        return AiTvDirective(
            reply = reply,
            sceneName = sceneName,
            wallpaperKey = wallpaperKey,
            accentKey = accentKey,
            languageCode = languageCode,
            cityKey = cityKey,
            ambientMode = ambientMode,
            volumePercent = volumePercent,
            mute = mute,
            launchAppQuery = launchAppQuery,
            enabledWidgets = enabledWidgets,
            noteTitle = noteTitle,
            noteBody = noteBody,
            boostRam = boostRam,
            sleepTimerMinutes = sleepTimerMinutes,
            toggleMouse = toggleMouse,
            screensaverCategoriesCsv = screensaverCategoriesCsv,
            dailySchedules = schedules,
            appliedSummary = summary,
            engineSource = "OFFLINE"
        )
    }

    private fun containsAny(text: String, vararg keywords: String): Boolean =
        keywords.any { text.contains(it) }
}
