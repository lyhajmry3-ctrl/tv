package com.example.ui.phone

import android.Manifest
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.data.local.PairedTvEntity
import com.example.network.DiscoveredTv
import com.example.network.RemoteTvSnapshot
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.AccentEmerald
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import kotlinx.coroutines.delay
import org.json.JSONObject

@Composable
fun PhoneRemoteTab(
    connectedIp: String,
    remoteSnapshot: RemoteTvSnapshot?,
    discoveredTvs: List<DiscoveredTv>,
    isScanningTvs: Boolean,
    pairedTvs: List<PairedTvEntity>,
    statusMessage: String?,
    gpsSyncStatus: String?,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    hasLocationPermission: Boolean,
    onScanTvs: () -> Unit,
    onConnectTv: (String, String?) -> Unit,
    onSendCommand: (String, JSONObject) -> Unit,
    onSyncGpsTime: () -> Unit,
    onToggleVpn: () -> Unit
) {
    val strings = LocalAppStrings.current
    var manualIp by remember(connectedIp) { mutableStateOf(connectedIp) }
    var liveTvText by remember { mutableStateOf("") }
    var liveTypingTouched by remember { mutableStateOf(false) }
    var quickNote by remember { mutableStateOf("") }
    var autoSyncedOnce by remember { mutableStateOf(false) }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            onSyncGpsTime()
        }
    }

    // Push live phone keyboard changes straight into the focused TV text box (~90ms debounce for zero lag!)
    LaunchedEffect(liveTvText, liveTypingTouched, connectedIp) {
        if (!liveTypingTouched || connectedIp.isBlank()) return@LaunchedEffect
        delay(90L)
        onSendCommand(
            "REMOTE_TEXT_INPUT",
            JSONObject().put("mode", "SET").put("text", liveTvText)
        )
    }

    // Automatically push phone GPS region & exact clock to TV once connected to a real TV
    LaunchedEffect(hasLocationPermission, remoteSnapshot != null, connectedIp) {
        if (hasLocationPermission && remoteSnapshot != null && connectedIp.isNotBlank() && !autoSyncedOnce) {
            autoSyncedOnce = true
            onSyncGpsTime()
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(bottom = 24.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // 1. Offline Local LAN Discovery & Pairing Card
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.discoveredTvs, style = MaterialTheme.typography.titleLarge, color = Color.White)
                            Text(
                                text = if (isScanningTvs) {
                                    if (strings.isArabic) "جاري مسح الشبكة المحلية للعثور على التلفاز..." else "Scanning local Wi-Fi for Ofoq TV..."
                                } else {
                                    strings.offlineReadyHint
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (isScanningTvs) AccentAmber else TextSecondary
                            )
                        }
                        if (isScanningTvs) {
                            CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        } else {
                            IconButton(onClick = onScanTvs, modifier = Modifier.testTag("scan_local_tvs_btn")) {
                                Icon(OfoqIcons.Refresh, contentDescription = strings.scanTvs, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }

                    // Auto-discovered Real TVs first, then Saved TVs, then Local Preview
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(discoveredTvs) { tv ->
                            FilterChip(
                                selected = connectedIp == tv.hostIp,
                                onClick = {
                                    manualIp = tv.hostIp
                                    onConnectTv(tv.hostIp, tv.name)
                                },
                                label = { Text("${tv.name} (${tv.hostIp})") },
                                leadingIcon = {
                                    Icon(
                                        OfoqIcons.Tv,
                                        contentDescription = null,
                                        tint = if (connectedIp == tv.hostIp) StatusOnline else MaterialTheme.colorScheme.primary
                                    )
                                }
                            )
                        }
                        items(pairedTvs.filter { it.hostIp != "127.0.0.1" }) { tv ->
                            if (discoveredTvs.none { it.hostIp == tv.hostIp }) {
                                FilterChip(
                                    selected = connectedIp == tv.hostIp,
                                    onClick = {
                                        manualIp = tv.hostIp
                                        onConnectTv(tv.hostIp, tv.tvName)
                                    },
                                    label = { Text("${tv.tvName} (${tv.hostIp})") }
                                )
                            }
                        }
                        item {
                            FilterChip(
                                selected = connectedIp == "127.0.0.1",
                                onClick = {
                                    manualIp = "127.0.0.1"
                                    onConnectTv("127.0.0.1", strings.localPreviewTv)
                                },
                                label = { Text(strings.localPreviewTv) }
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = manualIp,
                            onValueChange = { manualIp = it },
                            placeholder = { Text(strings.manualIpPlaceholder) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f).testTag("manual_ip_input")
                        )
                        Button(
                            onClick = { onConnectTv(manualIp, null) },
                            modifier = Modifier.testTag("connect_tv_btn")
                        ) {
                            Text(strings.connect)
                        }
                    }

                    if (statusMessage != null) {
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (statusMessage.startsWith("⚠")) AccentAmber else StatusOnline
                        )
                    }
                }
            }
        }

        // 1.5 Live Phone-to-TV Remote Keyboard (Instant typing into ANY focused TV text field!)
        item {
            val activeFieldName = remoteSnapshot?.activeInputFieldLabel.orEmpty()
            GlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("phone_live_tv_keyboard_card"),
                isHighlighted = activeFieldName.isNotBlank()
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            OfoqIcons.Search,
                            contentDescription = null,
                            tint = if (activeFieldName.isNotBlank()) AccentEmerald else MaterialTheme.colorScheme.primary
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isArabic) "⌨️ كيبورد التلفاز المباشر" else "⌨️ Live TV Keyboard",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (activeFieldName.isNotBlank()) {
                                    if (strings.isArabic) "✓ جاهز للكتابة مباشرة في: $activeFieldName"
                                    else "✓ Typing live into: $activeFieldName"
                                } else {
                                    if (strings.isArabic) {
                                        "حدد أي خانة كتابة في التلفاز (داخل أفق TV أو يوتيوب والمتصفح) واكتب هنا ليظهر فوراً على الشاشة!"
                                    } else {
                                        "Focus any text box on your TV (in Ofoq TV, YouTube, or Browser) and type here live!"
                                    }
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = if (activeFieldName.isNotBlank()) AccentEmerald else TextSecondary
                            )
                        }
                    }

                    val submitLiveText = {
                        onSendCommand(
                            "REMOTE_TEXT_INPUT",
                            JSONObject().put("mode", "SUBMIT").put("text", liveTvText)
                        )
                    }

                    OutlinedTextField(
                        value = liveTvText,
                        onValueChange = {
                            liveTypingTouched = true
                            liveTvText = it
                        },
                        placeholder = {
                            Text(
                                if (strings.isArabic) "اكتب هنا ليدخل النص فوراً في التلفاز..."
                                else "Type here to write directly on TV..."
                            )
                        },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { submitLiveText() }),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("phone_live_tv_keyboard_input")
                    )

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = submitLiveText,
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("phone_live_tv_keyboard_submit")
                        ) {
                            Icon(OfoqIcons.Search, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (strings.isArabic) "بحث / موافق" else "Search / Enter", maxLines = 1)
                        }
                        OutlinedButton(
                            onClick = {
                                if (liveTvText.isNotEmpty()) {
                                    liveTypingTouched = false
                                    liveTvText = liveTvText.dropLast(1)
                                }
                                onSendCommand("REMOTE_TEXT_INPUT", JSONObject().put("mode", "BACKSPACE"))
                            },
                            modifier = Modifier
                                .weight(0.85f)
                                .height(48.dp)
                                .testTag("phone_live_tv_keyboard_backspace")
                        ) {
                            Text("⌫", style = MaterialTheme.typography.titleMedium)
                        }
                        OutlinedButton(
                            onClick = {
                                liveTypingTouched = false
                                liveTvText = ""
                                onSendCommand("REMOTE_TEXT_INPUT", JSONObject().put("mode", "CLEAR"))
                            },
                            modifier = Modifier
                                .weight(0.85f)
                                .height(48.dp)
                                .testTag("phone_live_tv_keyboard_clear")
                        ) {
                            Text(if (strings.isArabic) "مسح" else "Clear", maxLines = 1)
                        }
                    }
                }
            }
        }

        // 2. Phone GPS Region, Timezone & Clock Sync to TV
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), isHighlighted = gpsSyncStatus?.startsWith("✓") == true) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            OfoqIcons.Location,
                            contentDescription = null,
                            tint = AccentEmerald,
                            modifier = Modifier.size(26.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (strings.isArabic) "تعيين المنطقة والوقت عبر GPS الهاتف" else "Sync Region & Clock via Phone GPS",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                            Text(
                                text = if (strings.isArabic) {
                                    "يقرأ موقعك ومنطقتك الزمنية وساعة الهاتف بدقة ويرسلها للتلفاز لتصحيح الساعة ومواقيت الصلاة والطقس"
                                } else {
                                    "Reads phone GPS city, timezone & exact clock and pushes them to the TV for accurate prayer times, weather & clock"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    if (!gpsSyncStatus.isNullOrBlank()) {
                        Text(
                            text = gpsSyncStatus,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (gpsSyncStatus.startsWith("✓")) StatusOnline else AccentAmber
                        )
                    }

                    Button(
                        onClick = {
                            if (hasLocationPermission) {
                                onSyncGpsTime()
                            } else {
                                locationPermissionLauncher.launch(Manifest.permission.ACCESS_COARSE_LOCATION)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("sync_gps_time_to_tv_btn")
                    ) {
                        Icon(OfoqIcons.Location, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            if (strings.isArabic) "مزامنة المنطقة والوقت للتلفاز الآن" else "Sync GPS Region & Clock Now"
                        )
                    }
                }
            }
        }

        // 3. Live Virtual Mouse Trackpad for Non-TV Apps
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), isHighlighted = isMouseActive) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(OfoqIcons.Mouse, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Text(
                                text = if (strings.isArabic) "لوحة الفأرة الافتراضية للتلفاز" else "TV Virtual Mouse Trackpad",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White
                            )
                        }
                        OutlinedButton(
                            onClick = { onSendCommand("MOUSE_TOGGLE", JSONObject()) },
                            modifier = Modifier.testTag("phone_toggle_mouse_btn")
                        ) {
                            Text(
                                if (isMouseActive) {
                                    if (strings.isArabic) "إيقاف الماوس" else "Mouse OFF"
                                } else {
                                    if (strings.isArabic) "تشغيل الماوس" else "Mouse ON"
                                }
                            )
                        }
                    }

                    // Touchpad area: drag to move TV cursor, tap to click
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(132.dp)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color.White.copy(alpha = 0.06f))
                            .border(
                                1.dp,
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                RoundedCornerShape(18.dp)
                            )
                            .pointerInput(Unit) {
                                detectTapGestures {
                                    onSendCommand("MOUSE_CLICK", JSONObject())
                                }
                            }
                            .pointerInput(Unit) {
                                detectDragGestures { change, dragAmount ->
                                    change.consume()
                                    if (kotlin.math.abs(dragAmount.x) > 1.2f || kotlin.math.abs(dragAmount.y) > 1.2f) {
                                        onSendCommand(
                                            "MOUSE_MOVE",
                                            JSONObject()
                                                .put("dx", dragAmount.x.toDouble() * 1.45)
                                                .put("dy", dragAmount.y.toDouble() * 1.45)
                                        )
                                    }
                                }
                            }
                            .testTag("phone_mouse_trackpad"),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(
                                OfoqIcons.Mouse,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                modifier = Modifier.size(28.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = if (strings.isArabic) {
                                    "حرّك إصبعك لتوجيه مؤشر التلفاز • المس للضغط"
                                } else {
                                    "Slide finger to move TV pointer • Tap to click"
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RemoteKeyButton(
                            label = if (strings.isArabic) "تمرير أعلى" else "Scroll Up",
                            icon = OfoqIcons.ArrowUp,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSendCommand("MOUSE_SCROLL", JSONObject().put("down", false))
                            }
                        )
                        RemoteKeyButton(
                            label = if (strings.isArabic) "نقر" else "Click",
                            icon = OfoqIcons.Mouse,
                            highlighted = isMouseActive,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("MOUSE_CLICK", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = if (strings.isArabic) "تمرير أسفل" else "Scroll Dn",
                            icon = OfoqIcons.ArrowDown,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSendCommand("MOUSE_SCROLL", JSONObject().put("down", true))
                            }
                        )
                    }
                }
            }
        }

        // 4. Cinema Circular D-Pad & Navigation Remote
        item {
            GlassCard(modifier = Modifier.fillMaxWidth(), isHighlighted = remoteSnapshot != null) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // Sleek D-Pad Ring — ALWAYS force LTR layout so Left arrow is physically Left & Right arrow is physically Right!
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        Box(
                            modifier = Modifier
                                .size(210.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.06f))
                                .border(1.5.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            IconButton(
                                onClick = { onSendCommand("NAV_UP", JSONObject()) },
                                modifier = Modifier.align(Alignment.TopCenter).padding(top = 8.dp).size(56.dp).testTag("remote_up")
                            ) {
                                Icon(OfoqIcons.ArrowUp, contentDescription = "Up", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            IconButton(
                                onClick = { onSendCommand("NAV_DOWN", JSONObject()) },
                                modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).size(56.dp).testTag("remote_down")
                            ) {
                                Icon(OfoqIcons.ArrowDown, contentDescription = "Down", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            IconButton(
                                onClick = { onSendCommand("NAV_LEFT", JSONObject()) },
                                modifier = Modifier.align(Alignment.CenterStart).padding(start = 8.dp).size(56.dp).testTag("remote_left")
                            ) {
                                Icon(OfoqIcons.ArrowLeft, contentDescription = "Left", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            IconButton(
                                onClick = { onSendCommand("NAV_RIGHT", JSONObject()) },
                                modifier = Modifier.align(Alignment.CenterEnd).padding(end = 8.dp).size(56.dp).testTag("remote_right")
                            ) {
                                Icon(OfoqIcons.ArrowRight, contentDescription = "Right", tint = Color.White, modifier = Modifier.size(34.dp))
                            }
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier
                                    .size(78.dp)
                                    .clip(CircleShape)
                                    .clickable { onSendCommand("NAV_OK", JSONObject()) }
                                    .testTag("remote_ok")
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Text(
                                        text = "OK",
                                        fontFamily = SpaceGroteskFontFamily,
                                        style = MaterialTheme.typography.titleLarge,
                                        color = ObsidianBg
                                    )
                                }
                            }
                        }
                    }

                    // Primary TV Navigation Keys
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RemoteKeyButton(
                            label = strings.back,
                            icon = OfoqIcons.ArrowBack,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("NAV_BACK", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = strings.home,
                            icon = OfoqIcons.Home,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("NAV_HOME", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = strings.settings,
                            icon = OfoqIcons.Settings,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("OPEN_SETTINGS", JSONObject()) }
                        )
                    }

                    // Volume Rocker Row
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RemoteKeyButton(
                            label = "- Vol",
                            icon = OfoqIcons.VolumeUp,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("VOLUME_DOWN", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = strings.mute,
                            icon = OfoqIcons.VolumeOff,
                            highlighted = remoteSnapshot?.isMuted == true,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("VOLUME_MUTE", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = "+ Vol",
                            icon = OfoqIcons.VolumeUp,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("VOLUME_UP", JSONObject()) }
                        )
                    }

                    // Extra Shortcut Row 1
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RemoteKeyButton(
                            label = strings.apps,
                            icon = OfoqIcons.Apps,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("OPEN_APPS", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = strings.media,
                            icon = OfoqIcons.Photo,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("OPEN_MEDIA", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = strings.ambientMode,
                            icon = OfoqIcons.Crescent,
                            highlighted = remoteSnapshot?.isAmbientMode == true,
                            modifier = Modifier.weight(1f),
                            onClick = {
                                onSendCommand(
                                    "SET_AMBIENT",
                                    JSONObject().put("enabled", !(remoteSnapshot?.isAmbientMode ?: false))
                                )
                            }
                        )
                    }

                    // Extra Shortcut Row 2: Web Apps Hub (No GMS) + VPN Shield
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RemoteKeyButton(
                            label = if (strings.isArabic) "تطبيقات الويب" else "Web Hub",
                            icon = OfoqIcons.Globe,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("OPEN_WEB_HUB", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = if (isVpnConnected) "VPN ON" else "VPN Shield",
                            icon = OfoqIcons.VpnShield,
                            highlighted = isVpnConnected,
                            modifier = Modifier.weight(1f),
                            onClick = onToggleVpn
                        )
                    }

                    // Extra Shortcut Row 3: Quick RAM Boost + 30m Sleep Timer
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        RemoteKeyButton(
                            label = if (strings.isArabic) "⚡ تسريع الرام" else "⚡ Boost RAM",
                            icon = OfoqIcons.Sparkle,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("BOOST_RAM", JSONObject()) }
                        )
                        RemoteKeyButton(
                            label = if (strings.isArabic) "🌙 نوم 30 د" else "🌙 Sleep 30m",
                            icon = OfoqIcons.Crescent,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("SET_SLEEP_TIMER", JSONObject().put("minutes", 30)) }
                        )
                        RemoteKeyButton(
                            label = if (strings.isArabic) "إلغاء النوم" else "Cancel Sleep",
                            icon = OfoqIcons.Close,
                            modifier = Modifier.weight(1f),
                            onClick = { onSendCommand("SET_SLEEP_TIMER", JSONObject().put("minutes", 0)) }
                        )
                    }

                    OutlinedButton(
                        onClick = { onSendCommand("SWITCH_ORIGINAL_OS", JSONObject()) },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(OfoqIcons.Swap, contentDescription = null, tint = AccentAmber)
                        Spacer(Modifier.width(8.dp))
                        Text(strings.switchToOriginalOs, color = AccentAmber)
                    }
                }
            }
        }

        // 5. Quick Keyboard Text / Message Push to TV
        item {
            GlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(strings.sendTextToTv, style = MaterialTheme.typography.titleMedium, color = Color.White)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = quickNote,
                            onValueChange = { quickNote = it },
                            placeholder = { Text(strings.noteBodyHint) },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = {
                                if (quickNote.isNotBlank()) {
                                    onSendCommand(
                                        "PUSH_NOTE",
                                        JSONObject()
                                            .put("title", if (strings.isArabic) "رسالة سريعة من الهاتف" else "Quick Phone Message")
                                            .put("body", quickNote)
                                    )
                                    quickNote = ""
                                }
                            }
                        ) {
                            Icon(OfoqIcons.Send, contentDescription = strings.send)
                        }
                    }
                }
            }
        }

        // 6. Remote Quick-Launch of TV Installed Apps
        val tvApps = remoteSnapshot?.apps.orEmpty()
        if (tvApps.isNotEmpty()) {
            item {
                GlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(strings.quickLaunchApps, style = MaterialTheme.typography.titleMedium, color = Color.White)
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(tvApps.take(15)) { (pkg, label) ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        onSendCommand("LAUNCH_APP", JSONObject().put("packageName", pkg))
                                    },
                                    label = { Text(label) },
                                    leadingIcon = { Icon(OfoqIcons.Apps, contentDescription = null, modifier = Modifier.size(16.dp)) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RemoteKeyButton(
    label: String,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false,
    onClick: () -> Unit
) {
    Surface(
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(16.dp),
        color = if (highlighted) MaterialTheme.colorScheme.primary.copy(alpha = 0.25f) else Color.White.copy(alpha = 0.08f),
        border = BorderStroke(
            1.dp,
            if (highlighted) MaterialTheme.colorScheme.primary else Color.White.copy(alpha = 0.12f)
        )
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 6.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = if (highlighted) MaterialTheme.colorScheme.primary else Color.White,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                maxLines = 1
            )
        }
    }
}
