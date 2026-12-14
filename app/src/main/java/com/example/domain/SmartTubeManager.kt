package com.example.domain

import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.service.OfoqInstallResultReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "SmartTubeManager"

sealed interface SmartTubeState {
    data object Idle : SmartTubeState
    data object Checking : SmartTubeState
    data class Downloading(
        val versionTag: String,
        val progressPercent: Int,
        val downloadedMb: Float,
        val totalMb: Float
    ) : SmartTubeState
    data class ReadyToInstall(
        val versionTag: String,
        val apkFilePath: String
    ) : SmartTubeState
    data class Error(val message: String) : SmartTubeState
}

/**
 * Detects, launches, or fetches & installs the official open-source SmartTube
 * Android TV YouTube client (100% ad-free TV playback) using Android's PackageInstaller.
 */
class SmartTubeManager(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    private val knownPackages = listOf(
        "com.teamsmart.videomanager.tv",
        "com.liskovsoft.smarttubetv.beta",
        "com.liskovsoft.smarttubetv",
        "org.smarttube.stable",
        "org.smarttube.beta"
    )

    fun findInstalledSmartTubePackage(): String? {
        val pm = context.packageManager
        for (pkg in knownPackages) {
            val installed = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(pkg, PackageManager.PackageInfoFlags.of(0))
                } else {
                    @Suppress("DEPRECATION")
                    pm.getPackageInfo(pkg, 0)
                }
                true
            }.getOrDefault(false)
            if (installed) return pkg
        }
        return null
    }

    fun launchInstalledSmartTube(): Boolean {
        val pkg = findInstalledSmartTubePackage() ?: return false
        return runCatching {
            val pm = context.packageManager
            val intent = pm.getLeanbackLaunchIntentForPackage(pkg)
                ?: pm.getLaunchIntentForPackage(pkg)
                ?: return false
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    suspend fun downloadLatestSmartTubeApk(
        isArabic: Boolean = true,
        onProgress: (SmartTubeState.Downloading) -> Unit
    ): SmartTubeState = withContext(Dispatchers.IO) {
        runCatching {
            val apiReq = Request.Builder()
                .url("https://api.github.com/repos/yuliskov/SmartTube/releases/latest")
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "OfoqTV-SmartTubeHelper/1.0")
                .get()
                .build()

            var tagName = "latest"
            var bestApkUrl = ""
            val deviceAbis = Build.SUPPORTED_ABIS.map { it.lowercase() }
            val prefersArm64 = deviceAbis.any { it.contains("arm64") }
            val prefersArm32 = deviceAbis.any { it.contains("armeabi") }

            client.newCall(apiReq).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext SmartTubeState.Error(
                        if (isArabic) "تعذر جلب إصدار SmartTube من GitHub (رمز ${resp.code})"
                        else "Could not fetch SmartTube release (HTTP ${resp.code})"
                    )
                }
                val json = JSONObject(resp.body?.string().orEmpty())
                tagName = json.optString("tag_name", "latest").ifBlank { "latest" }
                val assets = json.optJSONArray("assets")
                val apkCandidates = mutableListOf<Pair<String, String>>()
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val obj = assets.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "")
                        val url = obj.optString("browser_download_url", "")
                        if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                            apkCandidates += name.lowercase() to url
                        }
                    }
                }
                bestApkUrl = when {
                    apkCandidates.isEmpty() -> ""
                    prefersArm32 && !prefersArm64 -> apkCandidates.firstOrNull {
                        it.first.contains("armeabi") || it.first.contains("arm-v7a") || it.first.contains("armv7")
                    }?.second ?: apkCandidates.firstOrNull { !it.first.contains("x86") }?.second
                        ?: apkCandidates.first().second
                    prefersArm64 -> apkCandidates.firstOrNull {
                        it.first.contains("arm64")
                    }?.second ?: apkCandidates.firstOrNull {
                        !it.first.contains("x86")
                    }?.second ?: apkCandidates.first().second
                    else -> apkCandidates.first().second
                }
            }

            if (bestApkUrl.isBlank()) {
                return@withContext SmartTubeState.Error(
                    if (isArabic) "لم يتم العثور على ملف APK لـ SmartTube في الإصدار الأخير."
                    else "No downloadable SmartTube APK found in latest release."
                )
            }

            val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "SmartTube-TV.apk.part")
            val outFile = File(updatesDir, "SmartTube-TV.apk")
            if (tempFile.exists()) tempFile.delete()
            if (outFile.exists()) outFile.delete()

            val dlReq = Request.Builder()
                .url(bestApkUrl)
                .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                .header("User-Agent", "OfoqTV-SmartTubeHelper/1.0")
                .get()
                .build()

            client.newCall(dlReq).execute().use { resp ->
                if (!resp.isSuccessful) error("HTTP ${resp.code}")
                val body = resp.body ?: error("Empty download body")
                val totalBytes = body.contentLength().coerceAtLeast(1L)
                val totalMb = totalBytes / (1024f * 1024f)

                var downloaded = 0L
                var lastPct = -1
                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            downloaded += read
                            val pct = ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            if (pct != lastPct) {
                                lastPct = pct
                                onProgress(
                                    SmartTubeState.Downloading(
                                        versionTag = tagName,
                                        progressPercent = pct,
                                        downloadedMb = downloaded / (1024f * 1024f),
                                        totalMb = totalMb
                                    )
                                )
                            }
                        }
                        fos.flush()
                        runCatching { fos.fd.sync() }
                    }
                }
            }

            if (!tempFile.renameTo(outFile)) {
                tempFile.copyTo(outFile, overwrite = true)
                tempFile.delete()
            }

            // Basic ZIP/APK header check
            val validZip = runCatching {
                FileInputStream(outFile).use { fis ->
                    val h = ByteArray(4)
                    fis.read(h) == 4 && h[0] == 0x50.toByte() && h[1] == 0x4B.toByte()
                }
            }.getOrDefault(false)

            if (!validZip || outFile.length() < 1_000_000L) {
                outFile.delete()
                return@withContext SmartTubeState.Error(
                    if (isArabic) "ملف SmartTube غير مكتمل — أعد المحاولة."
                    else "Downloaded SmartTube APK is incomplete."
                )
            }

            SmartTubeState.ReadyToInstall(versionTag = tagName, apkFilePath = outFile.absolutePath)
        }.getOrElse { err ->
            Log.e(TAG, "SmartTube download error", err)
            SmartTubeState.Error(
                if (isArabic) "تعذر تنزيل SmartTube: ${err.localizedMessage ?: "تحقق من الإنترنت"}"
                else "SmartTube download failed: ${err.localizedMessage ?: "Check internet"}"
            )
        }
    }

    suspend fun installSmartTubeApk(apkFilePath: String): ApkInstallResult = withContext(Dispatchers.IO) {
        val apkFile = File(apkFilePath)
        if (!apkFile.exists()) return@withContext ApkInstallResult.FAILED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            withContext(Dispatchers.Main) {
                runCatching {
                    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                }
            }
            return@withContext ApkInstallResult.NEEDS_PERMISSION
        }

        val sessionOk = runCatching {
            val pi = context.packageManager.packageInstaller
            val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                setSize(apkFile.length())
            }
            val sessionId = pi.createSession(params)
            val session = pi.openSession(sessionId)
            try {
                FileInputStream(apkFile).use { input ->
                    session.openWrite("smarttube_tv.apk", 0, apkFile.length()).use { output ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val r = input.read(buf)
                            if (r == -1) break
                            output.write(buf, 0, r)
                        }
                        session.fsync(output)
                    }
                }
                val callback = Intent(context, OfoqInstallResultReceiver::class.java).apply {
                    action = "${context.packageName}.ACTION_INSTALL_RESULT"
                }
                val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
                } else {
                    PendingIntent.FLAG_UPDATE_CURRENT
                }
                val pendingIntent = PendingIntent.getBroadcast(context, sessionId + 700, callback, flags)
                session.commit(pendingIntent.intentSender)
                true
            } catch (t: Throwable) {
                runCatching { pi.abandonSession(sessionId) }
                false
            } finally {
                runCatching { session.close() }
            }
        }.getOrDefault(false)

        if (sessionOk) return@withContext ApkInstallResult.LAUNCHED_SESSION

        // FileProvider fallback
        withContext(Dispatchers.Main) {
            runCatching {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
                val intent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, "application/vnd.android.package-archive")
                    clipData = ClipData.newRawUri("SmartTube-TV.apk", uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(intent)
                ApkInstallResult.LAUNCHED_INTENT_FALLBACK
            }.getOrDefault(ApkInstallResult.FAILED)
        }
    }
}
