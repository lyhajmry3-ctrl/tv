package com.example.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.draw.drawBehind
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
import com.example.ui.theme.LocalOfoqCinemaTheme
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
    val cinema = LocalOfoqCinemaTheme.current
    val accent = cinema.accent
    val primaryColor = accent.primary
    val secondaryColor = accent.secondary
    val deepBg = accent.bgDeep
    val glowLevel = cinema.ambientGlowLevel.coerceIn(0, 3)

    // Ultra-smooth slow breathing ambient glow (14s cycle, GPU draw-phase only, zero layout thrash)
    val glowStrengthMultiplier = when (glowLevel) {
        0 -> 0f
        1 -> 0.58f
        2 -> 1.0f
        else -> 1.48f
    }

    val driftPhase: Float
    val breathAlpha: Float
    if (glowLevel > 0 && cinema.ambientGlowAnimated) {
        val infinite = rememberInfiniteTransition(label = "cinema_ambient_glow")
        val animatedDrift by infinite.animateFloat(
            initialValue = 0f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 14_000, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_orb_drift"
        )
        val animatedBreath by infinite.animateFloat(
            initialValue = 0.84f,
            targetValue = 1.12f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 9_500, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse
            ),
            label = "ambient_orb_breath"
        )
        driftPhase = animatedDrift
        breathAlpha = animatedBreath
    } else {
        driftPhase = 0.35f
        breathAlpha = 1.0f
    }

    Box(modifier = modifier.fillMaxSize().background(deepBg)) {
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

        // Theme-tinted deep cinema scrim for crisp 10-foot TV legibility
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            deepBg.copy(alpha = (scrimAlpha * 0.72f).coerceIn(0.25f, 0.92f)),
                            deepBg.copy(alpha = (scrimAlpha * 0.90f).coerceIn(0.35f, 0.95f)),
                            deepBg.copy(alpha = (scrimAlpha + 0.28f).coerceAtMost(0.97f))
                        )
                    )
                )
        )

        // Dual soft breathing ambient lighting orbs (top-start primary + bottom-end secondary + subtle top horizon rim)
        if (glowLevel > 0) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val alphaFactor = glowStrengthMultiplier * breathAlpha

                val orb1Center = Offset(
                    x = w * (0.16f + driftPhase * 0.14f),
                    y = h * (0.14f + driftPhase * 0.08f)
                )
                val orb1Radius = maxOf(w, h) * 0.62f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = (0.19f * alphaFactor).coerceAtMost(0.36f)),
                            primaryColor.copy(alpha = (0.06f * alphaFactor).coerceAtMost(0.14f)),
                            Color.Transparent
                        ),
                        center = orb1Center,
                        radius = orb1Radius
                    ),
                    radius = orb1Radius,
                    center = orb1Center
                )

                val orb2Center = Offset(
                    x = w * (0.86f - driftPhase * 0.14f),
                    y = h * (0.82f - driftPhase * 0.10f)
                )
                val orb2Radius = maxOf(w, h) * 0.56f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            secondaryColor.copy(alpha = (0.14f * alphaFactor).coerceAtMost(0.28f)),
                            secondaryColor.copy(alpha = (0.04f * alphaFactor).coerceAtMost(0.10f)),
                            Color.Transparent
                        ),
                        center = orb2Center,
                        radius = orb2Radius
                    ),
                    radius = orb2Radius,
                    center = orb2Center
                )

                // Subtle cinematic top-edge ambient wash
                drawRect(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            primaryColor.copy(alpha = (0.09f * alphaFactor).coerceAtMost(0.18f)),
                            Color.Transparent
                        ),
                        startY = 0f,
                        endY = h * 0.24f
                    )
                )
            }
        }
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
    val cinema = LocalOfoqCinemaTheme.current
    val accent = cinema.accent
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
        isFocused && focusController.style == TvFocusStyle.NEON_CYAN -> accent.primary
        active -> MaterialTheme.colorScheme.primary
        else -> GlassBorder
    }
    val borderWidth = if (isFocused) 3.5.dp else if (active) 2.dp else 1.dp
    val bgColor = when {
        isFocused -> accent.glassHighlight
        active -> accent.glassHighlight.copy(alpha = 0.90f)
        else -> accent.glassSurface
    }
    val cardGlowAlpha = when (cinema.ambientGlowLevel) {
        0 -> 0f
        1 -> if (isFocused) 0.14f else 0.04f
        2 -> if (isFocused) 0.22f else 0.07f
        else -> if (isFocused) 0.30f else 0.11f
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
        Box(
            modifier = Modifier
                .drawBehind {
                    if (cardGlowAlpha > 0f) {
                        // Soft ambient inner halo + subtle top glass sheen matching active theme
                        drawRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    (if (isFocused) borderColor else accent.primary).copy(alpha = cardGlowAlpha),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = size.height * 0.45f
                            )
                        )
                    }
                }
                .padding(contentPadding),
            content = content
        )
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
