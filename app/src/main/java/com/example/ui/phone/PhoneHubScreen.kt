package com.example.ui.phone

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import com.example.ui.components.OfoqIcons
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.local.DailyScheduleEntity
import com.example.data.local.PairedTvEntity
import com.example.data.local.TvDashboardConfig
import com.example.data.local.WidgetConfigEntity
import com.example.network.DiscoveredTv
import com.example.network.RemoteTvSnapshot
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.ObsidianBg
import com.example.ui.theme.ObsidianBgElevated
import com.example.ui.theme.StatusOnline
import com.example.ui.theme.TextSecondary
import com.example.ui.viewmodel.AiChatMessage
import com.example.ui.viewmodel.AiUiState
import com.example.ui.viewmodel.AppMode
import com.example.ui.viewmodel.PhoneTab
import com.example.ui.viewmodel.TransferLogItem
import org.json.JSONObject

@Composable
fun PhoneHubScreen(
    config: TvDashboardConfig,
    widgets: List<WidgetConfigEntity>,
    schedules: List<DailyScheduleEntity>,
    activeTab: PhoneTab,
    connectedIp: String,
    remoteSnapshot: RemoteTvSnapshot?,
    discoveredTvs: List<DiscoveredTv>,
    isScanningTvs: Boolean,
    pairedTvs: List<PairedTvEntity>,
    remoteStatusMessage: String?,
    gpsSyncStatus: String?,
    isMouseActive: Boolean,
    isVpnConnected: Boolean,
    hasLocationPermission: Boolean,
    isUploadingFile: Boolean,
    transferLogs: List<TransferLogItem>,
    aiState: AiUiState,
    aiMessages: List<AiChatMessage>,
    userGeminiApiKey: String,
    isFirebaseAiAvailable: Boolean,
    onSelectTab: (PhoneTab) -> Unit,
    onSwitchAppMode: (AppMode) -> Unit,
    onScanTvs: () -> Unit,
    onConnectTv: (String, String?) -> Unit,
    onSendCommand: (String, JSONObject) -> Unit,
    onSyncGpsTime: () -> Unit,
    onToggleVpn: () -> Unit,
    onApplySchedule: (DailyScheduleEntity) -> Unit,
    onShareUri: (Uri, Boolean, Boolean) -> Unit,
    onSendAiPrompt: (String) -> Unit,
    onSaveGeminiApiKey: (String) -> Unit
) {
    BackHandler {
        if (activeTab != PhoneTab.REMOTE) {
            onSelectTab(PhoneTab.REMOTE)
        } else {
            onSwitchAppMode(AppMode.TV)
        }
    }

    val strings = LocalAppStrings.current
    val navItems = listOf(
        Triple(PhoneTab.REMOTE, strings.remoteTab, OfoqIcons.Mouse),
        Triple(PhoneTab.CUSTOMIZE, strings.customizeTab, OfoqIcons.Apps),
        Triple(PhoneTab.SHARE, strings.shareTab, OfoqIcons.Share),
        Triple(PhoneTab.AI, strings.aiTab, OfoqIcons.Sparkle)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(wallpaperKey = config.wallpaperKey, scrimAlpha = 0.80f)

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 680.dp

            Scaffold(
                containerColor = Color.Transparent,
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = ObsidianBgElevated.copy(alpha = 0.94f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            navItems.forEach { (tab, label, icon) ->
                                NavigationBarItem(
                                    selected = activeTab == tab,
                                    onClick = { onSelectTab(tab) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) },
                                    modifier = Modifier.testTag("phone_tab_${tab.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useRail) {
                        NavigationRail(
                            containerColor = ObsidianBgElevated.copy(alpha = 0.92f),
                            modifier = Modifier
                                .fillMaxHeight()
                                .windowInsetsPadding(WindowInsets.statusBars)
                        ) {
                            navItems.forEach { (tab, label, icon) ->
                                NavigationRailItem(
                                    selected = activeTab == tab,
                                    onClick = { onSelectTab(tab) },
                                    icon = { Icon(icon, contentDescription = label) },
                                    label = { Text(label, maxLines = 1) }
                                )
                            }
                        }
                    }

                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Top Phone Hub Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${strings.appName} • ${strings.phoneMode}",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = Color.White
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (remoteSnapshot != null) StatusOnline else TextSecondary)
                                    )
                                    Text(
                                        text = when {
                                            remoteSnapshot != null -> "${strings.connected}: ${remoteSnapshot.tvName} ($connectedIp)"
                                            isScanningTvs -> if (strings.isArabic) "جاري البحث عن التلفاز على الواي فاي..." else "Scanning Wi-Fi for Ofoq TV..."
                                            connectedIp.isNotBlank() -> "${strings.disconnected} ($connectedIp)"
                                            else -> if (strings.isArabic) "غير متصل بتلفاز بعد" else "No TV connected yet"
                                        },
                                        style = MaterialTheme.typography.labelMedium,
                                        color = TextSecondary
                                    )
                                }
                            }

                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                                border = androidx.compose.foundation.BorderStroke(
                                    1.dp,
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.6f)
                                ),
                                modifier = Modifier
                                    .testTag("switch_to_tv_mode_button")
                                    .clip(RoundedCornerShape(50))
                                    .clickable { onSwitchAppMode(AppMode.TV) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        OfoqIcons.Tv,
                                        contentDescription = strings.tvMode,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = strings.tvMode,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color.White
                                    )
                                }
                            }
                        }

                        // Active Tab Content
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                            when (activeTab) {
                                PhoneTab.REMOTE -> PhoneRemoteTab(
                                    connectedIp = connectedIp,
                                    remoteSnapshot = remoteSnapshot,
                                    discoveredTvs = discoveredTvs,
                                    isScanningTvs = isScanningTvs,
                                    pairedTvs = pairedTvs,
                                    statusMessage = remoteStatusMessage,
                                    gpsSyncStatus = gpsSyncStatus,
                                    isMouseActive = isMouseActive,
                                    isVpnConnected = isVpnConnected,
                                    hasLocationPermission = hasLocationPermission,
                                    onScanTvs = onScanTvs,
                                    onConnectTv = onConnectTv,
                                    onSendCommand = onSendCommand,
                                    onSyncGpsTime = onSyncGpsTime,
                                    onToggleVpn = onToggleVpn
                                )
                                PhoneTab.CUSTOMIZE -> PhoneCustomizeTab(
                                    config = config,
                                    widgets = widgets,
                                    remoteSnapshot = remoteSnapshot,
                                    schedules = schedules,
                                    onSendCommand = onSendCommand,
                                    onApplySchedule = onApplySchedule
                                )
                                PhoneTab.SHARE -> PhoneShareTab(
                                    connectedIp = connectedIp,
                                    isUploading = isUploadingFile,
                                    transferLogs = transferLogs,
                                    onShareUri = onShareUri
                                )
                                PhoneTab.AI -> PhoneAiDirectorTab(
                                    aiState = aiState,
                                    messages = aiMessages,
                                    userGeminiApiKey = userGeminiApiKey,
                                    isFirebaseAiAvailable = isFirebaseAiAvailable,
                                    onSendPrompt = onSendAiPrompt,
                                    onSaveGeminiApiKey = onSaveGeminiApiKey
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
