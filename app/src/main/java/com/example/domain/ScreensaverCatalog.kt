package com.example.domain

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import com.example.R
import com.example.data.local.SharedMediaEntity
import java.io.File

enum class ScreensaverCategory(
    val key: String,
    val labelAr: String,
    val labelEn: String
) {
    NATURE("NATURE", "مناظر طبيعية", "Nature"),
    ANIMALS("ANIMALS", "حيوانات", "Animals"),
    SHAPES("SHAPES", "أشكال فنية", "Art Shapes"),
    SACRED("SACRED", "أماكن مقدسة", "Sacred Places"),
    LANDMARKS("LANDMARKS", "أماكن سياحية", "Landmarks");

    companion object {
        fun parseCsv(csv: String): Set<ScreensaverCategory> {
            val parsed = csv.split(",")
                .map { it.trim().uppercase() }
                .mapNotNull { key -> entries.firstOrNull { it.key == key } }
                .toSet()
            return parsed.ifEmpty { setOf(NATURE, SACRED, LANDMARKS, SHAPES) }
        }

        fun toCsv(set: Set<ScreensaverCategory>): String =
            set.ifEmpty { setOf(NATURE) }.joinToString(",") { it.key }
    }
}

sealed class CatalogSlide(
    val id: String,
    val titleAr: String,
    val titleEn: String,
    val categoryLabelAr: String,
    val categoryLabelEn: String
) {
    class RemotePhoto(
        id: String,
        val url: String,
        val fallbackRes: Int,
        titleAr: String,
        titleEn: String,
        categoryLabelAr: String,
        categoryLabelEn: String
    ) : CatalogSlide(id, titleAr, titleEn, categoryLabelAr, categoryLabelEn)

    class LocalScenic(
        id: String,
        val drawableRes: Int,
        titleAr: String,
        titleEn: String,
        categoryLabelAr: String,
        categoryLabelEn: String
    ) : CatalogSlide(id, titleAr, titleEn, categoryLabelAr, categoryLabelEn)

    class ProceduralShape(
        id: String,
        val styleIndex: Int,
        val seed: Int,
        titleAr: String,
        titleEn: String
    ) : CatalogSlide(id, titleAr, titleEn, "أشكال فنية", "Art Shapes")

    class PhonePhoto(
        id: String,
        val file: File,
        titleAr: String,
        titleEn: String
    ) : CatalogSlide(id, titleAr, titleEn, "صور الهاتف", "Phone Photo")
}

/**
 * Storage-safe Coil ImageLoader with a strict 15 MB disk cache cap
 * so Chinese Android TVs with low internal storage never fill up!
 */
object OfoqScreensaverImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: ImageLoader.Builder(context.applicationContext)
                .memoryCache {
                    MemoryCache.Builder(context.applicationContext)
                        .maxSizePercent(0.18)
                        .build()
                }
                .diskCache {
                    DiskCache.Builder()
                        .directory(File(context.applicationContext.cacheDir, "ofoq_ss_cache"))
                        .maxSizeBytes(15L * 1024L * 1024L) // Strict 15 MB max LRU disk cache!
                        .build()
                }
                .crossfade(false)
                .build()
                .also { instance = it }
        }
    }

    fun clearMemoryCache() {
        runCatching { instance?.memoryCache?.clear() }
    }
}

/**
 * Zero-APK-bloat curated HD screensaver catalog across 5 categories (~120+ unique slides -> 35+ minutes non-repeating!).
 * Adds ~0 KB of image binaries to the APK while guaranteeing 10-20+ minutes without repetition.
 */
object ScreensaverCatalog {

    private fun u(photoId: String): String =
        "https://images.unsplash.com/photo-$photoId?auto=format&fit=crop&w=1280&q=75"

    private val natureSlides: List<CatalogSlide> = listOf(
        CatalogSlide.LocalScenic("nat_aurora", R.drawable.img_tv_wallpaper_aurora_1796827751335, "شفق القمم الجبلية", "Alpine Aurora", "مناظر طبيعية", "Nature"),
        CatalogSlide.LocalScenic("nat_ocean", R.drawable.img_screensaver_ocean, "شاطئ القمر الهادئ", "Moonlit Ocean", "مناظر طبيعية", "Nature"),
        CatalogSlide.LocalScenic("nat_desert", R.drawable.img_tv_wallpaper_desert_1796827753330, "صحراء النجوم", "Starlit Dunes", "مناظر طبيعية", "Nature"),
        remote("nat_1", "1506744038136-46273834b3fb", R.drawable.img_tv_wallpaper_aurora_1796827751335, "وادي يوسمايت المضيء", "Yosemite Valley", "مناظر طبيعية", "Nature"),
        remote("nat_2", "1470071459604-3b5ec3a7fe05", R.drawable.img_tv_wallpaper_aurora_1796827751335, "ضباب القمم الخضراء", "Misty Peaks", "مناظر طبيعية", "Nature"),
        remote("nat_3", "1441974231531-c6227db76b6e", R.drawable.img_tv_wallpaper_aurora_1796827751335, "أشعة الشمس في الغابة", "Sunlit Forest", "مناظر طبيعية", "Nature"),
        remote("nat_4", "1507525428034-b723cf961d3e", R.drawable.img_screensaver_ocean, "شاطئ استوائي ذهبي", "Golden Tropical Coast", "مناظر طبيعية", "Nature"),
        remote("nat_5", "1519681393784-d120267933ba", R.drawable.img_tv_wallpaper_aurora_1796827751335, "سماء الليل فوق الثلوج", "Starry Snow Peaks", "مناظر طبيعية", "Nature"),
        remote("nat_6", "1472214103451-9374bd1c798e", R.drawable.img_tv_wallpaper_aurora_1796827751335, "مروج الغسق الهادئة", "Twilight Meadows", "مناظر طبيعية", "Nature"),
        remote("nat_7", "1433086966358-54859d0ed716", R.drawable.img_screensaver_ocean, "شلالات الغابة العميقة", "Emerald Waterfalls", "مناظر طبيعية", "Nature"),
        remote("nat_8", "1469474968028-56623f02e42e", R.drawable.img_tv_wallpaper_aurora_1796827751335, "طريق الجبال الساحر", "Mountain Horizon", "مناظر طبيعية", "Nature"),
        remote("nat_9", "1475924156734-496f6cac6ec1", R.drawable.img_screensaver_ocean, "غروب المحيط الهادئ", "Pacific Sunset", "مناظر طبيعية", "Nature"),
        remote("nat_10", "1501785888041-af3ef285b470", R.drawable.img_screensaver_ocean, "بحيرة جبلية صافية", "Crystal Alpine Lake", "مناظر طبيعية", "Nature"),
        remote("nat_11", "1464822759023-fed622ff2c3b", R.drawable.img_tv_wallpaper_aurora_1796827751335, "قمم الألب الشاهقة", "High Alpine Ridge", "مناظر طبيعية", "Nature"),
        remote("nat_12", "1509316975850-ff9c5deb0cd9", R.drawable.img_tv_wallpaper_desert_1796827753330, "كثبان الصحراء الذهبية", "Golden Desert Waves", "مناظر طبيعية", "Nature"),
        remote("nat_13", "1531366936337-7c912a4589a7", R.drawable.img_tv_wallpaper_aurora_1796827751335, "أضواء الشفق القطبي", "Northern Aurora", "مناظر طبيعية", "Nature"),
        remote("nat_14", "1505144808419-1957a94ca61e", R.drawable.img_screensaver_ocean, "أمواج الزمرد الهادئة", "Calm Ocean Waves", "مناظر طبيعية", "Nature"),
        remote("nat_15", "1447752875215-b2761acb3c5d", R.drawable.img_tv_wallpaper_aurora_1796827751335, "جسر الغابة الخريفية", "Autumn Woodland", "مناظر طبيعية", "Nature"),
        remote("nat_16", "1465146344425-f00d5f5c8f07", R.drawable.img_tv_wallpaper_desert_1796827753330, "أزهار الربيع البرية", "Wildflower Valley", "مناظر طبيعية", "Nature"),
        remote("nat_17", "1518173946687-a4c8892bbd9f", R.drawable.img_tv_wallpaper_aurora_1796827751335, "قطرات الندى الصباحي", "Morning Forest Dew", "مناظر طبيعية", "Nature"),
        remote("nat_18", "1500534314209-a25ddb2bd429", R.drawable.img_tv_wallpaper_aurora_1796827751335, "سحب فوق السهول", "Clouds Over Plains", "مناظر طبيعية", "Nature"),
        remote("nat_19", "1490730141103-6cac27aaab94", R.drawable.img_tv_wallpaper_desert_1796827753330, "شروق الأمل الذهبي", "Golden Horizon Dawn", "مناظر طبيعية", "Nature"),
        remote("nat_20", "1470252649378-9c29740c9fa8", R.drawable.img_tv_wallpaper_desert_1796827753330, "حقول الشروق المضيئة", "Sunrise Fields", "مناظر طبيعية", "Nature"),
        remote("nat_21", "1504198453319-5ce911bafcde", R.drawable.img_screensaver_ocean, "غيم وسكون البحر", "Serene Sea Mist", "مناظر طبيعية", "Nature"),
        remote("nat_22", "1513836279014-a89f7a76ae86", R.drawable.img_tv_wallpaper_aurora_1796827751335, "غابة الصنوبر الكثيفة", "Deep Pine Canopy", "مناظر طبيعية", "Nature"),
        remote("nat_23", "1439853949127-fa647821eba0", R.drawable.img_screensaver_ocean, "مرآة البحيرة الجبلية", "Mountain Lake Mirror", "مناظر طبيعية", "Nature"),
        remote("nat_24", "1483728642387-6c3bdd6c93e5", R.drawable.img_tv_wallpaper_aurora_1796827751335, "ثلوج القمم البعيدة", "Snowy Summit", "مناظر طبيعية", "Nature"),
        remote("nat_25", "1502082553048-f009c37129b9", R.drawable.img_tv_wallpaper_aurora_1796827751335, "شجرة الحياة العتيقة", "Ancient Oak Sunlight", "مناظر طبيعية", "Nature"),
        remote("nat_26", "1476610182048-b716b8518aae", R.drawable.img_screensaver_ocean, "شلالات أيسلندا الساحرة", "Icelandic Falls", "مناظر طبيعية", "Nature"),
        remote("nat_27", "1508739773434-c26b3d09e071", R.drawable.img_tv_wallpaper_desert_1796827753330, "غسق وردي هادئ", "Quiet Pink Dusk", "مناظر طبيعية", "Nature")
    )

    private val animalSlides: List<CatalogSlide> = listOf(
        remote("ani_1", "1553284965-83fd3e82fa5a", R.drawable.img_tv_wallpaper_desert_1796827753330, "خيل عربي أصيل", "Arabian Horse", "حيوانات", "Animals"),
        remote("ani_2", "1546182990-dffeafbe841d", R.drawable.img_tv_wallpaper_desert_1796827753330, "أسد السافانا الملكي", "Majestic Lion", "حيوانات", "Animals"),
        remote("ani_3", "1474511320723-9a56873867b5", R.drawable.img_tv_wallpaper_aurora_1796827751335, "ثعلب البراري الأحمر", "Wild Red Fox", "حيوانات", "Animals"),
        remote("ani_4", "1484406566174-9da000fda645", R.drawable.img_tv_wallpaper_aurora_1796827751335, "غزال الغابة الهادئ", "Forest Deer", "حيوانات", "Animals"),
        remote("ani_5", "1557050543-4d5f4e07ef46", R.drawable.img_tv_wallpaper_desert_1796827753330, "فيل أفريقيا العظيم", "African Elephant", "حيوانات", "Animals"),
        remote("ani_6", "1456926631375-92c8ce872def", R.drawable.img_tv_wallpaper_desert_1796827753330, "فهد بري متأمل", "Wild Leopard", "حيوانات", "Animals"),
        remote("ani_7", "1504173010664-32509aeebb62", R.drawable.img_tv_wallpaper_aurora_1796827751335, "ذئب الجبال الثلجية", "Alpine Wolf", "حيوانات", "Animals"),
        remote("ani_8", "1518709766631-a6a7f45921c3", R.drawable.img_screensaver_ocean, "دلافين المحيط الأزرق", "Ocean Dolphins", "حيوانات", "Animals"),
        remote("ani_9", "1437622368342-7a3d73a34c8f", R.drawable.img_screensaver_ocean, "سلحفاة بحرية هادئة", "Sea Turtle", "حيوانات", "Animals"),
        remote("ani_10", "1551085254-e96b210db58a", R.drawable.img_tv_wallpaper_aurora_1796827751335, "صقر محلق في السماء", "Soaring Falcon", "حيوانات", "Animals"),
        remote("ani_11", "1503066211613-c17ebc9daef0", R.drawable.img_tv_wallpaper_aurora_1796827751335, "نمر سيبيري مهيب", "Majestic Tiger", "حيوانات", "Animals"),
        remote("ani_12", "1564349683136-77e08dba1ef7", R.drawable.img_tv_wallpaper_aurora_1796827751335, "باندا في غابة الخيزران", "Giant Panda", "حيوانات", "Animals"),
        remote("ani_13", "1534567153574-2b12153a87f0", R.drawable.img_tv_wallpaper_desert_1796827753330, "زرافة عند الغروب", "Sunset Giraffe", "حيوانات", "Animals"),
        remote("ani_14", "1517849845537-4d257902454a", R.drawable.img_tv_wallpaper_cinema_1796827756362, "بومة ليلية ساحرة", "Night Owl", "حيوانات", "Animals"),
        remote("ani_15", "1544551763-46a013bb70d5", R.drawable.img_screensaver_ocean, "شعاب مرجانية وأسماك", "Coral Reef Marine Life", "حيوانات", "Animals"),
        remote("ani_16", "1497206365907-f5e630693df0", R.drawable.img_screensaver_ocean, "طائر الفلامنجو الوردي", "Graceful Flamingo", "حيوانات", "Animals"),
        remote("ani_17", "1452570053594-1b985d6ea890", R.drawable.img_tv_wallpaper_aurora_1796827751335, "طائر ملون في الطبيعة", "Tropical Bird", "حيوانات", "Animals"),
        remote("ani_18", "1501706362039-c06b2d715385", R.drawable.img_tv_wallpaper_desert_1796827753330, "حمار وحشي بري", "Wild Zebra", "حيوانات", "Animals"),
        remote("ani_19", "1516934024742-b461fba47600", R.drawable.img_tv_wallpaper_aurora_1796827751335, "ثعلب قطبي أبيض", "Arctic Fox", "حيوانات", "Animals"),
        remote("ani_20", "1549366021-9f761d450615", R.drawable.img_tv_wallpaper_desert_1796827753330, "إبل في الصحراء العربية", "Arabian Camels", "حيوانات", "Animals"),
        remote("ani_21", "1535083783855-76ae62b2914e", R.drawable.img_tv_wallpaper_aurora_1796827751335, "ببغاء غابات الأمازون", "Rainforest Macaw", "حيوانات", "Animals"),
        remote("ani_22", "1507666405895-422eee7d517f", R.drawable.img_tv_wallpaper_aurora_1796827751335, "سنجاب الغابة اللطيف", "Woodland Squirrel", "حيوانات", "Animals"),
        remote("ani_23", "1519066629447-267fffa62d4b", R.drawable.img_tv_wallpaper_desert_1796827753330, "أسد يتأمل الأفق", "Savannah Guardian", "حيوانات", "Animals"),
        remote("ani_24", "1555169062-013468b47731", R.drawable.img_tv_wallpaper_aurora_1796827751335, "طائر الطوقان الاستوائي", "Tropical Toucan", "حيوانات", "Animals"),
        remote("ani_25", "1568605117036-5fe5e7bab0b7", R.drawable.img_tv_wallpaper_desert_1796827753330, "خيول تجري في السهول", "Running Horses", "حيوانات", "Animals")
    )

    private val sacredSlides: List<CatalogSlide> = listOf(
        CatalogSlide.LocalScenic("sac_arch", R.drawable.img_screensaver_arch, "فناء المعمار الأندلسي", "Andalusian Courtyard", "أماكن مقدسة", "Sacred Places"),
        remote("sac_1", "1591604129939-f1efa4d9f7fa", R.drawable.img_screensaver_arch, "الكعبة المشرفة — المسجد الحرام", "Kaaba — Masjid al-Haram", "أماكن مقدسة", "Sacred Places"),
        remote("sac_2", "1565552645632-d725f8bfc19a", R.drawable.img_screensaver_arch, "المسجد النبوي الشريف", "Al-Masjid an-Nabawi", "أماكن مقدسة", "Sacred Places"),
        remote("sac_3", "1564769625905-50e93615e769", R.drawable.img_screensaver_arch, "مآذن المدينة المنورة", "Madinah Minarets", "أماكن مقدسة", "Sacred Places"),
        remote("sac_4", "1542816417-0983c9c9ad53", R.drawable.img_screensaver_arch, "قباب المسجد الحرام ليلاً", "Makkah Night Domes", "أماكن مقدسة", "Sacred Places"),
        remote("sac_5", "1519817650390-64a93db51149", R.drawable.img_screensaver_arch, "قبة الصخرة — المسجد الأقصى", "Dome of the Rock — Al-Aqsa", "أماكن مقدسة", "Sacred Places"),
        remote("sac_6", "1512632578888-169bbbc64f33", R.drawable.img_screensaver_arch, "جامع الشيخ زايد الكبير", "Sheikh Zayed Grand Mosque", "أماكن مقدسة", "Sacred Places"),
        remote("sac_7", "1545167496-c1e092d383a2", R.drawable.img_screensaver_arch, "أعمدة بيضاء ومعمار إسلامي", "Grand Mosque Arches", "أماكن مقدسة", "Sacred Places"),
        remote("sac_8", "1584551246679-0daf3d275d0f", R.drawable.img_screensaver_arch, "الجامع الأزرق — إسطنبول", "Blue Mosque Architecture", "أماكن مقدسة", "Sacred Places"),
        remote("sac_9", "1527838832700-5059252407fa", R.drawable.img_screensaver_arch, "مآذن الغسق الهادئة", "Twilight Minarets", "أماكن مقدسة", "Sacred Places"),
        remote("sac_10", "1548013146-72479768bada", R.drawable.img_screensaver_arch, "أقواس وقباب أثرية", "Historic Marble Domes", "أماكن مقدسة", "Sacred Places"),
        remote("sac_11", "1570939274717-7eda259b50ed", R.drawable.img_screensaver_arch, "مصابيح رمضانية مضيئة", "Glowing Islamic Lanterns", "أماكن مقدسة", "Sacred Places"),
        remote("sac_12", "1580418827493-f2b22c0a76cb", R.drawable.img_screensaver_arch, "رحاب مكة المكرمة", "Makkah Sanctuary", "أماكن مقدسة", "Sacred Places"),
        remote("sac_13", "1590076215667-875d4ef2d7de", R.drawable.img_screensaver_arch, "مظلات المسجد النبوي", "Madinah Courtyard Canopies", "أماكن مقدسة", "Sacred Places"),
        remote("sac_14", "1566438480900-0609be27a4be", R.drawable.img_screensaver_arch, "معمار المساجد العريق", "Timeless Mosque Dome", "أماكن مقدسة", "Sacred Places"),
        remote("sac_15", "1517245386807-bb43f82c33c4", R.drawable.img_screensaver_arch, "أضواء السكينة المسائية", "Evening Sanctuary Glow", "أماكن مقدسة", "Sacred Places"),
        remote("sac_16", "1539020140153-e479b8c22e70", R.drawable.img_screensaver_arch, "زخارف قصر الحمراء", "Alhambra Arabesque", "أماكن مقدسة", "Sacred Places"),
        remote("sac_17", "1547981609-4b6bfe67ca0b", R.drawable.img_screensaver_arch, "أقواس الأندلس التاريخية", "Andalusian Arches", "أماكن مقدسة", "Sacred Places"),
        remote("sac_18", "1577717903315-1691ae25ab3f", R.drawable.img_screensaver_arch, "سكون الفجر على القباب", "Dawn Over Domes", "أماكن مقدسة", "Sacred Places"),
        remote("sac_19", "1587502537745-84b86da1204f", R.drawable.img_screensaver_arch, "القدس الشريف عند الغروب", "Jerusalem at Golden Hour", "أماكن مقدسة", "Sacred Places"),
        remote("sac_20", "1575936123452-b67c3203c357", R.drawable.img_screensaver_arch, "نور الفجر الهادئ", "Peaceful Dawn Light", "أماكن مقدسة", "Sacred Places")
    )

    private val landmarkSlides: List<CatalogSlide> = listOf(
        remote("lnd_1", "1579606032821-4e6161c81bd3", R.drawable.img_tv_wallpaper_desert_1796827753330, "البتراء الوردية — الأردن", "Petra — Jordan", "أماكن سياحية", "Landmarks"),
        remote("lnd_2", "1539650116574-8efeb43e2750", R.drawable.img_tv_wallpaper_desert_1796827753330, "أهرامات الجيزة — مصر", "Pyramids of Giza — Egypt", "أماكن سياحية", "Landmarks"),
        remote("lnd_3", "1570077188670-e3a8d69ac5ff", R.drawable.img_screensaver_ocean, "سانتوريني — اليونان", "Santorini — Greece", "أماكن سياحية", "Landmarks"),
        remote("lnd_4", "1512453979798-5ea266f8880c", R.drawable.img_tv_wallpaper_cinema_1796827756362, "أفق دبي الليلي", "Dubai Skyline Night", "أماكن سياحية", "Landmarks"),
        remote("lnd_5", "1502602898657-3e91760cbb34", R.drawable.img_tv_wallpaper_cinema_1796827756362, "برج إيفل — باريس", "Eiffel Tower — Paris", "أماكن سياحية", "Landmarks"),
        remote("lnd_6", "1493976040374-85c8e12f0c0e", R.drawable.img_tv_wallpaper_aurora_1796827751335, "كيوتو التقليدية — اليابان", "Kyoto — Japan", "أماكن سياحية", "Landmarks"),
        remote("lnd_7", "1516483638261-f4dbaf036963", R.drawable.img_screensaver_ocean, "ساحل أمالفي — إيطاليا", "Amalfi Coast — Italy", "أماكن سياحية", "Landmarks"),
        remote("lnd_8", "1523906834658-6e24ef2386f9", R.drawable.img_screensaver_ocean, "البندقية — إيطاليا", "Venice Canals — Italy", "أماكن سياحية", "Landmarks"),
        remote("lnd_9", "1530122037265-a5f1f91d3b99", R.drawable.img_tv_wallpaper_aurora_1796827751335, "قرى جبال الألب — سويسرا", "Swiss Alps Village", "أماكن سياحية", "Landmarks"),
        remote("lnd_10", "1641128324972-af3212f0f6bd", R.drawable.img_tv_wallpaper_desert_1796827753330, "مناطيد كابادوكيا — تركيا", "Cappadocia Balloons", "أماكن سياحية", "Landmarks"),
        remote("lnd_11", "1514282401047-d79a71a590e8", R.drawable.img_screensaver_ocean, "جزر المالديف الفيروزية", "Maldives Lagoon", "أماكن سياحية", "Landmarks"),
        remote("lnd_12", "1524231757912-21f4fe3a7200", R.drawable.img_screensaver_arch, "مضيق البوسفور — إسطنبول", "Istanbul Bosphorus", "أماكن سياحية", "Landmarks"),
        remote("lnd_13", "1506905925346-21bda4d32df4", R.drawable.img_tv_wallpaper_aurora_1796827751335, "قمة ماترهورن السويسرية", "Swiss Matterhorn", "أماكن سياحية", "Landmarks"),
        remote("lnd_14", "1513635269975-59663e0ac1ad", R.drawable.img_tv_wallpaper_cinema_1796827756362, "لندن عند المساء", "London Evening", "أماكن سياحية", "Landmarks"),
        remote("lnd_15", "1552832230-c0197dd311b5", R.drawable.img_screensaver_arch, "الكولوسيوم — روما", "Colosseum — Rome", "أماكن سياحية", "Landmarks"),
        remote("lnd_16", "1508804185872-d7badad00f7d", R.drawable.img_tv_wallpaper_aurora_1796827751335, "سور الصين العظيم", "Great Wall Horizons", "أماكن سياحية", "Landmarks"),
        remote("lnd_17", "1531572753322-ad063cecc140", R.drawable.img_screensaver_arch, "ساحات روما التاريخية", "Historic Rome", "أماكن سياحية", "Landmarks"),
        remote("lnd_18", "1501594907352-04cda38ebc29", R.drawable.img_screensaver_ocean, "جسر البوابة الذهبية", "Golden Gate Bridge", "أماكن سياحية", "Landmarks"),
        remote("lnd_19", "1499856871958-5b9627545d1a", R.drawable.img_tv_wallpaper_cinema_1796827756362, "أنوار نهر السين", "Seine River Lights", "أماكن سياحية", "Landmarks"),
        remote("lnd_20", "1504609773096-104ff2c73ba4", R.drawable.img_screensaver_ocean, "المضائق النرويجية", "Norwegian Fjords", "أماكن سياحية", "Landmarks"),
        remote("lnd_21", "1526772662000-3f88f10405ff", R.drawable.img_tv_wallpaper_aurora_1796827751335, "مرتفعات اسكتلندا", "Scottish Highlands", "أماكن سياحية", "Landmarks"),
        remote("lnd_22", "1500530855697-b586d89ba3ee", R.drawable.img_tv_wallpaper_desert_1796827753330, "طريق العلا والصحراء", "Desert Canyon Road", "أماكن سياحية", "Landmarks"),
        remote("lnd_23", "1528164344705-47542687000d", R.drawable.img_tv_wallpaper_aurora_1796827751335, "جبل فوجي — اليابان", "Mount Fuji — Japan", "أماكن سياحية", "Landmarks"),
        remote("lnd_24", "1534430480872-3498386e7856", R.drawable.img_tv_wallpaper_cinema_1796827756362, "أفق نيويورك الليلي", "New York Night", "أماكن سياحية", "Landmarks"),
        remote("lnd_25", "1476514525535-07fb3b4ae5f1", R.drawable.img_screensaver_ocean, "قوارب بحيرة برايس", "Lago di Braies", "أماكن سياحية", "Landmarks")
    )

    // 100% Offline Procedural Generative Canvas Art (0 KB APK size, infinite crisp beauty!)
    private val shapeSlides: List<CatalogSlide> = listOf(
        CatalogSlide.ProceduralShape("shp_1", 0, 11, "زخرفة نجمية أندلسية", "Andalusian Star Mandala"),
        CatalogSlide.ProceduralShape("shp_2", 1, 23, "موجات الشفق السماوي", "Sapphire Aurora Ribbons"),
        CatalogSlide.ProceduralShape("shp_3", 2, 37, "مدارات ذهبية متوهجة", "Golden Orbital Rings"),
        CatalogSlide.ProceduralShape("shp_4", 3, 41, "شبكة مجرة النجوم", "Constellation Matrix"),
        CatalogSlide.ProceduralShape("shp_5", 4, 53, "أقواس كريستالية داكنة", "Obsidian Crystal Waves"),
        CatalogSlide.ProceduralShape("shp_6", 0, 67, "هندسة الزمرد المضيئة", "Emerald Sacred Geometry"),
        CatalogSlide.ProceduralShape("shp_7", 1, 79, "أمواج النيون البنفسجية", "Violet Neon Flow"),
        CatalogSlide.ProceduralShape("shp_8", 2, 83, "حلقات القمر الفضية", "Silver Lunar Halo"),
        CatalogSlide.ProceduralShape("shp_9", 3, 97, "كوكبة السماء الصافية", "Deep Sky Geometry"),
        CatalogSlide.ProceduralShape("shp_10", 4, 109, "موشور الضوء الدافئ", "Amber Light Prism"),
        CatalogSlide.ProceduralShape("shp_11", 0, 127, "وردة الزخرفة الدمشقية", "Damascus Geometric Rose"),
        CatalogSlide.ProceduralShape("shp_12", 1, 139, "طيف البحر الليلي", "Midnight Ocean Spectrum"),
        CatalogSlide.ProceduralShape("shp_13", 2, 151, "هالة الشفق الذهبي", "Amber Eclipse Rings"),
        CatalogSlide.ProceduralShape("shp_14", 3, 163, "نجوم الصحراء المتلألئة", "Desert Starfield"),
        CatalogSlide.ProceduralShape("shp_15", 4, 179, "طبقات الأفق الزجاجي", "Frosted Horizon Layers"),
        CatalogSlide.ProceduralShape("shp_16", 0, 193, "مثمّن النور الهندسي", "Octagram Light Pattern"),
        CatalogSlide.ProceduralShape("shp_17", 1, 211, "تدرجات الفيروز الحية", "Turquoise Silk Waves"),
        CatalogSlide.ProceduralShape("shp_18", 2, 229, "مدار السكينة الليلي", "Tranquil Night Orbit")
    )

    private fun remote(
        id: String,
        photoId: String,
        fallbackRes: Int,
        titleAr: String,
        titleEn: String,
        catAr: String,
        catEn: String
    ): CatalogSlide.RemotePhoto = CatalogSlide.RemotePhoto(
        id = id,
        url = u(photoId),
        fallbackRes = fallbackRes,
        titleAr = titleAr,
        titleEn = titleEn,
        categoryLabelAr = catAr,
        categoryLabelEn = catEn
    )

    fun countForCategories(categoriesCsv: String, includePhonePhotos: Boolean, phonePhotoCount: Int): Int {
        val cats = ScreensaverCategory.parseCsv(categoriesCsv)
        var total = 0
        if (ScreensaverCategory.NATURE in cats) total += natureSlides.size
        if (ScreensaverCategory.ANIMALS in cats) total += animalSlides.size
        if (ScreensaverCategory.SHAPES in cats) total += shapeSlides.size
        if (ScreensaverCategory.SACRED in cats) total += sacredSlides.size
        if (ScreensaverCategory.LANDMARKS in cats) total += landmarkSlides.size
        if (includePhonePhotos) total += phonePhotoCount
        return total.coerceAtLeast(5)
    }

    /**
     * Builds a Fisher-Yates shuffled non-repeating slide deck across all selected categories + optional Phone Photos.
     * Guarantees no slide repeats until every single item in the deck has been displayed!
     */
    fun buildShuffledDeck(
        categoriesCsv: String,
        sourceMode: String,
        includePhonePhotos: Boolean,
        sharedMedia: List<SharedMediaEntity>
    ): List<CatalogSlide> {
        val phonePhotos = sharedMedia
            .filter { it.isImage }
            .mapNotNull { entity ->
                val f = File(entity.localPath)
                if (f.exists()) {
                    CatalogSlide.PhonePhoto(
                        id = "phone_${entity.id}",
                        file = f,
                        titleAr = entity.fileName.substringBeforeLast('.').ifBlank { "صورة من الهاتف" },
                        titleEn = entity.fileName.substringBeforeLast('.').ifBlank { "Phone Photo" }
                    )
                } else null
            }

        if (sourceMode.equals("PHOTOS", ignoreCase = true) && phonePhotos.isNotEmpty()) {
            return phonePhotos.shuffled()
        }

        val cats = ScreensaverCategory.parseCsv(categoriesCsv)
        val pool = mutableListOf<CatalogSlide>()
        if (ScreensaverCategory.NATURE in cats) pool += natureSlides
        if (ScreensaverCategory.ANIMALS in cats) pool += animalSlides
        if (ScreensaverCategory.SHAPES in cats) pool += shapeSlides
        if (ScreensaverCategory.SACRED in cats) pool += sacredSlides
        if (ScreensaverCategory.LANDMARKS in cats) pool += landmarkSlides

        if (includePhonePhotos && !sourceMode.equals("SCENIC", ignoreCase = true)) {
            pool += phonePhotos
        }

        if (pool.isEmpty()) {
            pool += natureSlides
        }

        // True Fisher-Yates shuffle so no image repeats until the entire 10-40 minute cycle completes
        return pool.shuffled()
    }
}
