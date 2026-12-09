package com.example.ui.tv

import android.annotation.SuppressLint
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.local.TvDashboardConfig
import com.example.service.tvRemoteTextInputTarget
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.components.tvFocusFrame
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.TextSecondary

private data class WebAppEntry(
    val titleAr: String,
    val titleEn: String,
    val subtitleAr: String,
    val subtitleEn: String,
    val url: String,
    val openExternalOnly: Boolean = false
)

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun TvWebHubScreen(
    config: TvDashboardConfig,
    isMouseActive: Boolean,
    onBack: () -> Unit,
    onToggleMouse: () -> Unit,
    onOpenExternalUrl: (String) -> Unit
) {
    val strings = LocalAppStrings.current
    var activeUrl by remember { mutableStateOf<String?>(null) }
    var customUrlInput by remember { mutableStateOf("https://m.youtube.com") }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { initialFocus.requestFocus() }
    }

    BackHandler {
        val wv = webViewRef
        if (activeUrl != null) {
            if (wv != null && wv.canGoBack()) {
                wv.goBack()
            } else {
                activeUrl = null
            }
        } else {
            onBack()
        }
    }

    val tvWebApps = remember {
        listOf(
            WebAppEntry("يوتيوب (بدون خدمات جوجل)", "YouTube Web", "مشاهدة فورية بالريموت والماوس", "Watch without Play Services", "https://m.youtube.com"),
            WebAppEntry("بحث جوجل السريع", "Google Search", "تصفح الإنترنت والبحث", "Fast web search", "https://www.google.com"),
            WebAppEntry("الجزيرة مباشر", "Al Jazeera Live", "بث الأخبار المباشر", "Live Arabic news", "https://www.aljazeera.net"),
            WebAppEntry("القرآن الكريم", "Quran.com", "تلاوة وقراءة واضحة للشاشة", "Read & listen on TV", "https://quran.com"),
            WebAppEntry("شاهد ويب", "Shahid Web", "مسلسلات وأفلام عربية", "Arabic streaming web", "https://shahid.mbc.net"),
            WebAppEntry("ويكيبيديا", "Wikipedia", "الموسوعة الحرة", "Free encyclopedia", "https://ar.wikipedia.org")
        )
    }

    val altStores = remember {
        listOf(
            WebAppEntry("Aurora Store (بديل جوجل بلاي)", "Aurora Store", "تنزيل تطبيقات Play بدون خدمات جوجل", "Open-source Play client (No GMS)", "https://auroraoss.com", true),
            WebAppEntry("F-Droid (متجر مفتوح المصدر)", "F-Droid Store", "تطبيقات آمنة ومجانية ومفتوحة", "Trusted open-source store", "https://f-droid.org", true),
            WebAppEntry("SmartTube (يوتيوب للشاشات)", "SmartTube TV", "أفضل بديل ليوتيوب على الشاشات الصينية", "Ad-free TV YouTube without GMS", "https://smarttubeapp.github.io", true),
            WebAppEntry("VLC للشاشات", "VLC Media Player", "تشغيل جميع الفيديوهات والملفات", "Universal TV video player", "https://www.videolan.org/vlc/download-android.html", true)
        )
    }

    val focusManager = LocalFocusManager.current
    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(wallpaperKey = config.wallpaperKey, scrimAlpha = 0.78f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Top Bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(
                    onClick = {
                        if (activeUrl != null) activeUrl = null else onBack()
                    },
                    modifier = Modifier
                        .focusRequester(initialFocus)
                        .tvFocusFrame(label = strings.back, shape = CircleShape)
                        .testTag("web_hub_back_btn")
                ) {
                    Icon(OfoqIcons.ArrowBack, contentDescription = strings.back, tint = Color.White)
                }
                Text(
                    text = if (strings.isArabic) "بديل خدمات جوجل وتطبيقات الويب" else "GMS-Free Web Apps & Stores",
                    style = MaterialTheme.typography.titleLarge,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                val mouseLabel = if (strings.isArabic) "الماوس" else "Mouse"
                Surface(
                    shape = RoundedCornerShape(50),
                    color = if (isMouseActive) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.1f),
                    modifier = Modifier
                        .tvFocusFrame(label = mouseLabel, shape = RoundedCornerShape(50), onClick = onToggleMouse)
                        .testTag("web_hub_mouse_toggle")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            OfoqIcons.Mouse,
                            contentDescription = "Mouse",
                            tint = if (isMouseActive) Color.Black else Color.White,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = mouseLabel,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isMouseActive) Color.Black else Color.White
                        )
                    }
                }
            }

            if (activeUrl != null) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    val submitActiveUrl = {
                        val target = if (customUrlInput.startsWith("http")) customUrlInput else "https://$customUrlInput"
                        activeUrl = target
                        webViewRef?.loadUrl(target)
                        focusManager.clearFocus()
                    }
                    OutlinedTextField(
                        value = customUrlInput,
                        onValueChange = { customUrlInput = it },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                        keyboardActions = KeyboardActions(onGo = { submitActiveUrl() }),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1f)
                            .tvRemoteTextInputTarget(
                                fieldId = "tv_web_active_url",
                                label = if (strings.isArabic) "رابط المتصفح" else "Browser URL",
                                shape = RoundedCornerShape(12.dp),
                                currentTextProvider = { customUrlInput },
                                onTextChanged = { customUrlInput = it },
                                onSubmit = submitActiveUrl
                            )
                    )
                    Button(
                        onClick = {
                            val target = if (customUrlInput.startsWith("http")) customUrlInput else "https://$customUrlInput"
                            activeUrl = target
                            webViewRef?.loadUrl(target)
                        },
                        modifier = Modifier.tvFocusFrame(label = if (strings.isArabic) "فتح" else "Go", shape = RoundedCornerShape(24.dp))
                    ) {
                        Text(if (strings.isArabic) "فتح" else "Go")
                    }
                    IconButton(
                        onClick = { webViewRef?.reload() },
                        modifier = Modifier.tvFocusFrame(label = if (strings.isArabic) "تحديث" else "Reload", shape = CircleShape)
                    ) {
                        Icon(OfoqIcons.Refresh, contentDescription = "Reload", tint = Color.White)
                    }
                }

                AndroidView(
                    factory = { ctx ->
                        WebView(ctx).apply {
                            settings.javaScriptEnabled = true
                            settings.domStorageEnabled = true
                            settings.mediaPlaybackRequiresUserGesture = false
                            settings.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                            settings.useWideViewPort = true
                            settings.loadWithOverviewMode = true
                            webViewClient = WebViewClient()
                            webChromeClient = WebChromeClient()
                            loadUrl(activeUrl!!)
                            webViewRef = this
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(bottom = 48.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(bottom = 68.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth(), isHighlighted = true) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = if (strings.isArabic) "يعمل 100% بدون خدمات جوجل بلاي (GMS-Free)" else "100% Google Play Services Independent",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AccentEmerald
                                )
                                Text(
                                    text = if (strings.isArabic) {
                                        "شغّل يوتيوب والخدمات مباشرة من تطبيقات الويب أدناه بالماوس الافتراضي، أو افتح المتاجر البديلة المفتوحة، أو أرسل ملفات APK من هاتفك عبر تبويب المشاركة."
                                    } else {
                                        "Run YouTube & web apps directly below with the Virtual Mouse, browse open-source alternative stores, or send files from your phone offline."
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = TextSecondary
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    val openEnteredUrl = {
                                        val target = if (customUrlInput.startsWith("http")) customUrlInput else "https://$customUrlInput"
                                        activeUrl = target
                                        focusManager.clearFocus()
                                    }
                                    OutlinedTextField(
                                        value = customUrlInput,
                                        onValueChange = { customUrlInput = it },
                                        singleLine = true,
                                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Go),
                                        keyboardActions = KeyboardActions(onGo = { openEnteredUrl() }),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvRemoteTextInputTarget(
                                                fieldId = "tv_web_home_url",
                                                label = if (strings.isArabic) "رابط موقع الويب" else "Website URL",
                                                shape = RoundedCornerShape(14.dp),
                                                currentTextProvider = { customUrlInput },
                                                onTextChanged = { customUrlInput = it },
                                                onSubmit = openEnteredUrl
                                            )
                                    )
                                    Button(
                                        onClick = {
                                            val target = if (customUrlInput.startsWith("http")) customUrlInput else "https://$customUrlInput"
                                            activeUrl = target
                                        },
                                        modifier = Modifier.tvFocusFrame(label = if (strings.isArabic) "تصفح" else "Open", shape = RoundedCornerShape(24.dp))
                                    ) {
                                        Icon(OfoqIcons.Globe, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(6.dp))
                                        Text(if (strings.isArabic) "تصفح" else "Open")
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = if (strings.isArabic) "تطبيقات الويب التلفزيونية السريعة" else "Instant TV Web Apps",
                            style = MaterialTheme.typography.titleLarge,
                            color = Color.White
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            tvWebApps.chunked(2).forEach { pair ->
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                    pair.forEach { entry ->
                                        val title = if (strings.isArabic) entry.titleAr else entry.titleEn
                                        GlassCard(
                                            modifier = Modifier.weight(1f),
                                            cornerRadius = 18.dp,
                                            contentPadding = 14.dp,
                                            focusLabel = title,
                                            onClick = {
                                                customUrlInput = entry.url
                                                activeUrl = entry.url
                                            }
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                                Icon(OfoqIcons.Globe, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                                Text(
                                                    text = title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (strings.isArabic) entry.subtitleAr else entry.subtitleEn,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    color = TextSecondary,
                                                    maxLines = 2,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                    }
                                    if (pair.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }

                    item {
                        Text(
                            text = if (strings.isArabic) "المتاجر البديلة لمتجر جوجل بلاي" else "Alternative Open App Stores (No GMS)",
                            style = MaterialTheme.typography.titleLarge,
                            color = AccentAmber
                        )
                    }

                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            altStores.forEach { store ->
                                val title = if (strings.isArabic) store.titleAr else store.titleEn
                                GlassCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 18.dp,
                                    contentPadding = 14.dp,
                                    focusLabel = title,
                                    onClick = { onOpenExternalUrl(store.url) }
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = title,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = Color.White
                                            )
                                            Text(
                                                text = if (strings.isArabic) store.subtitleAr else store.subtitleEn,
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = TextSecondary
                                            )
                                        }
                                        OutlinedButton(
                                            onClick = { onOpenExternalUrl(store.url) },
                                            modifier = Modifier.tvFocusFrame(
                                                label = if (strings.isArabic) "زيارة $title" else "Visit $title",
                                                shape = RoundedCornerShape(24.dp)
                                            )
                                        ) {
                                            Text(if (strings.isArabic) "زيارة" else "Visit")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
