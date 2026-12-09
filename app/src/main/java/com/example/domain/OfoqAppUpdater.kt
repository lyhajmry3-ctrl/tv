package com.example.domain

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

private const val TAG = "OfoqAppUpdater"

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(
        val currentVersionName: String,
        val currentBuild: Int,
        val latestTag: String
    ) : AppUpdateState

    data class UpdateAvailable(
        val latestTag: String,
        val remoteBuild: Int,
        val releaseNotes: String,
        val apkUrl: String,
        val apkSizeBytes: Long
    ) : AppUpdateState

    data class Downloading(
        val latestTag: String,
        val progressPercent: Int,
        val downloadedMb: Float,
        val totalMb: Float
    ) : AppUpdateState

    data class ReadyToInstall(
        val latestTag: String,
        val apkFilePath: String
    ) : AppUpdateState

    data class Error(val message: String) : AppUpdateState
}

enum class ApkInstallResult {
    LAUNCHED_INSTALLER,
    NEEDS_PERMISSION,
    FAILED
}

class OfoqAppUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    fun currentVersionName(): String = BuildConfig.VERSION_NAME

    fun normalizeRepoSlug(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .removePrefix("www.")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        val parts = cleaned.split("/").filter { it.isNotBlank() }
        return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
    }

    suspend fun checkLatestRelease(repoInput: String, isArabic: Boolean = true): AppUpdateState =
        withContext(Dispatchers.IO) {
            val slug = normalizeRepoSlug(repoInput)
            if (slug.isBlank()) {
                return@withContext AppUpdateState.Error(
                    if (isArabic) "أدخل اسم مستودع GitHub أولاً بصيغة username/repo"
                    else "Enter your GitHub repository first (e.g. username/repo)"
                )
            }

            runCatching {
                val url = "https://api.github.com/repos/$slug/releases/latest"
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "OfoqTV-Updater/${BuildConfig.VERSION_NAME}")
                    .get()
                    .build()

                client.newCall(req).execute().use { resp ->
                    val bodyStr = resp.body?.string().orEmpty()
                    if (resp.code == 404) {
                        return@withContext AppUpdateState.Error(
                            if (isArabic) "لم يتم العثور على إصدارات منشورة في ($slug). تأكد من الاسم ومن وجود Release عام."
                            else "No public releases found in ($slug). Verify repository name."
                        )
                    }
                    if (!resp.isSuccessful) {
                        return@withContext AppUpdateState.Error(
                            if (isArabic) "تعذر الاتصال بـ GitHub (رمز ${resp.code})"
                            else "GitHub check failed (HTTP ${resp.code})"
                        )
                    }

                    val json = JSONObject(bodyStr)
                    val tagName = json.optString("tag_name", "").ifBlank { json.optString("name", "latest") }
                    val notes = json.optString("body", "").take(300)
                    val assets = json.optJSONArray("assets")

                    var apkUrl = ""
                    var apkSize = 0L
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val asset = assets.optJSONObject(i) ?: continue
                            val name = asset.optString("name", "")
                            if (name.endsWith(".apk", ignoreCase = true)) {
                                apkUrl = asset.optString("browser_download_url", "")
                                apkSize = asset.optLong("size", 0L)
                                break
                            }
                        }
                    }

                    if (apkUrl.isBlank()) {
                        return@withContext AppUpdateState.Error(
                            if (isArabic) "الإصدار ($tagName) لا يحتوي على ملف APK قابل للتنزيل."
                            else "Release ($tagName) has no downloadable APK asset."
                        )
                    }

                    val remoteBuild = extractBuildNumber(tagName)
                    val localBuild = currentVersionCode()

                    if (remoteBuild > localBuild || (remoteBuild == 0 && tagName != "v${currentVersionName()}")) {
                        AppUpdateState.UpdateAvailable(
                            latestTag = tagName,
                            remoteBuild = remoteBuild,
                            releaseNotes = notes,
                            apkUrl = apkUrl,
                            apkSizeBytes = apkSize
                        )
                    } else {
                        AppUpdateState.UpToDate(
                            currentVersionName = currentVersionName(),
                            currentBuild = localBuild,
                            latestTag = tagName
                        )
                    }
                }
            }.getOrElse { err ->
                Log.w(TAG, "Update check failed", err)
                AppUpdateState.Error(
                    if (isArabic) "تعذر فحص التحديثات: ${err.localizedMessage ?: "لا يوجد إنترنت"}"
                    else "Update check failed: ${err.localizedMessage ?: "No internet"}"
                )
            }
        }

    suspend fun downloadApk(
        apkUrl: String,
        latestTag: String,
        isArabic: Boolean = true,
        onProgress: (AppUpdateState.Downloading) -> Unit
    ): AppUpdateState = withContext(Dispatchers.IO) {
        runCatching {
            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            val outFile = File(updatesDir, "OfoqTV-Update.apk")
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl)
                .header("User-Agent", "OfoqTV-Updater/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}")
                }
                val body = resp.body ?: error("Empty download body")
                val totalBytes = body.contentLength().coerceAtLeast(1L)
                val totalMb = totalBytes / (1024f * 1024f)

                var downloaded = 0L
                var lastPct = -1
                body.byteStream().use { input ->
                    FileOutputStream(outFile).use { fos ->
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
                                    AppUpdateState.Downloading(
                                        latestTag = latestTag,
                                        progressPercent = pct,
                                        downloadedMb = downloaded / (1024f * 1024f),
                                        totalMb = totalMb
                                    )
                                )
                            }
                        }
                    }
                }
            }
            AppUpdateState.ReadyToInstall(latestTag = latestTag, apkFilePath = outFile.absolutePath)
        }.getOrElse { err ->
            Log.e(TAG, "APK download failed", err)
            AppUpdateState.Error(
                if (isArabic) "فشل تنزيل التحديث: ${err.localizedMessage ?: "خطأ في الاتصال"}"
                else "Download failed: ${err.localizedMessage ?: "Network error"}"
            )
        }
    }

    fun installDownloadedApk(apkFilePath: String): ApkInstallResult {
        val file = File(apkFilePath)
        if (!file.exists()) return ApkInstallResult.FAILED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                runCatching {
                    val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(permIntent)
                }
                return ApkInstallResult.NEEDS_PERMISSION
            }
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            ApkInstallResult.LAUNCHED_INSTALLER
        }.onFailure {
            Log.e(TAG, "Failed to launch APK installer", it)
        }.getOrDefault(ApkInstallResult.FAILED)
    }

    private fun extractBuildNumber(tag: String): Int {
        // Matches e.g. "v1.0-build.14" or "v1.0.14" or "build-14"
        Regex("""build[._-]?(\d+)""", RegexOption.IGNORE_CASE).find(tag)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        Regex("""\d+\.\d+\.(\d+)""").find(tag)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        Regex("""(\d+)$""").find(tag)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return 0
    }
}
