package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathFillType
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.path
import androidx.compose.ui.unit.dp

/**
 * Ultra-lightweight icon set using material-icons-core + compact vector paths
 * (replaces the ~18MB material-icons-extended artifact for low-storage TVs).
 */
object OfoqIcons {
    val ArrowBack: ImageVector get() = Icons.AutoMirrored.Filled.ArrowBack
    val ArrowLeft: ImageVector get() = Icons.AutoMirrored.Filled.KeyboardArrowLeft
    val ArrowRight: ImageVector get() = Icons.AutoMirrored.Filled.KeyboardArrowRight
    val ArrowUp: ImageVector get() = Icons.Filled.KeyboardArrowUp
    val ArrowDown: ImageVector get() = Icons.Filled.KeyboardArrowDown
    val Send: ImageVector get() = Icons.AutoMirrored.Filled.Send
    val Home: ImageVector get() = Icons.Filled.Home
    val Settings: ImageVector get() = Icons.Filled.Settings
    val Search: ImageVector get() = Icons.Filled.Search
    val Refresh: ImageVector get() = Icons.Filled.Refresh
    val Close: ImageVector get() = Icons.Filled.Close
    val Delete: ImageVector get() = Icons.Filled.Delete
    val Star: ImageVector get() = Icons.Filled.Star
    val Info: ImageVector get() = Icons.Filled.Info
    val Share: ImageVector get() = Icons.Filled.Share
    val Play: ImageVector get() = Icons.Filled.PlayArrow
    val CheckCircle: ImageVector get() = Icons.Filled.CheckCircle
    val Check: ImageVector get() = Icons.Filled.Check
    val Warning: ImageVector get() = Icons.Filled.Warning
    val Location: ImageVector get() = Icons.Filled.LocationOn
    val Calendar: ImageVector get() = Icons.Filled.DateRange
    val Menu: ImageVector get() = Icons.Filled.Menu
    val Add: ImageVector get() = Icons.Filled.Add
    val Lock: ImageVector get() = Icons.Filled.Lock
    val Bell: ImageVector get() = Icons.Filled.Notifications

    val Tv: ImageVector by lazy {
        vectorIcon("Tv") {
            path(fill = SolidColor(Color.White)) {
                moveTo(21f, 3f); lineTo(3f, 3f); curveTo(1.9f, 3f, 1f, 3.9f, 1f, 5f)
                lineTo(1f, 17f); curveTo(1f, 18.1f, 1.9f, 19f, 3f, 19f)
                lineTo(8f, 19f); lineTo(8f, 21f); lineTo(16f, 21f); lineTo(16f, 19f)
                lineTo(21f, 19f); curveTo(22.1f, 19f, 23f, 18.1f, 23f, 17f)
                lineTo(23f, 5f); curveTo(23f, 3.9f, 22.1f, 3f, 21f, 3f); close()
                moveTo(21f, 17f); lineTo(3f, 17f); lineTo(3f, 5f); lineTo(21f, 5f); close()
            }
        }
    }

    val Smartphone: ImageVector by lazy {
        vectorIcon("Smartphone") {
            path(fill = SolidColor(Color.White)) {
                moveTo(17f, 1f); lineTo(7f, 1f); curveTo(5.9f, 1f, 5f, 1.9f, 5f, 3f)
                lineTo(5f, 21f); curveTo(5f, 22.1f, 5.9f, 23f, 7f, 23f)
                lineTo(17f, 23f); curveTo(18.1f, 23f, 19f, 22.1f, 19f, 21f)
                lineTo(19f, 3f); curveTo(19f, 1.9f, 18.1f, 1f, 17f, 1f); close()
                moveTo(17f, 19f); lineTo(7f, 19f); lineTo(7f, 5f); lineTo(17f, 5f); close()
            }
        }
    }

    val Apps: ImageVector by lazy {
        vectorIcon("Apps") {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 8f); lineTo(8f, 8f); lineTo(8f, 4f); lineTo(4f, 4f); close()
                moveTo(10f, 20f); lineTo(14f, 20f); lineTo(14f, 16f); lineTo(10f, 16f); close()
                moveTo(4f, 20f); lineTo(8f, 20f); lineTo(8f, 16f); lineTo(4f, 16f); close()
                moveTo(4f, 14f); lineTo(8f, 14f); lineTo(8f, 10f); lineTo(4f, 10f); close()
                moveTo(10f, 14f); lineTo(14f, 14f); lineTo(14f, 10f); lineTo(10f, 10f); close()
                moveTo(16f, 4f); lineTo(16f, 8f); lineTo(20f, 8f); lineTo(20f, 4f); close()
                moveTo(10f, 8f); lineTo(14f, 8f); lineTo(14f, 4f); lineTo(10f, 4f); close()
                moveTo(16f, 14f); lineTo(20f, 14f); lineTo(20f, 10f); lineTo(16f, 10f); close()
                moveTo(16f, 20f); lineTo(20f, 20f); lineTo(20f, 16f); lineTo(16f, 16f); close()
            }
        }
    }

    val Wifi: ImageVector by lazy {
        vectorIcon("Wifi") {
            path(fill = SolidColor(Color.White)) {
                moveTo(1f, 9f); lineTo(3f, 11f); curveTo(7.97f, 6.03f, 16.03f, 6.03f, 21f, 11f)
                lineTo(23f, 9f); curveTo(16.93f, 2.93f, 7.08f, 2.93f, 1f, 9f); close()
                moveTo(9f, 17f); lineTo(12f, 20f); lineTo(15f, 17f)
                curveTo(13.35f, 15.34f, 10.66f, 15.34f, 9f, 17f); close()
                moveTo(5f, 13f); lineTo(7f, 15f); curveTo(9.76f, 12.24f, 14.24f, 12.24f, 17f, 15f)
                lineTo(19f, 13f); curveTo(15.14f, 9.14f, 8.87f, 9.14f, 5f, 13f); close()
            }
        }
    }

    val Mouse: ImageVector by lazy {
        vectorIcon("Mouse") {
            path(fill = SolidColor(Color.White)) {
                moveTo(4f, 2f); lineTo(4f, 21f); lineTo(9.5f, 15.5f)
                lineTo(13.5f, 22f); lineTo(16f, 20.5f); lineTo(12f, 14f)
                lineTo(19f, 14f); close()
            }
        }
    }

    val VpnShield: ImageVector by lazy {
        vectorIcon("VpnShield") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 1f); lineTo(3f, 5f); lineTo(3f, 11f)
                curveTo(3f, 16.55f, 6.84f, 21.74f, 12f, 23f)
                curveTo(17.16f, 21.74f, 21f, 16.55f, 21f, 11f)
                lineTo(21f, 5f); close()
                moveTo(10f, 17f); lineTo(6f, 13f); lineTo(7.41f, 11.59f)
                lineTo(10f, 14.17f); lineTo(16.59f, 7.58f); lineTo(18f, 9f); close()
            }
        }
    }

    val Globe: ImageVector by lazy {
        vectorIcon("Globe") {
            path(
                stroke = SolidColor(Color.White),
                strokeLineWidth = 2f,
                strokeLineCap = StrokeCap.Round,
                strokeLineJoin = StrokeJoin.Round
            ) {
                moveTo(12f, 2f)
                arcTo(10f, 10f, 0f, true, true, 11.99f, 2f)
                moveTo(2f, 12f); lineTo(22f, 12f)
                moveTo(12f, 2f); curveTo(15f, 6f, 15f, 18f, 12f, 22f)
                moveTo(12f, 2f); curveTo(9f, 6f, 9f, 18f, 12f, 22f)
            }
        }
    }

    val Crescent: ImageVector by lazy {
        vectorIcon("Crescent") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 3f); curveTo(7.03f, 3f, 3f, 7.03f, 3f, 12f)
                curveTo(3f, 16.97f, 7.03f, 21f, 12f, 21f)
                curveTo(15.53f, 21f, 18.59f, 18.96f, 20.06f, 16f)
                curveTo(18.88f, 16.32f, 17.6f, 16.28f, 16.36f, 15.77f)
                curveTo(13.06f, 14.4f, 11.49f, 10.61f, 12.86f, 7.31f)
                curveTo(13.38f, 6.06f, 14.23f, 5.02f, 15.27f, 4.26f)
                curveTo(14.25f, 3.46f, 13.15f, 3f, 12f, 3f); close()
            }
        }
    }

    val VolumeUp: ImageVector by lazy {
        vectorIcon("VolumeUp") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f); lineTo(3f, 15f); lineTo(7f, 15f); lineTo(12f, 20f)
                lineTo(12f, 4f); lineTo(7f, 9f); close()
                moveTo(16.5f, 12f); curveTo(16.5f, 10.23f, 15.48f, 8.71f, 14f, 7.97f)
                lineTo(14f, 16.02f); curveTo(15.48f, 15.29f, 16.5f, 13.77f, 16.5f, 12f); close()
                moveTo(14f, 3.23f); lineTo(14f, 5.29f)
                curveTo(16.89f, 6.15f, 19f, 8.83f, 19f, 12f)
                curveTo(19f, 15.17f, 16.89f, 17.85f, 14f, 18.71f)
                lineTo(14f, 20.77f); curveTo(18.01f, 19.86f, 21f, 16.28f, 21f, 12f)
                curveTo(21f, 7.72f, 18.01f, 4.14f, 14f, 3.23f); close()
            }
        }
    }

    val VolumeOff: ImageVector by lazy {
        vectorIcon("VolumeOff") {
            path(fill = SolidColor(Color.White)) {
                moveTo(3f, 9f); lineTo(3f, 15f); lineTo(7f, 15f); lineTo(12f, 20f)
                lineTo(12f, 4f); lineTo(7f, 9f); close()
                moveTo(16f, 9.41f); lineTo(18.59f, 12f); lineTo(16f, 14.59f)
                lineTo(17.41f, 16f); lineTo(20f, 13.41f); lineTo(22.59f, 16f)
                lineTo(24f, 14.59f); lineTo(21.41f, 12f); lineTo(24f, 9.41f)
                lineTo(22.59f, 8f); lineTo(20f, 10.59f); lineTo(17.41f, 8f); close()
            }
        }
    }

    val Photo: ImageVector by lazy {
        vectorIcon("Photo") {
            path(fill = SolidColor(Color.White)) {
                moveTo(21f, 19f); lineTo(21f, 5f); curveTo(21f, 3.9f, 20.1f, 3f, 19f, 3f)
                lineTo(5f, 3f); curveTo(3.9f, 3f, 3f, 3.9f, 3f, 5f)
                lineTo(3f, 19f); curveTo(3f, 20.1f, 3.9f, 21f, 5f, 21f)
                lineTo(19f, 21f); curveTo(20.1f, 21f, 21f, 20.1f, 21f, 19f); close()
                moveTo(8.5f, 13.5f); lineTo(11f, 16.51f); lineTo(14.5f, 12f)
                lineTo(19f, 18f); lineTo(5f, 18f); close()
            }
        }
    }

    val Sparkle: ImageVector by lazy {
        vectorIcon("Sparkle") {
            path(fill = SolidColor(Color.White), pathFillType = PathFillType.NonZero) {
                moveTo(12f, 2f); lineTo(14.4f, 9.6f); lineTo(22f, 12f)
                lineTo(14.4f, 14.4f); lineTo(12f, 22f); lineTo(9.6f, 14.4f)
                lineTo(2f, 12f); lineTo(9.6f, 9.6f); close()
            }
        }
    }

    val Swap: ImageVector by lazy {
        vectorIcon("Swap") {
            path(fill = SolidColor(Color.White)) {
                moveTo(6.99f, 11f); lineTo(3f, 15f); lineTo(6.99f, 19f)
                lineTo(6.99f, 16f); lineTo(14f, 16f); lineTo(14f, 14f)
                lineTo(6.99f, 14f); close()
                moveTo(21f, 9f); lineTo(17.01f, 5f); lineTo(17.01f, 8f)
                lineTo(10f, 8f); lineTo(10f, 10f); lineTo(17.01f, 10f)
                lineTo(17.01f, 13f); close()
            }
        }
    }

    val Storage: ImageVector by lazy {
        vectorIcon("Storage") {
            path(fill = SolidColor(Color.White)) {
                moveTo(2f, 20f); lineTo(22f, 20f); lineTo(22f, 16f); lineTo(2f, 16f); close()
                moveTo(4f, 17f); lineTo(6f, 17f); lineTo(6f, 19f); lineTo(4f, 19f); close()
                moveTo(2f, 4f); lineTo(2f, 8f); lineTo(22f, 8f); lineTo(22f, 4f); close()
                moveTo(6f, 7f); lineTo(4f, 7f); lineTo(4f, 5f); lineTo(6f, 5f); close()
                moveTo(2f, 14f); lineTo(22f, 14f); lineTo(22f, 10f); lineTo(2f, 10f); close()
                moveTo(4f, 11f); lineTo(6f, 11f); lineTo(6f, 13f); lineTo(4f, 13f); close()
            }
        }
    }

    val Sun: ImageVector by lazy {
        vectorIcon("Sun") {
            path(fill = SolidColor(Color.White)) {
                moveTo(12f, 7f); curveTo(9.24f, 7f, 7f, 9.24f, 7f, 12f)
                curveTo(7f, 14.76f, 9.24f, 17f, 12f, 17f)
                curveTo(14.76f, 17f, 17f, 14.76f, 17f, 12f)
                curveTo(17f, 9.24f, 14.76f, 7f, 12f, 7f); close()
                moveTo(11f, 1f); lineTo(13f, 1f); lineTo(13f, 4f); lineTo(11f, 4f); close()
                moveTo(11f, 20f); lineTo(13f, 20f); lineTo(13f, 23f); lineTo(11f, 23f); close()
                moveTo(1f, 11f); lineTo(4f, 11f); lineTo(4f, 13f); lineTo(1f, 13f); close()
                moveTo(20f, 11f); lineTo(23f, 11f); lineTo(23f, 13f); lineTo(20f, 13f); close()
            }
        }
    }

    val FileDoc: ImageVector by lazy {
        vectorIcon("FileDoc") {
            path(fill = SolidColor(Color.White)) {
                moveTo(14f, 2f); lineTo(6f, 2f); curveTo(4.9f, 2f, 4f, 2.9f, 4f, 4f)
                lineTo(4f, 20f); curveTo(4f, 21.1f, 4.9f, 22f, 6f, 22f)
                lineTo(18f, 22f); curveTo(19.1f, 22f, 20f, 21.1f, 20f, 20f)
                lineTo(20f, 8f); close()
                moveTo(16f, 18f); lineTo(8f, 18f); lineTo(8f, 16f); lineTo(16f, 16f); close()
                moveTo(16f, 14f); lineTo(8f, 14f); lineTo(8f, 12f); lineTo(16f, 12f); close()
                moveTo(13f, 9f); lineTo(13f, 3.5f); lineTo(18.5f, 9f); close()
            }
        }
    }

    private inline fun vectorIcon(
        name: String,
        block: ImageVector.Builder.() -> Unit
    ): ImageVector = ImageVector.Builder(
        name = name,
        defaultWidth = 24.dp,
        defaultHeight = 24.dp,
        viewportWidth = 24f,
        viewportHeight = 24f
    ).apply(block).build()
}
