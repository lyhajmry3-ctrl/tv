package com.example.ui.tv

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.AppPreferenceEntity
import com.example.data.local.TvDashboardConfig
import com.example.domain.InstalledAppInfo
import com.example.service.tvRemoteTextInputTarget
import com.example.ui.components.CinematicWallpaperBackdrop
import com.example.ui.components.GlassCard
import com.example.ui.components.OfoqIcons
import com.example.ui.components.tvFocusFrame
import com.example.ui.i18n.LocalAppStrings
import com.example.ui.theme.AccentAmber
import com.example.ui.theme.StatusError
import com.example.ui.theme.TextSecondary

@Composable
fun TvAppsScreen(
    config: TvDashboardConfig,
    installedApps: List<InstalledAppInfo>,
    appPrefs: List<AppPreferenceEntity>,
    onBack: () -> Unit,
    onLaunchApp: (String) -> Unit,
    onToggleFavorite: (String) -> Unit,
    onToggleLockApp: (String) -> Unit,
    onOpenAppDetails: (String) -> Unit
) {
    BackHandler { onBack() }
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var favoritesOnly by remember { mutableStateOf(false) }
    val initialFocus = remember { FocusRequester() }

    LaunchedEffect(Unit) {
        runCatching { initialFocus.requestFocus() }
    }

    val favSet = remember(appPrefs) {
        appPrefs.filter { it.isFavorite }.map { it.packageName }.toSet()
    }
    val lockedSet = remember(appPrefs) {
        appPrefs.filter { it.isLocked }.map { it.packageName }.toSet()
    }

    val filtered = remember(installedApps, searchQuery, favoritesOnly, favSet) {
        installedApps.filter { app ->
            val matchesQuery = searchQuery.isBlank() ||
                app.label.contains(searchQuery, ignoreCase = true) ||
                app.packageName.contains(searchQuery, ignoreCase = true)
            val matchesFav = !favoritesOnly || app.packageName in favSet
            matchesQuery && matchesFav
        }
    }

    val focusManager = LocalFocusManager.current
    Box(modifier = Modifier.fillMaxSize()) {
        CinematicWallpaperBackdrop(wallpaperKey = config.wallpaperKey, scrimAlpha = 0.72f)

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.systemBars)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .focusRequester(initialFocus)
                        .tvFocusFrame(label = strings.back, shape = CircleShape)
                        .testTag("tv_apps_back_button")
                ) {
                    Icon(OfoqIcons.ArrowBack, contentDescription = strings.back, tint = Color.White)
                }
                Text(
                    text = "${strings.allApps} (${filtered.size})",
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White,
                    modifier = Modifier.weight(1f)
                )
                FilterChip(
                    selected = favoritesOnly,
                    onClick = { favoritesOnly = !favoritesOnly },
                    label = { Text(strings.favoriteApps) },
                    leadingIcon = { Icon(OfoqIcons.Star, contentDescription = null, tint = AccentAmber) },
                    modifier = Modifier.tvFocusFrame(label = strings.favoriteApps, shape = RoundedCornerShape(10.dp))
                )
            }

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(strings.searchApps) },
                leadingIcon = { Icon(OfoqIcons.Search, contentDescription = null) },
                singleLine = true,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { focusManager.clearFocus() }),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .tvRemoteTextInputTarget(
                        fieldId = "tv_apps_search",
                        label = strings.searchApps,
                        shape = RoundedCornerShape(16.dp),
                        currentTextProvider = { searchQuery },
                        onTextChanged = { searchQuery = it },
                        onSubmit = { focusManager.clearFocus() }
                    )
                    .testTag("tv_apps_search_input")
            )

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 152.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(bottom = 68.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filtered, key = { it.packageName }) { app ->
                    val isFav = app.packageName in favSet
                    val isLocked = app.packageName in lockedSet
                    GlassCard(
                        cornerRadius = 20.dp,
                        contentPadding = 12.dp,
                        focusLabel = if (isLocked) "🔒 ${app.label}" else app.label,
                        onClick = { onLaunchApp(app.packageName) }
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { onOpenAppDetails(app.packageName) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .tvFocusFrame(
                                            label = if (strings.isArabic) "معلومات ${app.label}" else "${app.label} Info",
                                            shape = CircleShape
                                        )
                                ) {
                                    Icon(OfoqIcons.Info, contentDescription = "App Info", tint = TextSecondary, modifier = Modifier.size(18.dp))
                                }
                                IconButton(
                                    onClick = { onToggleLockApp(app.packageName) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .tvFocusFrame(
                                            label = if (isLocked) (if (strings.isArabic) "فك قفل ${app.label}" else "Unlock ${app.label}")
                                            else (if (strings.isArabic) "قفل ${app.label} برقم سري" else "Lock ${app.label} with PIN"),
                                            shape = CircleShape
                                        )
                                ) {
                                    Icon(
                                        imageVector = OfoqIcons.Lock,
                                        contentDescription = if (isLocked) "Unlock App" else "Lock App",
                                        tint = if (isLocked) StatusError else TextSecondary.copy(alpha = 0.45f),
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = { onToggleFavorite(app.packageName) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .tvFocusFrame(
                                            label = if (isFav) strings.unpinFavorite else strings.pinFavorite,
                                            shape = CircleShape
                                        )
                                ) {
                                    Icon(
                                        imageVector = OfoqIcons.Star,
                                        contentDescription = if (isFav) strings.unpinFavorite else strings.pinFavorite,
                                        tint = if (isFav) AccentAmber else TextSecondary.copy(alpha = 0.45f),
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                            }
                            if (app.iconBitmap != null) {
                                Image(
                                    bitmap = app.iconBitmap.asImageBitmap(),
                                    contentDescription = app.label,
                                    modifier = Modifier.size(54.dp).clip(RoundedCornerShape(14.dp))
                                )
                            } else {
                                Box(
                                    modifier = Modifier
                                        .size(54.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(OfoqIcons.Apps, contentDescription = app.label, tint = Color.White)
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = if (isLocked) "🔒 ${app.label}" else app.label,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
