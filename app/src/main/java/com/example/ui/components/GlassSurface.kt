package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.ui.theme.GlassBorder
import com.example.ui.theme.GlassSurface
import com.example.ui.theme.GlassSurfaceHighlight
import com.example.ui.theme.ObsidianBg
import java.io.File

@Composable
fun wallpaperDrawableForKey(key: String): Int = when (key.lowercase()) {
    "desert" -> R.drawable.img_tv_wallpaper_desert_1796827753330
    "cinema" -> R.drawable.img_tv_wallpaper_cinema_1796827756362
    "arch" -> R.drawable.img_screensaver_arch
    "ocean" -> R.drawable.img_screensaver_ocean
    else -> R.drawable.img_tv_wallpaper_aurora_1796827751335
}

@Composable
fun CinematicWallpaperBackdrop(
    wallpaperKey: String,
    scrimAlpha: Float = 0.62f,
    modifier: Modifier = Modifier
) {
    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary

    Box(modifier = modifier.fillMaxSize().background(ObsidianBg)) {
        if (wallpaperKey.startsWith("custom:")) {
            val path = wallpaperKey.removePrefix("custom:")
            val file = remember(path) { File(path) }
            if (file.exists()) {
                AsyncImage(
                    model = file,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Image(
                    painter = painterResource(id = wallpaperDrawableForKey("aurora")),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        } else {
            Image(
                painter = painterResource(id = wallpaperDrawableForKey(wallpaperKey)),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Cinema atmospheric scrim for crisp 10-foot TV legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            ObsidianBg.copy(alpha = scrimAlpha * 0.65f),
                            ObsidianBg.copy(alpha = scrimAlpha * 0.85f),
                            ObsidianBg.copy(alpha = (scrimAlpha + 0.25f).coerceAtMost(0.95f))
                        )
                    )
                )
        )

        // Subtle accent aurora glow
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = 0.14f),
                            secondaryColor.copy(alpha = 0.05f),
                            Color.Transparent
                        ),
                        center = Offset(220f, 160f),
                        radius = 1100f
                    )
                )
        )
    }
}

@Composable
fun GlassCard(
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 24.dp,
    isHighlighted: Boolean = false,
    focusLabel: String = "",
    onClick: (() -> Unit)? = null,
    contentPadding: Dp = 18.dp,
    content: @Composable BoxScope.() -> Unit
) {
    val focusController = LocalTvFocusController.current
    var isFocused by remember { mutableStateOf(false) }
    val active = isFocused || isHighlighted
    val targetScale = when {
        !isFocused -> 1f
        focusController.style == TvFocusStyle.GOLD_CRISP -> 1f
        focusController.style == TvFocusStyle.NEON_CYAN -> 1.035f
        else -> 1.045f
    }
    val scale by animateFloatAsState(
        targetValue = targetScale,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = 420f),
        label = "glass_focus_scale"
    )
    val shape: Shape = RoundedCornerShape(cornerRadius)
    val borderColor = when {
        isFocused && focusController.style == TvFocusStyle.GLOW_ZOOM -> Color.White
        isFocused && focusController.style == TvFocusStyle.GOLD_CRISP -> Color(0xFFF59E0B)
        isFocused && focusController.style == TvFocusStyle.NEON_CYAN -> Color(0xFF38BDF8)
        active -> MaterialTheme.colorScheme.primary
        else -> GlassBorder
    }
    val borderWidth = if (isFocused) 3.5.dp else if (active) 2.dp else 1.dp
    val bgColor = if (isFocused) {
        borderColor.copy(alpha = 0.16f)
    } else if (active) {
        GlassSurfaceHighlight
    } else {
        GlassSurface
    }

    val interactiveModifier = if (onClick != null) {
        modifier
            .scale(scale)
            .onFocusChanged { st ->
                val now = st.isFocused
                if (now && !isFocused) {
                    if (focusLabel.isNotBlank()) focusController.onFocusChangedLabel(focusLabel)
                    if (focusController.soundsEnabled) focusController.onPlayFocusSound(false)
                }
                isFocused = now
            }
            .focusable()
            .clip(shape)
            .clickable {
                if (focusController.soundsEnabled) focusController.onPlayFocusSound(true)
                onClick()
            }
    } else {
        modifier
            .scale(scale)
            .clip(shape)
    }

    Surface(
        modifier = interactiveModifier,
        shape = shape,
        color = bgColor,
        border = BorderStroke(borderWidth, borderColor),
        tonalElevation = if (isFocused) 12.dp else if (active) 8.dp else 2.dp
    ) {
        Box(modifier = Modifier.padding(contentPadding), content = content)
    }
}

@Composable
fun PairingMatrixVisual(
    payload: String,
    modifier: Modifier = Modifier
) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = modifier
            .size(104.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color.White)
            .border(2.dp, accent.copy(alpha = 0.6f), RoundedCornerShape(16.dp))
            .padding(10.dp)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val grid = 9
            val cellW = size.width / grid
            val cellH = size.height / grid
            val seed = payload.hashCode()
            for (r in 0 until grid) {
                for (c in 0 until grid) {
                    val isFinder = (r < 3 && c < 3) || (r < 3 && c >= grid - 3) || (r >= grid - 3 && c < 3)
                    val bit = ((seed shr ((r * grid + c) % 31)) and 1) == 1 || ((r * 7 + c * 13 + payload.length) % 3 == 0)
                    if (isFinder || bit) {
                        val finderHollow = isFinder && (
                            (r == 1 && c == 1) ||
                                (r == 1 && c == grid - 2) ||
                                (r == grid - 2 && c == 1)
                            )
                        drawRect(
                            color = if (finderHollow) Color.White else Color(0xFF0A1120),
                            topLeft = Offset(c * cellW, r * cellH),
                            size = Size(cellW - 1f, cellH - 1f)
                        )
                    }
                }
            }
        }
    }
}
