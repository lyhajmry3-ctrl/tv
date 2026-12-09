package com.example.ui.tv

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.CustomNoteEntity
import com.example.data.local.SharedMediaEntity
import com.example.data.local.TvDashboardConfig
import com.example.domain.CatalogSlide
import com.example.domain.OfoqScreensaverImageLoader
import com.example.domain.PrayerSchedule
import com.example.domain.PrayerTimeEngine
import com.example.domain.ScreensaverCatalog
import com.example.ui.components.OfoqIcons
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val builtinScreensaverAzkarAr = listOf(
    "سُبْحَانَ اللَّهِ وَبِحَمْدِهِ، سُبْحَانَ اللَّهِ الْعَظِيمِ",
    "أَلَا بِذِكْرِ اللَّهِ تَطْمَئِنُّ الْقُلُوبُ",
    "اللَّهُمَّ صَلِّ وَسَلِّمْ عَلَى نَبِيِّنَا مُحَمَّدٍ",
    "لَا حَوْلَ وَلَا قُوَّةَ إِلَّا بِاللَّهِ الْعَلِيِّ الْعَظِيمِ",
    "رَبَّنَا آتِنَا فِي الدُّنْيَا حَسَنَةً وَفِي الْآخِرَةِ حَسَنَةً"
)

private val builtinScreensaverAzkarEn = listOf(
    "Glory be to Allah and praise Him, Glory be to Allah the Supreme.",
    "Verily, in the remembrance of Allah do hearts find rest.",
    "O Allah, send peace and blessings upon our Prophet Muhammad.",
    "There is no power nor strength except through Allah.",
    "Our Lord, grant us good in this world and good in the Hereafter."
)

@Composable
fun TvCinematicScreensaver(
    config: TvDashboardConfig,
    prayerSchedule: PrayerSchedule,
    nowMillis: Long,
    notes: List<CustomNoteEntity>,
    sharedMedia: List<SharedMediaEntity>,
    onExit: () -> Unit
) {
    BackHandler { onExit() }
    val strings = LocalAppStrings.current
    val context = LocalContext.current
    val focusRequester = remember { FocusRequester() }
    val imageLoader = remember(context) { OfoqScreensaverImageLoader.get(context) }

    // Non-repeating Fisher-Yates shuffled deck across selected categories (10-40+ minutes without repetition!)
    var deckEpoch by remember { mutableIntStateOf(0) }
    val slides = remember(
        config.screensaverCategoriesCsv,
        config.screensaverSource,
        config.screensaverIncludePhonePhotos,
        sharedMedia,
        deckEpoch
    ) {
        ScreensaverCatalog.buildShuffledDeck(
            categoriesCsv = config.screensaverCategoriesCsv,
            sourceMode = config.screensaverSource,
            includePhonePhotos = config.screensaverIncludePhonePhotos,
            sharedMedia = sharedMedia
        )
    }

    var slideIndex by remember { mutableIntStateOf(0) }
    val safeSlideIndex = if (slides.isEmpty()) 0 else ((slideIndex % slides.size) + slides.size) % slides.size
    val currentSlide = slides[safeSlideIndex]
    val slideDurationSec = config.screensaverSlideSeconds.coerceIn(8, 120)

    // Silently preload the next remote HD slide into the 15MB bounded cache so crossfades are silky smooth!
    LaunchedEffect(safeSlideIndex, slides) {
        if (slides.size > 1) {
            val nextSlide = slides[(safeSlideIndex + 1) % slides.size]
            if (nextSlide is CatalogSlide.RemotePhoto) {
                val req = ImageRequest.Builder(context)
                    .data(nextSlide.url)
                    .build()
                imageLoader.enqueue(req)
            }
        }
    }

    // Auto-advance through the entire shuffled deck before reshuffling (no repeat for 10-40+ min!)
    LaunchedEffect(slides.size, slideDurationSec, safeSlideIndex) {
        delay(slideDurationSec * 1000L)
        if (safeSlideIndex + 1 >= slides.size) {
            slideIndex = 0
            deckEpoch++
        } else {
            slideIndex = safeSlideIndex + 1
        }
    }

    // Build rotating Azkar & Phone Notes ticker
    val tickerItems = remember(notes, strings.isArabic) {
        val fromPhone = notes.map { n ->
            val label = if (n.title.isNotBlank()) "${n.title}: ${n.body}" else n.body
            Pair(true, label)
        }
        val azkar = (if (strings.isArabic) builtinScreensaverAzkarAr else builtinScreensaverAzkarEn)
            .map { Pair(false, it) }
        if (fromPhone.isEmpty()) azkar else fromPhone + azkar
    }
    var tickerIndex by remember { mutableIntStateOf(0) }
    LaunchedEffect(tickerItems.size) {
        while (true) {
            delay(12_000L)
            tickerIndex = (tickerIndex + 1) % tickerItems.size.coerceAtLeast(1)
        }
    }

    // OLED Burn-In Protection: gently drift HUD position every 60 seconds within ±24dp
    var burnInStep by remember { mutableIntStateOf(0) }
    LaunchedEffect(config.screensaverBurnInProtection) {
        while (config.screensaverBurnInProtection) {
            delay(60_000L)
            burnInStep = (burnInStep + 1) % 6
        }
    }
    val shiftTargets = listOf(
        0.dp to 0.dp,
        20.dp to (-12).dp,
        (-18).dp to (-16).dp,
        24.dp to 10.dp,
        (-22).dp to 8.dp,
        10.dp to (-18).dp
    )
    val (targetShiftX, targetShiftY) = if (config.screensaverBurnInProtection) {
        shiftTargets[burnInStep % shiftTargets.size]
    } else {
        0.dp to 0.dp
    }
    val hudShiftX by animateDpAsState(targetValue = targetShiftX, animationSpec = tween(2400), label = "burn_in_x")
    val hudShiftY by animateDpAsState(targetValue = targetShiftY, animationSpec = tween(2400), label = "burn_in_y")

    // Detect Adhan arrival (within 2 minutes before or after any prayer time)
    val adhanActivePrayer = remember(prayerSchedule, nowMillis) {
        val cal = Calendar.getInstance().apply { timeInMillis = nowMillis }
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        prayerSchedule.entries.firstOrNull { entry ->
            entry.id != "sunrise" && kotlin.math.abs(nowMin - entry.minutesFromMidnight) <= 2
        }
    }

    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    val timePattern = if (config.use24HourClock) "HH:mm" else "hh:mm"
    val timeText = remember(nowMillis, config.use24HourClock) {
        SimpleDateFormat(timePattern, Locale.US).format(Date(nowMillis))
    }
    val amPmText = remember(nowMillis) {
        SimpleDateFormat("a", Locale.US).format(Date(nowMillis))
    }

    val cityDisplay = remember(config, strings.isArabic) {
        if (config.useCustomGpsLocation && config.customCityName.isNotBlank()) {
            config.customCityName
        } else {
            val c = PrayerTimeEngine.cityByKey(config.cityKey)
            if (strings.isArabic) c.nameAr else c.nameEn
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(ObsidianBg)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { ev ->
                if (ev.type == KeyEventType.KeyDown) {
                    when (ev.nativeKeyEvent.keyCode) {
                        KeyEvent.KEYCODE_DPAD_RIGHT -> {
                            slideIndex = (safeSlideIndex + 1) % slides.size.coerceAtLeast(1)
                            true
                        }
                        KeyEvent.KEYCODE_DPAD_LEFT -> {
                            slideIndex = (safeSlideIndex - 1 + slides.size) % slides.size.coerceAtLeast(1)
                            true
                        }
                        else -> {
                            onExit()
                            true
                        }
                    }
                } else {
                    false
                }
            }
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onExit
            )
            .testTag("tv_cinematic_screensaver")
    ) {
        // LAYER 1: Apple TV Ken Burns Slow-Zoom/Pan + Silky 1.8s Crossfade Backdrop
        Crossfade(
            targetState = currentSlide,
            animationSpec = tween(durationMillis = 1800),
            label = "screensaver_slide_crossfade"
        ) { slide ->
            KenBurnsSlideLayer(
                slide = slide,
                imageLoader = imageLoader,
                kenBurnsEnabled = config.screensaverKenBurns,
                durationSeconds = slideDurationSec,
                panDirectionSeed = safeSlideIndex
            )
        }

        // LAYER 2: Cinematic Radial Vignette & Smooth Bottom Scrim
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0.0f to ObsidianBg.copy(alpha = 0.28f),
                        0.45f to Color.Transparent,
                        0.72f to ObsidianBg.copy(alpha = 0.56f),
                        1.0f to ObsidianBg.copy(alpha = 0.88f)
                    )
                )
        )

        // LAYER 3: Burn-In Protected Cinematic Info HUD
        Box(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 36.dp, vertical = 28.dp)
                .offset(x = hudShiftX, y = hudShiftY)
        ) {
            // Top Bar: Category & Slide Caption Badge + Adhan Visual Alert
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = ObsidianBg.copy(alpha = 0.48f),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = if (currentSlide is CatalogSlide.PhonePhoto) OfoqIcons.Photo else OfoqIcons.Sparkle,
                            contentDescription = null,
                            tint = if (currentSlide is CatalogSlide.PhonePhoto) AccentEmerald else AccentAmber,
                            modifier = Modifier.size(16.dp)
                        )
                        val cat = if (strings.isArabic) currentSlide.categoryLabelAr else currentSlide.categoryLabelEn
                        val ttl = if (strings.isArabic) currentSlide.titleAr else currentSlide.titleEn
                        Text(
                            text = "$cat  •  $ttl  (${safeSlideIndex + 1}/${slides.size})",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White.copy(alpha = 0.92f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                // Golden Pulsing Adhan Alert Banner when Prayer Time Arrives
                if (config.screensaverShowPrayer && adhanActivePrayer != null) {
                    val pulseTransition = rememberInfiniteTransition(label = "adhan_pulse")
                    val pulseAlpha by pulseTransition.animateFloat(
                        initialValue = 0.72f,
                        targetValue = 1.0f,
                        animationSpec = infiniteRepeatable(
                            animation = tween(1100),
                            repeatMode = RepeatMode.Reverse
                        ),
                        label = "adhan_alpha"
                    )
                    val prayerName = if (strings.isArabic) adhanActivePrayer.nameAr else adhanActivePrayer.nameEn
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = AccentAmber.copy(alpha = 0.24f),
                        border = BorderStroke(1.5.dp, AccentAmber.copy(alpha = pulseAlpha)),
                        modifier = Modifier.alpha(pulseAlpha)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(22.dp))
                            Text(
                                text = if (strings.isArabic) "حان الآن موعد أذان $prayerName" else "Time for $prayerName Adhan",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }

            // Bottom Cinematic HUD Row: Clock/Weather/Prayer + Rotating Azkar/Phone Notes
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    if (config.screensaverShowClockWeather) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = timeText,
                                style = TextStyle(
                                    fontFamily = SpaceGroteskFontFamily,
                                    fontWeight = FontWeight.Light,
                                    fontSize = 78.sp,
                                    color = Color.White,
                                    shadow = Shadow(
                                        color = Color.Black.copy(alpha = 0.55f),
                                        offset = Offset(0f, 4f),
                                        blurRadius = 16f
                                    )
                                )
                            )
                            if (!config.use24HourClock) {
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = amPmText,
                                    style = MaterialTheme.typography.headlineSmall,
                                    fontFamily = SpaceGroteskFontFamily,
                                    color = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(bottom = 14.dp)
                                )
                            }
                        }

                        Text(
                            text = if (strings.isArabic) {
                                "${prayerSchedule.hijriDateAr}  •  ${prayerSchedule.gregorianDateAr}"
                            } else {
                                "${prayerSchedule.hijriDateEn}  •  ${prayerSchedule.gregorianDateEn}"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White.copy(alpha = 0.9f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.White.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.16f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(OfoqIcons.Sun, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(16.dp))
                                Text(
                                    text = "${config.cachedTempC}°C  •  ${if (strings.isArabic) config.cachedWeatherAr else config.cachedWeatherEn}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                                Text(
                                    text = "•  $cityDisplay",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = TextSecondary
                                )
                            }
                        }
                    }

                    if (config.screensaverShowPrayer) {
                        val nextP = prayerSchedule.nextPrayer
                        val remH = prayerSchedule.remainingMinutes / 60
                        val remM = prayerSchedule.remainingMinutes % 60
                        val remLabel = if (strings.isArabic) {
                            if (remH > 0) "متبقي $remH س $remM د" else "متبقي $remM دقيقة"
                        } else {
                            if (remH > 0) "in ${remH}h ${remM}m" else "in ${remM}m"
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ObsidianBg.copy(alpha = 0.55f),
                            border = BorderStroke(1.dp, AccentAmber.copy(alpha = 0.45f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(OfoqIcons.Crescent, contentDescription = null, tint = AccentAmber, modifier = Modifier.size(18.dp))
                                Text(
                                    text = if (strings.isArabic) {
                                        "الصلاة القادمة: ${nextP.nameAr} (${nextP.formattedTime(config.use24HourClock)}) • $remLabel"
                                    } else {
                                        "Next: ${nextP.nameEn} (${nextP.formattedTime(config.use24HourClock)}) • $remLabel"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AccentAmber
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.width(20.dp))

                Column(
                    horizontalAlignment = Alignment.End,
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.widthIn(max = 380.dp)
                ) {
                    if (config.screensaverShowAzkarNotes && tickerItems.isNotEmpty()) {
                        val activeTicker = tickerItems[tickerIndex % tickerItems.size]
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = ObsidianBg.copy(alpha = 0.50f),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f))
                        ) {
                            AnimatedContent(
                                targetState = activeTicker,
                                transitionSpec = { fadeIn(tween(900)) togetherWith fadeOut(tween(700)) },
                                label = "screensaver_ticker"
                            ) { (isPhoneNote, text) ->
                                Column(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(7.dp)
                                                .clip(CircleShape)
                                                .background(if (isPhoneNote) MaterialTheme.colorScheme.primary else AccentEmerald)
                                        )
                                        Text(
                                            text = if (isPhoneNote) {
                                                if (strings.isArabic) "ملاحظة من الهاتف" else "Phone Note"
                                            } else {
                                                if (strings.isArabic) "ذكر اليوم" else "Daily Dhikr"
                                            },
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (isPhoneNote) MaterialTheme.colorScheme.primary else AccentEmerald
                                        )
                                    }
                                    Text(
                                        text = text,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = Color.White.copy(alpha = 0.94f),
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = if (strings.isArabic) {
                            "◀ ▶ لتبديل الخلفية  •  أي زر للعودة"
                        } else {
                            "◀ ▶ Switch scene  •  Press any key to wake"
                        },
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White.copy(alpha = 0.55f)
                    )
                }
            }
        }
    }
}

@Composable
private fun KenBurnsSlideLayer(
    slide: CatalogSlide,
    imageLoader: coil.ImageLoader,
    kenBurnsEnabled: Boolean,
    durationSeconds: Int,
    panDirectionSeed: Int
) {
    val context = LocalContext.current
    val progress = remember(slide.id, panDirectionSeed) { Animatable(0f) }
    LaunchedEffect(slide.id, kenBurnsEnabled, durationSeconds, panDirectionSeed) {
        progress.snapTo(0f)
        if (kenBurnsEnabled) {
            progress.animateTo(
                targetValue = 1f,
                animationSpec = tween(
                    durationMillis = (durationSeconds * 1000).coerceAtLeast(8000),
                    easing = LinearEasing
                )
            )
        }
    }

    val p = progress.value
    val scale = if (kenBurnsEnabled) {
        if (panDirectionSeed % 2 == 0) 1.0f + 0.13f * p else 1.13f - 0.11f * p
    } else 1.0f

    val panDirX = if (panDirectionSeed % 3 == 0) 1f else -1f
    val panDirY = if (panDirectionSeed % 2 == 0) -1f else 1f
    val shiftX = if (kenBurnsEnabled) panDirX * 26f * (p - 0.5f) else 0f
    val shiftY = if (kenBurnsEnabled) panDirY * 14f * (p - 0.5f) else 0f

    val imageModifier = Modifier
        .fillMaxSize()
        .graphicsLayer {
            scaleX = scale
            scaleY = scale
            translationX = shiftX
            translationY = shiftY
        }

    when (slide) {
        is CatalogSlide.LocalScenic -> {
            Image(
                painter = painterResource(id = slide.drawableRes),
                contentDescription = slide.titleEn,
                contentScale = ContentScale.Crop,
                modifier = imageModifier
            )
        }
        is CatalogSlide.PhonePhoto -> {
            AsyncImage(
                model = slide.file,
                imageLoader = imageLoader,
                contentDescription = slide.titleEn,
                contentScale = ContentScale.Crop,
                modifier = imageModifier
            )
        }
        is CatalogSlide.RemotePhoto -> {
            val request = remember(slide.url, slide.fallbackRes) {
                ImageRequest.Builder(context)
                    .data(slide.url)
                    .placeholder(slide.fallbackRes)
                    .error(slide.fallbackRes)
                    .fallback(slide.fallbackRes)
                    .build()
            }
            AsyncImage(
                model = request,
                imageLoader = imageLoader,
                contentDescription = slide.titleEn,
                contentScale = ContentScale.Crop,
                modifier = imageModifier
            )
        }
        is CatalogSlide.ProceduralShape -> {
            ProceduralArtCanvas(
                styleIndex = slide.styleIndex,
                seed = slide.seed,
                progress = p,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

/**
 * 100% Offline Procedural Artistic Shapes Canvas (0 KB APK bloat, infinite smooth motion).
 */
@Composable
private fun ProceduralArtCanvas(
    styleIndex: Int,
    seed: Int,
    progress: Float,
    modifier: Modifier = Modifier
) {
    val palettes = listOf(
        Triple(Color(0xFF060B19), Color(0xFF38BDF8), Color(0xFFF59E0B)),
        Triple(Color(0xFF071318), Color(0xFF10B981), Color(0xFF38BDF8)),
        Triple(Color(0xFF12081B), Color(0xFFA855F7), Color(0xFF38BDF8)),
        Triple(Color(0xFF160D06), Color(0xFFF59E0B), Color(0xFFFB7185)),
        Triple(Color(0xFF081022), Color(0xFF60A5FA), Color(0xFF34D399))
    )
    val (bg, c1, c2) = palettes[seed % palettes.size]

    Canvas(modifier = modifier.background(bg)) {
        val w = size.width
        val h = size.height
        val cx = w * 0.5f
        val cy = h * 0.45f
        val minDim = minOf(w, h)

        drawRect(
            brush = Brush.radialGradient(
                colors = listOf(c1.copy(alpha = 0.28f), c2.copy(alpha = 0.08f), bg),
                center = Offset(cx + cos(progress * PI * 2).toFloat() * w * 0.08f, cy),
                radius = minDim * 0.95f
            )
        )

        when (styleIndex % 5) {
            0 -> {
                // Sacred Islamic Geometric Star Mandala
                val points = if (seed % 2 == 0) 8 else 12
                val rotation = progress * 0.6f
                for (layer in 1..4) {
                    val r = minDim * (0.14f * layer)
                    val path = Path()
                    for (i in 0 until points) {
                        val a = rotation + (i * 2.0 * PI / points)
                        val x = cx + cos(a).toFloat() * r
                        val y = cy + sin(a).toFloat() * r
                        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    path.close()
                    drawPath(
                        path = path,
                        color = (if (layer % 2 == 0) c1 else c2).copy(alpha = 0.55f - layer * 0.08f),
                        style = Stroke(width = 3.2f)
                    )
                    val innerPath = Path()
                    for (i in 0 until points) {
                        val a = -rotation + ((i + 0.5) * 2.0 * PI / points)
                        val x = cx + cos(a).toFloat() * r * 0.88f
                        val y = cy + sin(a).toFloat() * r * 0.88f
                        if (i == 0) innerPath.moveTo(x, y) else innerPath.lineTo(x, y)
                    }
                    innerPath.close()
                    drawPath(
                        path = innerPath,
                        color = Color.White.copy(alpha = 0.24f),
                        style = Stroke(width = 1.8f)
                    )
                }
            }
            1 -> {
                // Flowing Aurora Silk Ribbons
                for (band in 0 until 7) {
                    val path = Path()
                    val baseY = h * (0.22f + band * 0.085f)
                    for (step in 0..24) {
                        val t = step / 24f
                        val x = w * t
                        val y = baseY + sin(t * 4.5 + progress * 2.8 + band * 0.7).toFloat() * (minDim * 0.09f)
                        if (step == 0) path.moveTo(x, y) else path.lineTo(x, y)
                    }
                    drawPath(
                        path = path,
                        brush = Brush.horizontalGradient(listOf(c1.copy(alpha = 0.5f), c2.copy(alpha = 0.5f), c1.copy(alpha = 0.15f))),
                        style = Stroke(width = 6f + band * 1.4f)
                    )
                }
            }
            2 -> {
                // Glowing Orbital Rings
                for (ring in 1..6) {
                    val r = minDim * (0.08f + ring * 0.085f)
                    drawCircle(
                        color = (if (ring % 2 == 0) c1 else c2).copy(alpha = 0.42f - ring * 0.05f),
                        radius = r,
                        center = Offset(cx, cy),
                        style = Stroke(width = 2.6f)
                    )
                    val angle = progress * 2.0 * PI * (if (ring % 2 == 0) 1 else -1) + ring
                    val orbX = cx + cos(angle).toFloat() * r
                    val orbY = cy + sin(angle).toFloat() * r
                    drawCircle(color = Color.White.copy(alpha = 0.9f), radius = 5.5f, center = Offset(orbX, orbY))
                }
            }
            3 -> {
                // Deep Sky Constellation Matrix
                val pts = List(22) { idx ->
                    val hash = (idx * 37 + seed * 19) % 100
                    val x = w * ((hash % 17) / 17f * 0.86f + 0.07f) + sin(progress * 2.0 + idx).toFloat() * 14f
                    val y = h * (((idx * 29 + seed) % 13) / 13f * 0.76f + 0.08f) + cos(progress * 2.0 + idx).toFloat() * 10f
                    Offset(x, y)
                }
                for (i in pts.indices) {
                    for (j in i + 1 until pts.size) {
                        val dist = (pts[i] - pts[j]).getDistance()
                        if (dist < minDim * 0.34f) {
                            drawLine(
                                color = c1.copy(alpha = (1f - dist / (minDim * 0.34f)) * 0.38f),
                                start = pts[i],
                                end = pts[j],
                                strokeWidth = 1.6f
                            )
                        }
                    }
                    drawCircle(color = if (i % 3 == 0) c2 else Color.White, radius = 4.2f, center = pts[i])
                }
            }
            else -> {
                // Frosted Geometric Prisms & Horizon Layers
                for (i in 0 until 6) {
                    val offset = (progress - 0.5f) * 60f * (if (i % 2 == 0) 1f else -1f)
                    val path = Path().apply {
                        moveTo(0f, h * (0.35f + i * 0.1f))
                        lineTo(w * 0.45f + offset, h * (0.20f + i * 0.11f))
                        lineTo(w, h * (0.38f + i * 0.09f))
                        lineTo(w, h)
                        lineTo(0f, h)
                        close()
                    }
                    drawPath(
                        path = path,
                        color = (if (i % 2 == 0) c1 else c2).copy(alpha = 0.09f + i * 0.02f)
                    )
                }
            }
        }
    }
}
