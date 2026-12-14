package com.example.data.local

import android.view.KeyEvent
import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tv_dashboard_config")
data class TvDashboardConfig(
    @PrimaryKey val id: Int = 1,
    val tvName: String = "أفق TV - الصالة",
    val languageCode: String = "ar",
    val wallpaperKey: String = "aurora", // aurora, desert, cinema, or custom:<filePath>
    val accentKey: String = "sapphire", // sapphire, gold, emerald, crimson
    val activeSceneName: String = "المشهد السينمائي",
    val cityKey: String = "riyadh",
    val calculationMethod: String = "UMM_AL_QURA",
    val hijriOffsetDays: Int = 0,
    val isAmbientMode: Boolean = false,
    val use24HourClock: Boolean = false,
    val cachedTempC: Int = 24,
    val cachedWeatherAr: String = "صافي ومعتدل",
    val cachedWeatherEn: String = "Clear & Mild",
    val cachedWeatherUpdatedMs: Long = 0L,
    // Virtual Mouse & Remote Key Remapping
    val mouseToggleKeyCode: Int = KeyEvent.KEYCODE_MENU,
    val networkShortcutKeyCode: Int = 0,
    val mouseSpeed: Int = 3,
    // Phone GPS Location & Clock Sync
    val useCustomGpsLocation: Boolean = false,
    val customLatitude: Double = 24.7136,
    val customLongitude: Double = 46.6753,
    val customCityName: String = "",
    val customTimezoneHours: Double = 3.0,
    val clockOffsetMs: Long = 0L,
    // One-Tap VPN DNS Shield
    val vpnDnsProfile: String = "CLOUDFLARE",
    val customDnsServer: String = "1.1.1.1",
    // Cinematic Screensaver & Android DreamService
    val screensaverTimeoutMinutes: Int = 3,
    val screensaverSlideSeconds: Int = 18,
    val screensaverSource: String = "MIXED", // MIXED, SCENIC, PHOTOS
    val screensaverKenBurns: Boolean = true,
    val screensaverShowClockWeather: Boolean = true,
    val screensaverShowPrayer: Boolean = true,
    val screensaverShowAzkarNotes: Boolean = true,
    val screensaverBurnInProtection: Boolean = true,
    val screensaverCategoriesCsv: String = "NATURE,SACRED,LANDMARKS,SHAPES",
    val screensaverIncludePhonePhotos: Boolean = true,
    // TV Remote Focus Engine & Accessibility UX
    val focusStyle: String = "GLOW_ZOOM", // GLOW_ZOOM, GOLD_CRISP, NEON_CYAN
    val remoteFocusSounds: Boolean = true,
    val showRemoteGuideBar: Boolean = true,
    // Parental PIN Lock
    val parentalPinEnabled: Boolean = false,
    val parentalPinCode: String = "0000",
    val lockSettingsWithPin: Boolean = true,
    val lockOriginalOsWithPin: Boolean = true,
    // Launcher Persistence & Auto-Boot
    val autoLaunchOnBoot: Boolean = true,
    val blockOldScreensaverAndGuardWake: Boolean = true,
    // Adhan, 10-Min Pre-Adhan Reminder, Khushu Mode & Over-App Floating Alert
    val adhanAlertEnabled: Boolean = true,
    val preAdhanReminderMinutes: Int = 10,
    val khushuAutoDuckEnabled: Boolean = true,
    val floatingAdhanOverlayEnabled: Boolean = true,
    // Automatic Room-Friendly Night Dimming
    val autoNightDimEnabled: Boolean = false,
    val manualNightDimActive: Boolean = false,
    val nightDimStartHour: Int = 22,
    val nightDimEndHour: Int = 5,
    val nightDimStrength: Int = 2, // 1=Light, 2=Medium, 3=Deep
    // Automatic Morning & Evening Azkar (Visual + Spoken)
    val autoMorningEveningAzkar: Boolean = true,
    val azkarVoiceEnabled: Boolean = true,
    // Soft Ambient Cinematic Lighting
    val ambientGlowLevel: Int = 2, // 0=Off, 1=Subtle, 2=Cinematic, 3=Rich
    val ambientGlowAnimated: Boolean = true,
    // YouTube & TV Ad-Free Guard
    val ytAdAutoSkipEnabled: Boolean = true,
    val ytAdAutoMuteEnabled: Boolean = true,
    val dnsLocalAdBlockEnabled: Boolean = true,
    // In-App GitHub Releases Auto-Updater
    val githubUpdateRepo: String = "",
    val autoCheckUpdates: Boolean = true,
    // Optional Free Personal Gemini API Key (for GitHub-built APKs without Firebase)
    val userGeminiApiKey: String = ""
)

@Entity(tableName = "widget_configs")
data class WidgetConfigEntity(
    @PrimaryKey val widgetId: String,
    val enabled: Boolean = true,
    val sortOrder: Int = 0
)

@Entity(tableName = "custom_notes")
data class CustomNoteEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val body: String,
    val isPhoneNote: Boolean = true,
    val isPinned: Boolean = true,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "app_preferences")
data class AppPreferenceEntity(
    @PrimaryKey val packageName: String,
    val isFavorite: Boolean = false,
    val isHidden: Boolean = false,
    val isLocked: Boolean = false
)

@Entity(tableName = "daily_schedules")
data class DailyScheduleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val timeSlot: String,
    val sceneTitle: String,
    val description: String,
    val accentKey: String = "sapphire",
    val wallpaperKey: String = "aurora",
    val widgetsCsv: String = "PRAYER,CLOCK_WEATHER,APPS,DEVICE,AZKAR_NOTES,MEDIA"
)

@Entity(tableName = "paired_tvs")
data class PairedTvEntity(
    @PrimaryKey val hostIp: String,
    val tvName: String,
    val port: Int = 8765,
    val lastConnectedMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "shared_media")
data class SharedMediaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val fileName: String,
    val localPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val receivedAtMs: Long = System.currentTimeMillis()
) {
    val isImage: Boolean
        get() = mimeType.startsWith("image/", ignoreCase = true) ||
            fileName.lowercase().let {
                it.endsWith(".jpg") || it.endsWith(".jpeg") || it.endsWith(".png") || it.endsWith(".webp")
            }

    val isVideo: Boolean
        get() = mimeType.startsWith("video/", ignoreCase = true) ||
            fileName.lowercase().let {
                it.endsWith(".mp4") || it.endsWith(".mkv") || it.endsWith(".webm")
            }
}
