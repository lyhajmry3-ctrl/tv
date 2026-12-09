package com.example.domain

import android.app.ActivityManager
import android.app.UiModeManager
import android.app.role.RoleManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.media.AudioManager
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import java.io.File
import java.net.Inet4Address
import java.net.NetworkInterface

data class InstalledAppInfo(
    val packageName: String,
    val label: String,
    val iconBitmap: Bitmap?
)

enum class HomeSetupResult {
    OPENED_HOME_SETTINGS,
    OPENED_CHOOSER_DIALOG,
    OPENED_FALLBACK_DEFAULTS,
    NEEDS_MANUAL_STEP
}

data class DeviceTelemetry(
    val localIp: String,
    val isNetworkConnected: Boolean,
    val isWifiOrEthernet: Boolean,
    val storageFreeGb: Float,
    val storageTotalGb: Float,
    val ramFreeMb: Long,
    val ramTotalMb: Long,
    val volumePercent: Int,
    val isMuted: Boolean,
    val deviceModel: String,
    val androidVersion: String,
    val fallbackLauncherPackage: String?,
    val fallbackLauncherLabel: String?,
    val isDefaultHomeLauncher: Boolean = false
)

class DeviceBridge(private val context: Context) {

    private val audioManager: AudioManager? =
        context.getSystemService(Context.AUDIO_SERVICE) as? AudioManager

    fun isRunningOnTvHardware(): Boolean {
        val uiMode = context.getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
        return uiMode?.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }

    fun queryInstalledApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val found = LinkedHashMap<String, InstalledAppInfo>()

        val intents = listOf(
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LEANBACK_LAUNCHER),
            Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        )

        for (queryIntent in intents) {
            val resolved = try {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.queryIntentActivities(queryIntent, PackageManager.ResolveInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.queryIntentActivities(queryIntent, 0)
                }
            } catch (_: Exception) {
                emptyList()
            }

            for (info in resolved) {
                val pkg = info.activityInfo?.packageName ?: continue
                if (pkg == context.packageName || found.containsKey(pkg)) continue
                val label = runCatching { info.loadLabel(pm).toString() }.getOrDefault(pkg)
                val bitmap = runCatching { drawableToBitmap(info.loadIcon(pm)) }.getOrNull()
                found[pkg] = InstalledAppInfo(
                    packageName = pkg,
                    label = label,
                    iconBitmap = bitmap
                )
            }
        }
        return found.values.sortedBy { it.label.lowercase() }
    }

    fun launchApp(packageName: String): Boolean {
        val pm = context.packageManager
        val intent = pm.getLeanbackLaunchIntentForPackage(packageName)
            ?: pm.getLaunchIntentForPackage(packageName)
            ?: return false
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    fun launchAppByName(nameQuery: String, installed: List<InstalledAppInfo>): InstalledAppInfo? {
        val q = nameQuery.trim().lowercase()
        if (q.isEmpty()) return null
        val match = installed.firstOrNull {
            it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
        } ?: return null
        return if (launchApp(match.packageName)) match else null
    }

    fun openAppDetails(packageName: String): Boolean {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return safeStartActivity(intent)
    }

    fun findFallbackHomeLauncher(): Pair<String?, String?> {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.queryIntentActivities(homeIntent, PackageManager.ResolveInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.queryIntentActivities(homeIntent, 0)
            }
        }.getOrDefault(emptyList())

        val other = resolved.firstOrNull { it.activityInfo?.packageName != context.packageName }
            ?: return null to null
        val pkg = other.activityInfo.packageName
        val label = runCatching { other.loadLabel(pm).toString() }.getOrDefault(pkg)
        return pkg to label
    }

    fun isDefaultHomeLauncher(): Boolean {
        val pm = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val resolved = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(homeIntent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
            }
        }.getOrNull()
        return resolved?.activityInfo?.packageName == context.packageName
    }

    fun switchToOriginalLauncher(): Boolean {
        val (fallbackPkg, _) = findFallbackHomeLauncher()
        if (!fallbackPkg.isNullOrBlank()) {
            val homeIntent = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                setPackage(fallbackPkg)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            if (safeStartActivity(homeIntent)) return true
        }
        return openSystemSettings(Settings.ACTION_HOME_SETTINGS)
    }

    /**
     * Stage 1 (Android 10+ / API 29+): Official RoleManager.ROLE_HOME system confirmation dialog.
     * Returns null on Android 9 or below, or if Ofoq TV already holds the Home role.
     */
    fun createRequestHomeRoleIntent(): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return null
        return runCatching {
            val rm = context.getSystemService(RoleManager::class.java) ?: return null
            if (rm.isRoleAvailable(RoleManager.ROLE_HOME) && !rm.isRoleHeld(RoleManager.ROLE_HOME)) {
                rm.createRequestRoleIntent(RoleManager.ROLE_HOME)
            } else null
        }.getOrNull()
    }

    /**
     * Safely opens Default Home Launcher setup on Chinese & standard Android TVs
     * WITHOUT ever uninstalling or disabling the original factory TV launcher.
     */
    fun openHomeLauncherChooser(): HomeSetupResult {
        // Stage 2: Verify Settings.ACTION_HOME_SETTINGS genuinely exists on this TV firmware
        val homeSettingsIntent = Intent(Settings.ACTION_HOME_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (canResolveActivity(homeSettingsIntent) && safeStartActivity(homeSettingsIntent)) {
            return HomeSetupResult.OPENED_HOME_SETTINGS
        }

        // Stage 3: Trigger native Android Home Chooser dialog safely via disabled-by-default alias
        if (triggerNativeHomeChooserDialog()) {
            return HomeSetupResult.OPENED_CHOOSER_DIALOG
        }

        // Stage 4: Open original launcher's App Details so user can safely tap ONLY "Clear Defaults"
        if (openFallbackLauncherAppDetails()) {
            return HomeSetupResult.OPENED_FALLBACK_DEFAULTS
        }

        return HomeSetupResult.NEEDS_MANUAL_STEP
    }

    /**
     * Opens the original factory TV launcher's App Info page so the user can tap ONLY
     * "Open by default -> Clear defaults" (NEVER uninstalling or disabling the factory launcher).
     */
    fun openFallbackLauncherAppDetails(): Boolean {
        val (fallbackPkg, _) = findFallbackHomeLauncher()
        if (!fallbackPkg.isNullOrBlank()) {
            return openAppDetails(fallbackPkg)
        }
        return openSystemSettings(Settings.ACTION_MANAGE_DEFAULT_APPS_SETTINGS)
    }

    private fun triggerNativeHomeChooserDialog(): Boolean {
        val pm = context.packageManager
        val alias = ComponentName(context.packageName, "com.example.OfoqHomeChooserTrigger")
        return runCatching {
            pm.setComponentEnabledSetting(
                alias,
                PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
                PackageManager.DONT_KILL_APP
            )
            val homeSelector = Intent(Intent.ACTION_MAIN).apply {
                addCategory(Intent.CATEGORY_HOME)
                addCategory(Intent.CATEGORY_DEFAULT)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val started = safeStartActivity(homeSelector)
            // Keep alias enabled briefly so Android's ResolverActivity renders the Home Chooser cleanly
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                runCatching {
                    pm.setComponentEnabledSetting(
                        alias,
                        PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                        PackageManager.DONT_KILL_APP
                    )
                }
            }, 1800L)
            started
        }.onFailure {
            runCatching {
                pm.setComponentEnabledSetting(
                    alias,
                    PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP
                )
            }
        }.getOrDefault(false)
    }

    private fun canResolveActivity(intent: Intent): Boolean {
        val pm = context.packageManager
        return runCatching {
            val resolved = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.resolveActivity(intent, PackageManager.ResolveInfoFlags.of(PackageManager.MATCH_DEFAULT_ONLY.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }
            resolved != null && resolved.activityInfo != null
        }.getOrDefault(false)
    }

    fun openSystemSettings(action: String): Boolean {
        val intent = Intent(action).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (safeStartActivity(intent)) return true
        val fallback = Intent(Settings.ACTION_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return safeStartActivity(fallback)
    }

    fun openAccessibilitySettings(): Boolean = openSystemSettings(Settings.ACTION_ACCESSIBILITY_SETTINGS)

    fun openVpnSettings(): Boolean = openSystemSettings(Settings.ACTION_VPN_SETTINGS)

    fun openDreamSettings(): Boolean = openSystemSettings(Settings.ACTION_DREAM_SETTINGS)

    fun openUrlInBrowser(url: String): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        return safeStartActivity(intent)
    }

    fun openSharedFile(filePath: String, mimeType: String): Boolean {
        val file = File(filePath)
        if (!file.exists()) return false
        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure {
            Log.w("DeviceBridge", "Cannot open file $filePath", it)
        }.getOrDefault(false)
    }

    fun getVolumePercent(): Int {
        val am = audioManager ?: return 50
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val cur = am.getStreamVolume(AudioManager.STREAM_MUSIC)
        return ((cur * 100f) / max).toInt().coerceIn(0, 100)
    }

    fun isMuted(): Boolean {
        val am = audioManager ?: return false
        return am.isStreamMute(AudioManager.STREAM_MUSIC) || am.getStreamVolume(AudioManager.STREAM_MUSIC) == 0
    }

    fun setVolumePercent(percent: Int): Int {
        val am = audioManager ?: return percent
        val clamped = percent.coerceIn(0, 100)
        val max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
        val target = ((clamped / 100f) * max).toInt().coerceIn(0, max)
        runCatching {
            am.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
        }
        return getVolumePercent()
    }

    fun adjustVolume(stepUp: Boolean): Int {
        val am = audioManager ?: return 50
        val direction = if (stepUp) AudioManager.ADJUST_RAISE else AudioManager.ADJUST_LOWER
        runCatching {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, 0)
        }
        return getVolumePercent()
    }

    fun toggleMute(): Boolean {
        val am = audioManager ?: return false
        val nextMute = !isMuted()
        runCatching {
            am.adjustStreamVolume(
                AudioManager.STREAM_MUSIC,
                if (nextMute) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE,
                0
            )
        }
        return isMuted()
    }

    fun muteAudio(): Boolean {
        val am = audioManager ?: return false
        runCatching {
            am.adjustStreamVolume(AudioManager.STREAM_MUSIC, AudioManager.ADJUST_MUTE, 0)
        }
        return isMuted()
    }

    fun playNavigationSound(isClick: Boolean = false) {
        val am = audioManager ?: return
        runCatching {
            val fx = if (isClick) AudioManager.FX_KEY_CLICK else AudioManager.FX_FOCUS_NAVIGATION_RIGHT
            am.playSoundEffect(fx, 0.45f)
        }
    }

    /**
     * Quick RAM Boost Cleaner for low-RAM Chinese Android TVs:
     * kills idle background processes, trims image memory cache, and returns freed MB.
     */
    fun boostMemoryRam(installedPackages: List<String>): Pair<Long, Long> {
        val actMgr = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
            ?: return 0L to 0L
        val beforeInfo = ActivityManager.MemoryInfo()
        actMgr.getMemoryInfo(beforeInfo)
        val beforeMb = beforeInfo.availMem / (1024 * 1024)

        runCatching {
            installedPackages.forEach { pkg ->
                if (pkg != context.packageName) {
                    actMgr.killBackgroundProcesses(pkg)
                }
            }
            System.gc()
        }

        val afterInfo = ActivityManager.MemoryInfo()
        actMgr.getMemoryInfo(afterInfo)
        val afterMb = afterInfo.availMem / (1024 * 1024)
        val freedMb = (afterMb - beforeMb).coerceAtLeast(0L)
        return freedMb to afterMb
    }

    fun readTelemetry(): DeviceTelemetry {
        val stat = StatFs(Environment.getDataDirectory().path)
        val totalBytes = stat.blockCountLong * stat.blockSizeLong
        val freeBytes = stat.availableBlocksLong * stat.blockSizeLong
        val gb = 1024f * 1024f * 1024f

        val actMgr = context.getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        actMgr?.getMemoryInfo(memInfo)

        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val activeNet = cm?.activeNetwork
        val caps = cm?.getNetworkCapabilities(activeNet)
        val connected = caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true ||
            caps?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
        val wifiOrEth = caps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true ||
            caps?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true

        val (fallbackPkg, fallbackLabel) = findFallbackHomeLauncher()

        return DeviceTelemetry(
            localIp = getLocalLanIp(),
            isNetworkConnected = connected,
            isWifiOrEthernet = wifiOrEth,
            storageFreeGb = (freeBytes / gb).coerceAtLeast(0f),
            storageTotalGb = (totalBytes / gb).coerceAtLeast(1f),
            ramFreeMb = memInfo.availMem / (1024 * 1024),
            ramTotalMb = memInfo.totalMem / (1024 * 1024),
            volumePercent = getVolumePercent(),
            isMuted = isMuted(),
            deviceModel = "${Build.MANUFACTURER} ${Build.MODEL}".trim(),
            androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
            fallbackLauncherPackage = fallbackPkg,
            fallbackLauncherLabel = fallbackLabel,
            isDefaultHomeLauncher = isDefaultHomeLauncher()
        )
    }

    fun getLocalLanIp(): String {
        return runCatching {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            var candidate: String? = null
            while (interfaces != null && interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                if (!iface.isUp || iface.isLoopback) continue
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        val ip = addr.hostAddress ?: continue
                        if (ip.startsWith("192.168.") || ip.startsWith("10.") || ip.startsWith("172.")) {
                            return ip
                        }
                        if (candidate == null) candidate = ip
                    }
                }
            }
            candidate ?: "127.0.0.1"
        }.getOrDefault("127.0.0.1")
    }

    private fun safeStartActivity(intent: Intent): Boolean {
        return runCatching {
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    private fun drawableToBitmap(drawable: Drawable): Bitmap {
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            return drawable.bitmap
        }
        val width = drawable.intrinsicWidth.coerceIn(48, 128)
        val height = drawable.intrinsicHeight.coerceIn(48, 128)
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }
}
