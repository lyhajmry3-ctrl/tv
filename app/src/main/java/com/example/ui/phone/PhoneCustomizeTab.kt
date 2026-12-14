package com.example.ui.phone

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.OfoqIcons
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyScheduleEntity
import com.example.data.local.TvDashboardConfig
import com.example.data.local.WidgetConfigEntity
import com.example.domain.PrayerTimeEngine
import com.example.domain.ScreensaverCatalog
import com.example.domain.ScreensaverCategory
import com.example.network.RemoteTvSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.components.wallpaperDrawableForKey
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.OfoqAccent
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import com.example.ui.tv.widgetDisplayName
import org.json.JSONObject

@Composable
fun PhoneCustomizeTab(
    config: TvDashboardConfig,
    widgets: List<WidgetConfigEntity>,
    remoteSnapshot: RemoteTvSnapshot?,
    schedules: List<DailyScheduleEntity>,
    onSendCommand: (String, JSONObject) -> Unit,
    onApplySchedule: (DailyScheduleEntity) -> Unit
) {
    val strings = LocalAppStrings.current
    var noteTitle by remember { mutableStateOf("") }
    var noteBody by remember { mutableStateOf("") }

    val activeWallpaper = remoteSnapshot?.wallpaperKey ?: config.wallpaperKey
    val activeAccent = remoteSnapshot?.accentKey ?: config.accentKey
    val activeLang = remoteSnapshot?.languageCode ?: config.languageCode
    val activeCity = remoteSnapshot?.cityKey ?: config.cityKey
    val activeAmbient = remoteSnapshot?.isAmbientMode ?: config.isAmbientMode
    val activeSsTimeout = remoteSnapshot?.screensaverTimeoutMinutes ?: config.screensaverTimeoutMinutes
    val activeSsSlideSec = remoteSnapshot?.screensaverSlideSeconds ?: config.screensaverSlideSeconds
    val activeSsCatsCsv = remoteSnapshot?.screensaverCategoriesCsv ?: config.screensaverCategoriesCsv
    val activeSsPhonePhotos = remoteSnapshot?.screensaverIncludePhonePhotos ?: config.screensaverIncludePhonePhotos
    val activeSsKenBurns = remoteSnapshot?.screensaverKenBurns ?: config.screensaverKenBurns
    val activeSsBurnIn = remoteSnapshot?.screensaverBurnInProtection ?: config.screensaverBurnInProtection
    val activeGithubRepo = remoteSnapshot?.githubUpdateRepo?.ifBlank { config.githubUpdateRepo } ?: config.githubUpdateRepo
    val activeGuardWake = remoteSnapshot?.blockOldScreensaverAndGuardWake ?: config.blockOldScreensaverAndGuardWake
    val activeAdhanOn = remoteSnapshot?.adhanAlertEnabled ?: config.adhanAlertEnabled
    val activePreAdhanMins = remoteSnapshot?.preAdhanReminderMinutes ?: config.preAdhanReminderMinutes
    val activeKhushu = remoteSnapshot?.khushuAutoDuckEnabled ?: config.khushuAutoDuckEnabled
    val activeFloatOverlay = remoteSnapshot?.floatingAdhanOverlayEnabled ?: config.floatingAdhanOverlayEnabled
    val activeAutoNightDim = remoteSnapshot?.autoNightDimEnabled ?: config.autoNightDimEnabled
    val activeManualNightDim = remoteSnapshot?.manualNightDimActive ?: config.manualNightDimActive
    val activeNightStrength = remoteSnapshot?.nightDimStrength ?: config.nightDimStrength
    val activeAutoAzkar = remoteSnapshot?.autoMorningEveningAzkar ?: config.autoMorningEveningAzkar
    val activeAzkarVoice = remoteSnapshot?.azkarVoiceEnabled ?: config.azkarVoiceEnabled
    val activeAudioPlaying = remoteSnapshot?.isSpiritualAudioPlaying ?: false
    val activeGlowLevel = remoteSnapshot?.ambientGlowLevel ?: config.ambientGlowLevel
    val activeGlowAnimated = remoteSnapshot?.ambientGlowAnimated ?: config.ambientGlowAnimated
    val activeYtAutoSkip = remoteSnapshot?.ytAdAutoSkipEnabled ?: config.ytAdAutoSkipEnabled
    val activeYtAutoMute = remoteSnapshot?.ytAdAutoMuteEnabled ?: config.ytAdAutoMuteEnabled
    val activeDnsLocalBlock = remoteSnapshot?.dnsLocalAdBlockEnabled ?: config.dnsLocalAdBlockEnabled
    val activeYtAdsSkipped = remoteSnapshot?.ytAdsSkippedCount ?: 0L
    val activeVpnAdsBlocked = remoteSnapshot?.vpnAdsBlockedCount ?: 0L
    val activeSmartTubeInstalled = remoteSnapshot?.isSmartTubeInstalled ?: false
    val activeUpdateAvailableTag = remoteSnapshot?.updateAvailableTag.orEmpty()
    var phoneGithubRepoInput by rememberSaveable { mutableStateOf(activeGithubRepo) }
    LaunchedEffect(activeGithubRepo) {
        if (activeGithubRepo.isNotBlank() && phoneGithubRepoInput.isBlank()) {
            phoneGithubRepoInput = activeGithubRepo
        }
    }

    val effectiveWidgets: List<Pair<String, Boolean>> = if (remoteSnapshot != null && remoteSnapshot.widgets.isNotEmpty()) {
        remoteSnapshot.widgets
    } else {
        widgets.sortedBy { it.sortOrder }.map { it.widgetId to it.enabled }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Live TV Widgets Toggle & Reorder (Offline LAN)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(strings.widgetsVisibility, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    effectiveWidgets.forEachIndexed { idx, (widgetId, isEnabled) ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = widgetDisplayName(widgetId, strings),
                                style = MaterialTheme.typography.bodyLarge,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                enabled = idx > 0,
                                onClick = {
                                    onSendCommand(
                                        "MOVE_WIDGET",
                                        JSONObject().put("widgetId", widgetId).put("moveUp", true)
                                    )
                                }
                            ) {
                                Icon(OfoqIcons.ArrowUp, contentDescription = "Move Up", tint = if (idx > 0) Color.White else TextSecondary)
                            }
                            IconButton(
                                enabled = idx < effectiveWidgets.lastIndex,
                                onClick = {
                                    onSendCommand(
                                        "MOVE_WIDGET",
                                        JSONObject().put("widgetId", widgetId).put("moveUp", false)
                                    )
                                }
                            ) {
                                Icon(OfoqIcons.ArrowDown, contentDescription = "Move Down", tint = if (idx < effectiveWidgets.lastIndex) Color.White else TextSecondary)
                            }
                            Switch(
                                checked = isEnabled,
                                onCheckedChange = { enabled ->
                                    onSendCommand(
                                        "TOGGLE_WIDGET",
                                        JSONObject().put("widgetId", widgetId).put("enabled", enabled)
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        // 2. Push Custom Note to TV
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(OfoqIcons.Add, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(strings.addNoteToTv, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    OutlinedTextField(
                        value = noteTitle,
                        onValueChange = { noteTitle = it },
                        placeholder = { Text(strings.noteTitleHint) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("phone_note_title_input")
                    )
                    OutlinedTextField(
                        value = noteBody,
                        onValueChange = { noteBody = it },
                        placeholder = { Text(strings.noteBodyHint) },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("phone_note_body_input")
                    )
                    Button(
                        onClick = {
                            if (noteBody.isNotBlank()) {
                                onSendCommand(
                                    "PUSH_NOTE",
                                    JSONObject()
                                        .put("title", noteTitle.ifBlank { if (strings.isArabic) "ملاحظة من الهاتف" else "Phone Note" })
                                        .put("body", noteBody)
                                )
                                noteTitle = ""
                                noteBody = ""
                            }
                        },
                        modifier = Modifier.fillMaxWidth().testTag("push_note_to_tv_btn")
                    ) {
                        Text(strings.pushToTv)
                    }
                }
            }
        }

        // 3. Wallpapers, Accent, Language & Prayer City
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(strings.displayAndLook, style = MaterialTheme.typography.titleLarge, color = Color.White)

                    val wallpapers = listOf(
                        Triple("arch", "معمار أندلسي", "Andalusian"),
                        Triple("ocean", "شاطئ القمر", "Moon Ocean"),
                        Triple("aurora", "شفق الجبال", "Aurora"),
                        Triple("desert", "صحراء ليلية", "Desert"),
                        Triple("cinema", "زجاج سينمائي", "Cinema")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(wallpapers) { (key, ar, en) ->
                            val selected = activeWallpaper == key
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(114.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        if (selected) 2.dp else 1.dp,
                                        if (selected) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.14f),
                                        RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        onSendCommand("SET_WALLPAPER", JSONObject().put("wallpaperKey", key))
                                    }
                                    .padding(6.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = wallpaperDrawableForKey(key)),
                                    contentDescription = if (strings.isArabic) ar else en,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(58.dp).clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(if (strings.isArabic) ar else en, style = MaterialTheme.typography.labelMedium, color = Color.White)
                            }
                        }
                    }

                    Text(
                        text = if (strings.isArabic) "8 ثيمات سينمائية داكنة متكاملة:" else "8 Dark Cinematic Themes:",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(OfoqAccent.entries) { accent ->
                            val isSelected = activeAccent.equals(accent.key, ignoreCase = true)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier
                                    .width(108.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(accent.bgElevated)
                                    .border(
                                        width = if (isSelected) 2.dp else 1.dp,
                                        color = if (isSelected) accent.primary else Color.White.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(14.dp)
                                    )
                                    .clickable {
                                        onSendCommand("SET_ACCENT", JSONObject().put("accentKey", accent.key))
                                    }
                                    .padding(horizontal = 8.dp, vertical = 9.dp)
                                    .testTag("phone_theme_swatch_${accent.key}")
                            ) {
                                Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Box(Modifier.size(16.dp).clip(CircleShape).background(accent.primary))
                                    Box(Modifier.size(11.dp).clip(CircleShape).background(accent.secondary))
                                    Box(
                                        Modifier
                                            .size(11.dp)
                                            .clip(CircleShape)
                                            .background(accent.bgDeep)
                                            .border(1.dp, Color.White.copy(alpha = 0.25f), CircleShape)
                                    )
                                }
                                Text(
                                    text = if (strings.isArabic) accent.labelAr else accent.labelEn,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) accent.primary else Color.White,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    Text(
                        text = if (strings.isArabic) "شدة الإضاءة المحيطية الخافتة:" else "Soft Ambient Lighting:",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val glowOpts = listOf(
                            0 to if (strings.isArabic) "إيقاف" else "Off",
                            1 to if (strings.isArabic) "هادئة" else "Subtle",
                            2 to if (strings.isArabic) "سينمائية" else "Cinematic",
                            3 to if (strings.isArabic) "غنية" else "Rich"
                        )
                        items(glowOpts) { (lvl, lbl) ->
                            FilterChip(
                                selected = activeGlowLevel == lvl,
                                onClick = {
                                    onSendCommand("UPDATE_AMBIENT_LIGHTING", JSONObject().put("ambientGlowLevel", lvl))
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (strings.isArabic) "حركة بطيئة ناعمة للإضاءة المحيطية" else "Slow Breathing Ambient Glow",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeGlowAnimated,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_AMBIENT_LIGHTING", JSONObject().put("ambientGlowAnimated", v))
                            }
                        )
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        FilterChip(
                            selected = activeLang == "ar",
                            onClick = { onSendCommand("SET_LANGUAGE", JSONObject().put("language", "ar")) },
                            label = { Text("العربية") }
                        )
                        FilterChip(
                            selected = activeLang == "en",
                            onClick = { onSendCommand("SET_LANGUAGE", JSONObject().put("language", "en")) },
                            label = { Text("English") }
                        )
                    }

                    Text(strings.city, style = MaterialTheme.typography.labelLarge, color = TextSecondary)
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(PrayerTimeEngine.cities) { city ->
                            FilterChip(
                                selected = activeCity == city.key,
                                onClick = { onSendCommand("SET_PRAYER_CITY", JSONObject().put("cityKey", city.key)) },
                                label = { Text(if (strings.isArabic) city.nameAr else city.nameEn) }
                            )
                        }
                    }
                }
            }
        }

        // 3.5 Remote TV Cinematic Screensaver Controls (Offline LAN)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber)
                            Text(
                                text = if (strings.isArabic) "شاشة التوقف السينمائية" else "TV Screensaver",
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White
                            )
                        }
                        OutlinedButton(
                            onClick = {
                                onSendCommand("SET_AMBIENT", JSONObject().put("enabled", !activeAmbient))
                            }
                        ) {
                            Text(
                                if (activeAmbient) {
                                    if (strings.isArabic) "إيقاف" else "Stop"
                                } else {
                                    if (strings.isArabic) "تشغيل الآن" else "Start Now"
                                }
                            )
                        }
                    }

                    Text(
                        text = if (strings.isArabic) "مدة الخمول قبل التشغيل التلقائي:" else "Auto-idle timeout:",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0, 1, 3, 5, 10, 15)) { mins ->
                            FilterChip(
                                selected = activeSsTimeout == mins,
                                onClick = {
                                    onSendCommand("UPDATE_SCREENSAVER", JSONObject().put("timeoutMinutes", mins))
                                },
                                label = {
                                    Text(
                                        if (mins == 0) {
                                            if (strings.isArabic) "إيقاف" else "Off"
                                        } else {
                                            if (strings.isArabic) "$mins د" else "${mins}m"
                                        }
                                    )
                                }
                            )
                        }
                    }

                    val selectedCats = ScreensaverCategory.parseCsv(activeSsCatsCsv)
                    val totalSlides = ScreensaverCatalog.countForCategories(
                        categoriesCsv = activeSsCatsCsv,
                        includePhonePhotos = activeSsPhonePhotos,
                        phonePhotoCount = 0
                    )
                    val estMin = ((totalSlides * activeSsSlideSec) / 60).coerceAtLeast(1)

                    Text(
                        text = if (strings.isArabic) {
                            "قوائم الصور بدون تكرار ($totalSlides خلفية ≈ $estMin دقيقة):"
                        } else {
                            "Non-Repeating Galleries ($totalSlides slides ≈ ${estMin}m):"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentAmber
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(ScreensaverCategory.entries) { cat ->
                            val isSelected = cat in selectedCats
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    val next = if (isSelected && selectedCats.size > 1) selectedCats - cat else selectedCats + cat
                                    onSendCommand(
                                        "UPDATE_SCREENSAVER",
                                        JSONObject().put("categoriesCsv", ScreensaverCategory.toCsv(next))
                                    )
                                },
                                label = { Text(if (strings.isArabic) cat.labelAr else cat.labelEn) }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (strings.isArabic) "دمج صور الهاتف ضمن شاشة التوقف" else "Include Shared Phone Photos",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeSsPhonePhotos,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_SCREENSAVER", JSONObject().put("includePhonePhotos", v))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (strings.isArabic) "حركة تقريب سينمائية (Ken Burns)" else "Ken Burns Slow Motion",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeSsKenBurns,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_SCREENSAVER", JSONObject().put("kenBurns", v))
                            }
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (strings.isArabic) "حماية الشاشة من الاحتراق" else "Burn-In Protection Shift",
                            style = MaterialTheme.typography.bodyLarge,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeSsBurnIn,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_SCREENSAVER", JSONObject().put("burnInProtection", v))
                            }
                        )
                    }
                }
            }
        }

        // 4. Smart Daily Schedules (Generated by AI Director)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(OfoqIcons.Sparkle, contentDescription = null, tint = AccentAmber)
                        Text(strings.dailySchedules, style = MaterialTheme.typography.titleLarge, color = Color.White)
                    }
                    if (schedules.isEmpty()) {
                        Text(strings.noSchedulesYet, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                    } else {
                        schedules.forEach { schedule ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .background(Color.White.copy(alpha = 0.06f))
                                    .padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("${schedule.timeSlot} • ${schedule.sceneTitle}", style = MaterialTheme.typography.titleMedium, color = AccentAmber)
                                    Text(schedule.description, style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
                                }
                                OutlinedButton(onClick = { onApplySchedule(schedule) }) {
                                    Text(if (strings.isArabic) "تفعيل" else "Apply")
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4B. Remote TV Adhan, 10-Min Reminder, Khushu, Azkar, Night Dimming & Wake Guard
        item {
            GlassCard(modifier = Modifier.fillMaxWidth().testTag("phone_spiritual_comfort_card")) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber)
                        Text(
                            text = if (strings.isArabic) "الأذان، الأذكار والراحة الليلية للتلفاز" else "TV Adhan, Azkar & Night Comfort",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }

                    @Composable
                    fun RemoteToggleRow(label: String, checked: Boolean, key: String) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = checked,
                                onCheckedChange = { v ->
                                    onSendCommand("UPDATE_SPIRITUAL_SETTINGS", JSONObject().put(key, v))
                                }
                            )
                        }
                    }

                    RemoteToggleRow(
                        label = if (strings.isArabic) "منع شاشة التوقف القديمة وإعادة فتح أفق TV عند الاستيقاظ" else "Block Old Screensaver & Reopen on Wake",
                        checked = activeGuardWake,
                        key = "blockOldScreensaverAndGuardWake"
                    )
                    RemoteToggleRow(
                        label = if (strings.isArabic) "تنبيه الأذان الصوتي العربي عند وقت الصلاة" else "Arabic Voice Adhan Alert",
                        checked = activeAdhanOn,
                        key = "adhanAlertEnabled"
                    )

                    Text(
                        text = if (strings.isArabic) "التذكير قبل الأذان:" else "Pre-Adhan Reminder:",
                        style = MaterialTheme.typography.labelLarge,
                        color = TextSecondary
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(listOf(0, 5, 10, 15, 20)) { mins ->
                            val lbl = if (mins == 0) {
                                if (strings.isArabic) "إيقاف" else "Off"
                            } else {
                                if (strings.isArabic) "$mins د" else "${mins}m"
                            }
                            FilterChip(
                                selected = activePreAdhanMins == mins,
                                onClick = {
                                    onSendCommand(
                                        "UPDATE_SPIRITUAL_SETTINGS",
                                        JSONObject().put("preAdhanReminderMinutes", mins)
                                    )
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    RemoteToggleRow(
                        label = if (strings.isArabic) "وضع الخشوع (خفض الصوت تلقائياً + دعاء بعد الأذان)" else "Auto Khushu Mode (Duck Audio + Duaa)",
                        checked = activeKhushu,
                        key = "khushuAutoDuckEnabled"
                    )
                    RemoteToggleRow(
                        label = if (strings.isArabic) "ظهور التنبيه فوق التطبيقات (مثل يوتيوب)" else "Floating Alert Over YouTube & Apps",
                        checked = activeFloatOverlay,
                        key = "floatingAdhanOverlayEnabled"
                    )
                    RemoteToggleRow(
                        label = if (strings.isArabic) "أذكار الصباح والمساء التلقائية" else "Auto Morning & Evening Azkar",
                        checked = activeAutoAzkar,
                        key = "autoMorningEveningAzkar"
                    )
                    RemoteToggleRow(
                        label = if (strings.isArabic) "قراءة صوتية تلقائية للأذكار" else "Spoken Azkar Audio",
                        checked = activeAzkarVoice,
                        key = "azkarVoiceEnabled"
                    )
                    RemoteToggleRow(
                        label = if (strings.isArabic) "تعتيم ليلي تلقائي للغرفة (10م – 5ف)" else "Auto Night Dimming (22:00 – 05:00)",
                        checked = activeAutoNightDim,
                        key = "autoNightDimEnabled"
                    )
                    RemoteToggleRow(
                        label = if (strings.isArabic) "تفعيل التعتيم الليلي الآن" else "Night Comfort Dimming Now",
                        checked = activeManualNightDim,
                        key = "manualNightDimActive"
                    )

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        val strengths = listOf(
                            1 to if (strings.isArabic) "تعتيم خفيف" else "Light",
                            2 to if (strings.isArabic) "تعتيم متوسط" else "Medium",
                            3 to if (strings.isArabic) "تعتيم عميق" else "Deep"
                        )
                        items(strengths) { (lvl, lbl) ->
                            FilterChip(
                                selected = activeNightStrength == lvl,
                                onClick = {
                                    onSendCommand(
                                        "UPDATE_SPIRITUAL_SETTINGS",
                                        JSONObject().put("nightDimStrength", lvl)
                                    )
                                },
                                label = { Text(lbl) }
                            )
                        }
                    }

                    // Instant Test & Playback Row
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onSendCommand("TEST_PRE_ADHAN", JSONObject()) },
                            modifier = Modifier.weight(1f).testTag("phone_test_pre_adhan_btn")
                        ) {
                            Text(if (strings.isArabic) "تجربة التذكير" else "Test 10m", maxLines = 1)
                        }
                        Button(
                            onClick = { onSendCommand("TEST_ADHAN", JSONObject()) },
                            modifier = Modifier.weight(1f).testTag("phone_test_adhan_btn")
                        ) {
                            Text(if (strings.isArabic) "تجربة الأذان" else "Test Adhan", maxLines = 1)
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { onSendCommand("PLAY_AZKAR", JSONObject().put("period", "MORNING")) },
                            modifier = Modifier.weight(1f).testTag("phone_play_morning_azkar_btn")
                        ) {
                            Text(if (strings.isArabic) "أذكار الصباح" else "Morning", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = { onSendCommand("PLAY_AZKAR", JSONObject().put("period", "EVENING")) },
                            modifier = Modifier.weight(1f).testTag("phone_play_evening_azkar_btn")
                        ) {
                            Text(if (strings.isArabic) "أذكار المساء" else "Evening", maxLines = 1)
                        }
                    }
                    if (activeAudioPlaying) {
                        OutlinedButton(
                            onClick = { onSendCommand("STOP_SPIRITUAL_AUDIO", JSONObject()) },
                            modifier = Modifier.fillMaxWidth().testTag("phone_stop_spiritual_audio_btn")
                        ) {
                            Text(if (strings.isArabic) "إيقاف الصوت والإشعار على التلفاز" else "Stop TV Audio & Alert")
                        }
                    }
                }
            }
        }

        // 4.5 Remote YouTube & TV Ad-Free Guard (3 Layers)
        item {
            GlassCard(
                modifier = Modifier.fillMaxWidth().testTag("phone_youtube_adguard_card"),
                isHighlighted = activeYtAutoSkip || activeSmartTubeInstalled
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(OfoqIcons.VpnShield, contentDescription = null, tint = AccentEmerald)
                        Text(
                            text = if (strings.isArabic) "التخلص من إعلانات يوتيوب للتلفاز" else "TV YouTube & Ad-Free Guard",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Text(
                        text = if (strings.isArabic) {
                            "إعلانات يوتيوب المتخطاة: $activeYtAdsSkipped  •  إعلانات DNS المحجوبة: $activeVpnAdsBlocked"
                        } else {
                            "YouTube ads skipped: $activeYtAdsSkipped  •  DNS ads blocked: $activeVpnAdsBlocked"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = AccentEmerald
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (strings.isArabic) "تخطي إعلانات يوتيوب الرسمي تلقائياً" else "Auto-Skip Official YouTube Ads",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeYtAutoSkip,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_AD_GUARD", JSONObject().put("ytAdAutoSkipEnabled", v))
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (strings.isArabic) "كتم صوت إعلان يوتيوب تلقائياً" else "Auto-Mute YouTube Ads",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeYtAutoMute,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_AD_GUARD", JSONObject().put("ytAdAutoMuteEnabled", v))
                            }
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (strings.isArabic) "حظر محلي فوري لنطاقات الإعلانات في DNS" else "Instant Local DNS Ad-Blocker",
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color.White,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(
                            checked = activeDnsLocalBlock,
                            onCheckedChange = { v ->
                                onSendCommand("UPDATE_AD_GUARD", JSONObject().put("dnsLocalAdBlockEnabled", v))
                            }
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = { onSendCommand("LAUNCH_OR_INSTALL_SMARTTUBE", JSONObject()) },
                            modifier = Modifier.weight(1f).testTag("phone_smarttube_btn")
                        ) {
                            Text(
                                text = if (activeSmartTubeInstalled) {
                                    if (strings.isArabic) "▶ فتح SmartTube" else "▶ Open SmartTube"
                                } else {
                                    if (strings.isArabic) "⬇ تثبيت SmartTube" else "⬇ Install SmartTube"
                                },
                                maxLines = 1
                            )
                        }
                        OutlinedButton(
                            onClick = { onSendCommand("SET_ADGUARD_DNS_PROFILE", JSONObject()) },
                            modifier = Modifier.weight(1f).testTag("phone_adguard_dns_btn")
                        ) {
                            Text(if (strings.isArabic) "ضبط AdGuard DNS" else "Set AdGuard DNS", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 5. Remote TV Auto-Update Repository Setup (GitHub Releases)
        item {
            GlassCard(modifier = Modifier.fillMaxWidth().testTag("phone_github_updater_card")) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(OfoqIcons.Refresh, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = if (strings.isArabic) "رابط التحديث التلقائي للتلفاز (GitHub)" else "TV Auto-Update Repo (GitHub)",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }
                    Text(
                        text = if (strings.isArabic) {
                            "اكتب أو الصق اسم مستودع GitHub هنا (مثل username/repo) واحفظه مباشرة على التلفاز بدون الحاجة لكتابته بالريموت."
                        } else {
                            "Paste your GitHub repository (e.g. username/repo) here to save it directly on the TV."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    if (activeGithubRepo.isNotBlank()) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(OfoqIcons.CheckCircle, contentDescription = null, tint = StatusOnline, modifier = Modifier.size(16.dp))
                            Text(
                                text = if (strings.isArabic) "المحفوظ في التلفاز: $activeGithubRepo" else "Saved on TV: $activeGithubRepo",
                                style = MaterialTheme.typography.labelLarge,
                                color = StatusOnline
                            )
                        }
                    }
                    val sendRepo = {
                        if (phoneGithubRepoInput.isNotBlank()) {
                            onSendCommand("SET_GITHUB_REPO", JSONObject().put("repo", phoneGithubRepoInput.trim()))
                        }
                    }
                    OutlinedTextField(
                        value = phoneGithubRepoInput,
                        onValueChange = { phoneGithubRepoInput = it },
                        placeholder = { Text("username/repo") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false),
                        keyboardActions = KeyboardActions(onDone = { sendRepo() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().testTag("phone_github_repo_input")
                    )
                    if (activeUpdateAvailableTag.isNotBlank()) {
                        Button(
                            onClick = { onSendCommand("DOWNLOAD_INSTALL_UPDATE", JSONObject()) },
                            modifier = Modifier.fillMaxWidth().testTag("phone_install_tv_update_now_btn")
                        ) {
                            Text(
                                if (strings.isArabic) "🚀 يوجد تحديث جديد ($activeUpdateAvailableTag) — تثبيت الآن على التلفاز"
                                else "🚀 Update Available ($activeUpdateAvailableTag) — Install on TV Now"
                            )
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        Button(
                            onClick = sendRepo,
                            modifier = Modifier.weight(1f).testTag("phone_save_github_repo_btn")
                        ) {
                            Text(if (strings.isArabic) "حفظ على التلفاز" else "Save on TV")
                        }
                        OutlinedButton(
                            onClick = {
                                val payload = JSONObject()
                                if (phoneGithubRepoInput.isNotBlank()) {
                                    payload.put("repo", phoneGithubRepoInput.trim())
                                }
                                onSendCommand("CHECK_APP_UPDATES", payload)
                            },
                            modifier = Modifier.weight(1f).testTag("phone_check_tv_updates_btn")
                        ) {
                            Icon(OfoqIcons.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (strings.isArabic) "فحص التحديث" else "Check Now")
                        }
                    }
                }
            }
        }
    }
}
