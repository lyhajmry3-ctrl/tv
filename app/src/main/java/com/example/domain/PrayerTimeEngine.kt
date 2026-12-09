package com.example.domain

import android.icu.util.IslamicCalendar
import java.util.Calendar
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.atan
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.sin
import kotlin.math.tan

data class CityOption(
    val key: String,
    val nameAr: String,
    val nameEn: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneHours: Double
)

enum class CalcMethod(
    val key: String,
    val labelAr: String,
    val labelEn: String,
    val fajrAngle: Double,
    val ishaAngle: Double?,
    val ishaMinutesAfterMaghrib: Int?
) {
    UMM_AL_QURA("UMM_AL_QURA", "أم القرى (مكة)", "Umm al-Qura", 18.5, null, 90),
    MWL("MWL", "رابطة العالم الإسلامي", "Muslim World League", 18.0, 17.0, null),
    EGYPT("EGYPT", "الهيئة المصرية", "Egyptian General", 19.5, 17.5, null),
    ISNA("ISNA", "أمريكا الشمالية (ISNA)", "ISNA", 15.0, 15.0, null),
    KARACHI("KARACHI", "جامعة كراتشي", "Karachi", 18.0, 18.0, null);

    companion object {
        fun fromKey(key: String): CalcMethod =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: UMM_AL_QURA
    }
}

data class PrayerEntry(
    val id: String,
    val nameAr: String,
    val nameEn: String,
    val minutesFromMidnight: Int
) {
    fun formattedTime(use24Hour: Boolean): String {
        val normalized = ((minutesFromMidnight % 1440) + 1440) % 1440
        val h = normalized / 60
        val m = normalized % 60
        return if (use24Hour) {
            "%02d:%02d".format(h, m)
        } else {
            val h12 = when {
                h == 0 -> 12
                h > 12 -> h - 12
                else -> h
            }
            val suffix = if (h < 12) "AM" else "PM"
            "%d:%02d %s".format(h12, m, suffix)
        }
    }
}

data class PrayerSchedule(
    val entries: List<PrayerEntry>,
    val nextPrayer: PrayerEntry,
    val remainingMinutes: Int,
    val hijriDateAr: String,
    val hijriDateEn: String,
    val gregorianDateAr: String,
    val gregorianDateEn: String
)

object PrayerTimeEngine {

    val cities = listOf(
        CityOption("riyadh", "الرياض", "Riyadh", 24.7136, 46.6753, 3.0),
        CityOption("makkah", "مكة المكرمة", "Makkah", 21.3891, 39.8579, 3.0),
        CityOption("madinah", "المدينة المنورة", "Madinah", 24.5247, 39.5692, 3.0),
        CityOption("damascus", "دمشق", "Damascus", 33.5138, 36.2765, 3.0),
        CityOption("amman", "عمّان", "Amman", 31.9454, 35.9284, 3.0),
        CityOption("cairo", "القاهرة", "Cairo", 30.0444, 31.2357, 2.0),
        CityOption("dubai", "دبي", "Dubai", 25.2048, 55.2708, 4.0),
        CityOption("baghdad", "بغداد", "Baghdad", 33.3152, 44.3661, 3.0),
        CityOption("istanbul", "إسطنبول", "Istanbul", 41.0082, 28.9784, 3.0),
        CityOption("casablanca", "الدار البيضاء", "Casablanca", 33.5731, -7.5898, 1.0),
        CityOption("algiers", "الجزائر", "Algiers", 36.7538, 3.0588, 1.0),
        CityOption("beirut", "بيروت", "Beirut", 33.8938, 35.5018, 2.0),
        CityOption("doha", "الدوحة", "Doha", 25.2854, 51.5310, 3.0),
        CityOption("kuwait", "الكويت", "Kuwait", 29.3759, 47.9774, 3.0),
        CityOption("berlin", "برلين", "Berlin", 52.5200, 13.4050, 1.0),
        CityOption("london", "لندن", "London", 51.5072, -0.1276, 0.0)
    )

    fun cityByKey(key: String): CityOption =
        cities.firstOrNull {
            it.key.equals(key, ignoreCase = true) ||
                it.nameAr.equals(key, ignoreCase = true) ||
                it.nameEn.equals(key, ignoreCase = true)
        } ?: cities.first()

    fun calculateToday(
        cityKey: String,
        methodKey: String,
        hijriOffsetDays: Int = 0,
        nowMillis: Long = System.currentTimeMillis(),
        customLat: Double? = null,
        customLon: Double? = null,
        customTzHours: Double? = null
    ): PrayerSchedule {
        val city = cityByKey(cityKey)
        val lat = customLat ?: city.latitude
        val lon = customLon ?: city.longitude
        val method = CalcMethod.fromKey(methodKey)

        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)

        val localTzHours = TimeZone.getDefault().getOffset(nowMillis) / 3_600_000.0
        val tzHours = customTzHours ?: if (abs(localTzHours - city.timezoneHours) <= 2.0) localTzHours else city.timezoneHours

        val jd = julianDate(year, month, day) - lon / (15.0 * 24.0)
        val (decl, eqTime) = sunPosition(jd + 0.5)

        val dhuhrHour = fixHour(12.0 + tzHours - lon / 15.0 - eqTime)
        val sunriseHour = dhuhrHour - hourAngle(0.833, lat, decl)
        val maghribHour = dhuhrHour + hourAngle(0.833, lat, decl)
        val fajrHour = dhuhrHour - hourAngle(method.fajrAngle, lat, decl)
        val asrHour = dhuhrHour + asrHourAngle(1.0, lat, decl)
        val ishaHour = if (method.ishaMinutesAfterMaghrib != null) {
            maghribHour + method.ishaMinutesAfterMaghrib / 60.0
        } else {
            dhuhrHour + hourAngle(method.ishaAngle ?: 17.0, lat, decl)
        }

        val entries = listOf(
            PrayerEntry("fajr", "الفجر", "Fajr", toMinutes(fajrHour)),
            PrayerEntry("sunrise", "الشروق", "Sunrise", toMinutes(sunriseHour)),
            PrayerEntry("dhuhr", "الظهر", "Dhuhr", toMinutes(dhuhrHour)),
            PrayerEntry("asr", "العصر", "Asr", toMinutes(asrHour)),
            PrayerEntry("maghrib", "المغرب", "Maghrib", toMinutes(maghribHour)),
            PrayerEntry("isha", "العشاء", "Isha", toMinutes(ishaHour))
        )

        val nowMinutes = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val upcoming = entries.firstOrNull { it.minutesFromMidnight > nowMinutes }
        val nextPrayer = upcoming ?: entries.first()
        val remaining = if (upcoming != null) {
            upcoming.minutesFromMidnight - nowMinutes
        } else {
            (1440 - nowMinutes) + entries.first().minutesFromMidnight
        }

        val (hijriAr, hijriEn) = formatHijri(nowMillis, hijriOffsetDays)
        val (gregAr, gregEn) = formatGregorian(cal)

        return PrayerSchedule(
            entries = entries,
            nextPrayer = nextPrayer,
            remainingMinutes = remaining,
            hijriDateAr = hijriAr,
            hijriDateEn = hijriEn,
            gregorianDateAr = gregAr,
            gregorianDateEn = gregEn
        )
    }

    private fun toMinutes(hours: Double): Int {
        val safe = if (hours.isNaN() || hours.isInfinite()) 0.0 else fixHour(hours)
        return (safe * 60.0).toInt().coerceIn(0, 1439)
    }

    private fun julianDate(year: Int, month: Int, day: Int): Double {
        var y = year
        var m = month
        if (m <= 2) {
            y -= 1
            m += 12
        }
        val a = floor(y / 100.0)
        val b = 2 - a + floor(a / 4.0)
        return floor(365.25 * (y + 4716)) + floor(30.6001 * (m + 1)) + day + b - 1524.5
    }

    private fun sunPosition(jd: Double): Pair<Double, Double> {
        val d = jd - 2451545.0
        val g = fixAngle(357.529 + 0.98560028 * d)
        val q = fixAngle(280.459 + 0.98564736 * d)
        val l = fixAngle(q + 1.915 * dsin(g) + 0.020 * dsin(2 * g))
        val e = 23.439 - 0.00000036 * d
        val ra = datan2(dcos(e) * dsin(l), dcos(l)) / 15.0
        val decl = dasin(dsin(e) * dsin(l))
        val eqTime = q / 15.0 - fixHour(ra)
        return decl to eqTime
    }

    private fun hourAngle(angleDeg: Double, lat: Double, decl: Double): Double {
        val num = -dsin(angleDeg) - dsin(lat) * dsin(decl)
        val den = dcos(lat) * dcos(decl)
        val ratio = (num / den).coerceIn(-1.0, 1.0)
        return dacos(ratio) / 15.0
    }

    private fun asrHourAngle(factor: Double, lat: Double, decl: Double): Double {
        val angle = -Math.toDegrees(atan(1.0 / (factor + tan(Math.toRadians(abs(lat - decl))))))
        return hourAngle(angle, lat, decl)
    }

    private fun dsin(d: Double) = sin(Math.toRadians(d))
    private fun dcos(d: Double) = cos(Math.toRadians(d))
    private fun dasin(x: Double) = Math.toDegrees(asin(x.coerceIn(-1.0, 1.0)))
    private fun dacos(x: Double) = Math.toDegrees(acos(x.coerceIn(-1.0, 1.0)))
    private fun datan2(y: Double, x: Double) = Math.toDegrees(atan2(y, x))

    private fun fixAngle(a: Double): Double {
        var v = a - 360.0 * floor(a / 360.0)
        if (v < 0) v += 360.0
        return v
    }

    private fun fixHour(h: Double): Double {
        var v = h - 24.0 * floor(h / 24.0)
        if (v < 0) v += 24.0
        return v
    }

    private fun formatHijri(nowMillis: Long, offsetDays: Int): Pair<String, String> {
        return try {
            val hijriCal = IslamicCalendar().apply {
                timeInMillis = nowMillis + offsetDays * 86_400_000L
            }
            val day = hijriCal.get(IslamicCalendar.DAY_OF_MONTH)
            val monthIdx = hijriCal.get(IslamicCalendar.MONTH).coerceIn(0, 11)
            val year = hijriCal.get(IslamicCalendar.YEAR)

            val monthsAr = listOf(
                "محرم", "صفر", "ربيع الأول", "ربيع الآخر",
                "جمادى الأولى", "جمادى الآخرة", "رجب", "شعبان",
                "رمضان", "شوال", "ذو القعدة", "ذو الحجة"
            )
            val monthsEn = listOf(
                "Muharram", "Safar", "Rabi' I", "Rabi' II",
                "Jumada I", "Jumada II", "Rajab", "Sha'ban",
                "Ramadan", "Shawwal", "Dhul Qi'dah", "Dhul Hijjah"
            )
            "$day ${monthsAr[monthIdx]} $year هـ" to "$day ${monthsEn[monthIdx]} $year AH"
        } catch (_: Exception) {
            "—" to "—"
        }
    }

    private fun formatGregorian(cal: Calendar): Pair<String, String> {
        val dayOfWeek = cal.get(Calendar.DAY_OF_WEEK)
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val monthIdx = cal.get(Calendar.MONTH).coerceIn(0, 11)
        val year = cal.get(Calendar.YEAR)

        val daysAr = mapOf(
            Calendar.SATURDAY to "السبت",
            Calendar.SUNDAY to "الأحد",
            Calendar.MONDAY to "الإثنين",
            Calendar.TUESDAY to "الثلاثاء",
            Calendar.WEDNESDAY to "الأربعاء",
            Calendar.THURSDAY to "الخميس",
            Calendar.FRIDAY to "الجمعة"
        )
        val daysEn = mapOf(
            Calendar.SATURDAY to "Sat",
            Calendar.SUNDAY to "Sun",
            Calendar.MONDAY to "Mon",
            Calendar.TUESDAY to "Tue",
            Calendar.WEDNESDAY to "Wed",
            Calendar.THURSDAY to "Thu",
            Calendar.FRIDAY to "Fri"
        )
        val monthsAr = listOf(
            "يناير", "فبراير", "مارس", "أبريل", "مايو", "يونيو",
            "يوليو", "أغسطس", "سبتمبر", "أكتوبر", "نوفمبر", "ديسمبر"
        )
        val monthsEn = listOf(
            "Jan", "Feb", "Mar", "Apr", "May", "Jun",
            "Jul", "Aug", "Sep", "Oct", "Nov", "Dec"
        )

        val ar = "${daysAr[dayOfWeek] ?: ""}، $day ${monthsAr[monthIdx]} $year"
        val en = "${daysEn[dayOfWeek] ?: ""}, ${monthsEn[monthIdx]} $day, $year"
        return ar to en
    }
}
