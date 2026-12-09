package com.example.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.local.SharedMediaEntity
import com.example.data.local.TvDashboardConfig
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.components.tvFocusFrame
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.TextSecondary
import java.io.File

@Composable
fun TvMediaGalleryScreen(
    config: TvDashboardConfig,
    mediaList: List<SharedMediaEntity>,
    onBack: () -> Unit,
    onSetAsWallpaper: (SharedMediaEntity) -> Unit,
    onOpenFile: (SharedMediaEntity) -> Unit,
    onDeleteMedia: (SharedMediaEntity) -> Unit
) {
    var selectedItem by remember { mutableStateOf<SharedMediaEntity?>(null) }
    val initialFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { initialFocus.requestFocus() }
    }
    BackHandler {
        if (selectedItem != null) selectedItem = null else onBack()
    }
    val strings = LocalAppStrings.current

    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(wallpaperKey = config.wallpaperKey, scrimAlpha = 0.74f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .focusRequester(initialFocus)
                        .tvFocusFrame(label = strings.back, shape = CircleShape)
                        .testTag("tv_media_back_button")
                ) {
                    Icon(OfoqIcons.ArrowBack, contentDescription = strings.back, tint = Color.White)
                }
                Text(
                    text = "${strings.sharedFromPhone} (${mediaList.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
            }

            if (mediaList.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    GlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.fillMaxWidth().padding(20.dp)
                        ) {
                            Icon(OfoqIcons.Photo, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(56.dp))
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(text = strings.noSharedFiles, style = MaterialTheme.typography.bodyLarge, color = TextSecondary)
                        }
                    }
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = 165.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 68.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    items(mediaList, key = { it.id }) { item ->
                        GlassCard(
                            cornerRadius = 18.dp,
                            contentPadding = 10.dp,
                            focusLabel = item.fileName,
                            onClick = { selectedItem = item }
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(112.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Color.White.copy(alpha = 0.06f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    when {
                                        item.isImage -> AsyncImage(
                                            model = File(item.localPath),
                                            contentDescription = item.fileName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier.fillMaxSize()
                                        )
                                        item.isVideo -> Icon(OfoqIcons.Play, contentDescription = item.fileName, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(48.dp))
                                        else -> Icon(OfoqIcons.FileDoc, contentDescription = item.fileName, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(44.dp))
                                    }
                                }
                                Text(text = item.fileName, style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(text = formatBytes(item.sizeBytes), style = MaterialTheme.typography.labelSmall, color = TextSecondary)
                            }
                        }
                    }
                }
            }
        }

        val viewing = selectedItem
        if (viewing != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.9f))
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassCard(modifier = Modifier.fillMaxWidth(), isHighlighted = true) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = viewing.fileName,
                                style = MaterialTheme.typography.titleLarge,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            IconButton(
                                onClick = { selectedItem = null },
                                modifier = Modifier.tvFocusFrame(label = strings.close, shape = CircleShape)
                            ) {
                                Icon(OfoqIcons.Close, contentDescription = strings.close, tint = Color.White)
                            }
                        }
                        Spacer(modifier = Modifier.height(12.dp))
                        if (viewing.isImage) {
                            AsyncImage(
                                model = File(viewing.localPath),
                                contentDescription = viewing.fileName,
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxWidth().height(300.dp).clip(RoundedCornerShape(14.dp))
                            )
                        } else {
                            Icon(
                                imageVector = if (viewing.isVideo) OfoqIcons.Play else OfoqIcons.FileDoc,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(84.dp)
                            )
                        }
                        Spacer(modifier = Modifier.height(16.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                            if (viewing.isImage) {
                                Button(
                                    onClick = {
                                        onSetAsWallpaper(viewing)
                                        selectedItem = null
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .tvFocusFrame(label = strings.setAsWallpaper, shape = RoundedCornerShape(24.dp))
                                ) {
                                    Icon(OfoqIcons.Photo, contentDescription = null)
                                    Spacer(Modifier.width(6.dp))
                                    Text(strings.setAsWallpaper, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            Button(
                                onClick = { onOpenFile(viewing) },
                                modifier = Modifier
                                    .weight(1f)
                                    .tvFocusFrame(label = strings.openFile, shape = RoundedCornerShape(24.dp))
                            ) {
                                Text(strings.openFile, maxLines = 1)
                            }
                            IconButton(
                                onClick = {
                                    onDeleteMedia(viewing)
                                    selectedItem = null
                                },
                                modifier = Modifier.tvFocusFrame(label = strings.delete, shape = CircleShape)
                            ) {
                                Icon(OfoqIcons.Delete, contentDescription = strings.delete, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun formatBytes(bytes: Long): String {
    if (bytes < 1024) return "$bytes B"
    val kb = bytes / 1024.0
    if (kb < 1024) return "${"%.1f".format(kb)} KB"
    val mb = kb / 1024.0
    return "${"%.2f".format(mb)} MB"
}
