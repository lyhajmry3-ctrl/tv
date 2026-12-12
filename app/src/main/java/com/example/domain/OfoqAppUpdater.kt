package com.example.domain

import android.app.PendingIntent
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import androidx.core.content.FileProvider
import com.example.BuildConfig
import com.example.service.OfoqInstallResultReceiver
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

private const val TAG = "OfoqAppUpdater"
private const val MIN_VALID_APK_BYTES = 500_000L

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
        val apkFilePath: String,
        val signatureMismatch: Boolean = false,
        val installedCertShort: String = "",
        val downloadedCertShort: String = ""
    ) : AppUpdateState

    data class Error(val message: String) : AppUpdateState
}

enum class ApkInstallResult {
    LAUNCHED_SESSION,
    LAUNCHED_INTENT_FALLBACK,
    NEEDS_PERMISSION,
    FAILED
}

private data class ApkInspectionResult(
    val isValid: Boolean,
    val errorMessage: String = "",
    val signatureMismatch: Boolean = false,
    val installedCertShort: String = "",
    val downloadedCertShort: String = ""
)

class OfoqAppUpdater(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun currentVersionCode(): Int = BuildConfig.VERSION_CODE

    fun currentVersionName(): String = BuildConfig.VERSION_NAME

    fun installedSigningFingerprintShort(): String {
        return getInstalledCertSha256().take(17)
    }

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
            // Store inside persistent filesDir/updates so Chinese TV cache cleaners never delete the APK mid-install
            val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
            val tempFile = File(updatesDir, "OfoqTV-Update.apk.part")
            val outFile = File(updatesDir, "OfoqTV-Update.apk")
            if (tempFile.exists()) tempFile.delete()
            if (outFile.exists()) outFile.delete()

            val req = Request.Builder()
                .url(apkUrl)
                .header("Accept", "application/octet-stream, application/vnd.android.package-archive, */*")
                .header("User-Agent", "OfoqTV-Updater/${BuildConfig.VERSION_NAME}")
                .get()
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}")
                }
                val contentType = resp.header("Content-Type").orEmpty()
                if (contentType.contains("text/html", ignoreCase = true)) {
                    error(
                        if (isArabic) "تم استلام صفحة ويب بدلاً من ملف APK — تأكد أن مستودع GitHub عام."
                        else "Received HTML page instead of APK — verify GitHub release is public."
                    )
                }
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
                                    AppUpdateState.Downloading(
                                        latestTag = latestTag,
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

            // Verify APK integrity, versionCode, and signing certificate BEFORE launching Android installer
            val inspection = inspectDownloadedApk(outFile, isArabic = isArabic)
            if (!inspection.isValid) {
                outFile.delete()
                return@withContext AppUpdateState.Error(inspection.errorMessage)
            }

            AppUpdateState.ReadyToInstall(
                latestTag = latestTag,
                apkFilePath = outFile.absolutePath,
                signatureMismatch = inspection.signatureMismatch,
                installedCertShort = inspection.installedCertShort,
                downloadedCertShort = inspection.downloadedCertShort
            )
        }.getOrElse { err ->
            Log.e(TAG, "APK download failed", err)
            AppUpdateState.Error(
                if (isArabic) "فشل تنزيل التحديث: ${err.localizedMessage ?: "خطأ في الاتصال"}"
                else "Download failed: ${err.localizedMessage ?: "Network error"}"
            )
        }
    }

    /**
     * Installs the downloaded APK using Android's official [PackageInstaller.Session] API first
     * (streams bytes directly into PackageManagerService, eliminating Chinese TV FileProvider
     * "تعذر فتح الحزمة" errors), with an upgraded FileProvider + ClipData fallback.
     */
    suspend fun installDownloadedApk(apkFilePath: String): ApkInstallResult = withContext(Dispatchers.IO) {
        val file = File(apkFilePath)
        if (!file.exists() || file.length() < MIN_VALID_APK_BYTES) return@withContext ApkInstallResult.FAILED

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            if (!context.packageManager.canRequestPackageInstalls()) {
                withContext(Dispatchers.Main) {
                    openUnknownSourcesSettings()
                }
                return@withContext ApkInstallResult.NEEDS_PERMISSION
            }
        }

        // Tier 1: Official PackageInstaller.Session (works cleanly on Android TV & Phones without FileProvider issues)
        val sessionCommitted = runCatching {
            installViaPackageInstallerSession(file)
        }.onFailure { err ->
            Log.w(TAG, "PackageInstaller.Session failed; trying Intent fallback", err)
        }.getOrDefault(false)

        if (sessionCommitted) {
            return@withContext ApkInstallResult.LAUNCHED_SESSION
        }

        // Tier 2: Upgraded FileProvider Intent fallback (explicit grantUriPermission + ClipData)
        return@withContext withContext(Dispatchers.Main) {
            installViaIntentFallback(file)
        }
    }

    fun openSafeUninstallDialog(): Boolean {
        return runCatching {
            val intent = Intent(Intent.ACTION_DELETE).apply {
                data = Uri.parse("package:${context.packageName}")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.onFailure {
            Log.w(TAG, "Failed to launch uninstall dialog", it)
        }.getOrDefault(false)
    }

    private fun openUnknownSourcesSettings() {
        val opened = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val permIntent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(permIntent)
                true
            } else {
                false
            }
        }.getOrDefault(false)

        if (!opened) {
            runCatching {
                val detailsIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.parse("package:${context.packageName}")
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(detailsIntent)
            }
        }
    }

    private fun installViaPackageInstallerSession(apkFile: File): Boolean {
        val packageInstaller = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apkFile.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }

        var sessionId = -1
        var session: PackageInstaller.Session? = null
        return try {
            sessionId = packageInstaller.createSession(params)
            session = packageInstaller.openSession(sessionId)

            FileInputStream(apkFile).use { input ->
                session.openWrite("ofoq_update.apk", 0, apkFile.length()).use { output ->
                    val buffer = ByteArray(32 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read == -1) break
                        output.write(buffer, 0, read)
                    }
                    session.fsync(output)
                }
            }

            val callbackIntent = Intent(context, OfoqInstallResultReceiver::class.java).apply {
                action = "${context.packageName}.ACTION_INSTALL_RESULT"
            }
            val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_MUTABLE
            } else {
                PendingIntent.FLAG_UPDATE_CURRENT
            }
            val pendingIntent = PendingIntent.getBroadcast(
                context,
                sessionId,
                callbackIntent,
                flags
            )

            session.commit(pendingIntent.intentSender)
            true
        } catch (err: Throwable) {
            Log.e(TAG, "Error committing PackageInstaller session", err)
            if (sessionId != -1) {
                runCatching { packageInstaller.abandonSession(sessionId) }
            }
            false
        } finally {
            runCatching { session?.close() }
        }
    }

    private fun installViaIntentFallback(apkFile: File): ApkInstallResult {
        val uri = runCatching {
            FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
        }.getOrElse {
            Log.e(TAG, "FileProvider URI creation failed", it)
            return ApkInstallResult.FAILED
        }

        val mime = "application/vnd.android.package-archive"
        val candidateIntents = listOf(
            @Suppress("DEPRECATION")
            Intent(Intent.ACTION_INSTALL_PACKAGE).apply {
                data = uri
                putExtra(Intent.EXTRA_NOT_UNKNOWN_SOURCE, true)
                putExtra(Intent.EXTRA_INSTALLER_PACKAGE_NAME, context.packageName)
                clipData = ClipData.newRawUri("OfoqTV-Update.apk", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                clipData = ClipData.newRawUri("OfoqTV-Update.apk", uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in candidateIntents) {
            val resolved = runCatching {
                context.packageManager.queryIntentActivities(intent, PackageManager.MATCH_DEFAULT_ONLY)
            }.getOrDefault(emptyList())

            resolved.forEach { info ->
                runCatching {
                    context.grantUriPermission(
                        info.activityInfo.packageName,
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }
            }

            val launched = runCatching {
                context.startActivity(intent)
                true
            }.getOrDefault(false)

            if (launched) return ApkInstallResult.LAUNCHED_INTENT_FALLBACK
        }
        return ApkInstallResult.FAILED
    }

    private fun inspectDownloadedApk(apkFile: File, isArabic: Boolean): ApkInspectionResult {
        if (!apkFile.exists() || apkFile.length() < MIN_VALID_APK_BYTES) {
            return ApkInspectionResult(
                isValid = false,
                errorMessage = if (isArabic) {
                    "ملف التحديث غير مكتمل أو صغير جداً — أعد التنزيل."
                } else {
                    "Downloaded APK is incomplete — please retry."
                }
            )
        }

        // Verify ZIP/APK header magic bytes (PK\x03\x04)
        val hasZipHeader = runCatching {
            FileInputStream(apkFile).use { fis ->
                val header = ByteArray(4)
                fis.read(header) == 4 &&
                    header[0] == 0x50.toByte() &&
                    header[1] == 0x4B.toByte() &&
                    header[2] == 0x03.toByte() &&
                    header[3] == 0x04.toByte()
            }
        }.getOrDefault(false)

        if (!hasZipHeader) {
            return ApkInspectionResult(
                isValid = false,
                errorMessage = if (isArabic) {
                    "الملف الذي تم تنزيله ليس حزمة APK صالحة — تحقق من إصدار GitHub وأعد المحاولة."
                } else {
                    "Downloaded file is not a valid APK archive — check GitHub release and retry."
                }
            )
        }

        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }

        val archiveInfo: PackageInfo? = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(apkFile.absolutePath, flags)
            }
        }.getOrNull()

        if (archiveInfo == null) {
            return ApkInspectionResult(
                isValid = false,
                errorMessage = if (isArabic) {
                    "تعذر تحليل حزمة التحديث — قد يكون الملف تالفاً أو غير متوافق مع إصدار النظام."
                } else {
                    "Could not parse downloaded APK package — file may be corrupted or incompatible."
                }
            )
        }

        if (archiveInfo.packageName != context.packageName) {
            return ApkInspectionResult(
                isValid = false,
                errorMessage = if (isArabic) {
                    "معرّف الحزمة (${archiveInfo.packageName}) لا يطابق تطبيق أفق TV."
                } else {
                    "Package ID (${archiveInfo.packageName}) does not match Ofoq TV."
                }
            )
        }

        val archiveVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            archiveInfo.longVersionCode
        } else {
            @Suppress("DEPRECATION")
            archiveInfo.versionCode.toLong()
        }
        val installedVersionCode = currentVersionCode().toLong()
        if (archiveVersionCode < installedVersionCode) {
            return ApkInspectionResult(
                isValid = false,
                errorMessage = if (isArabic) {
                    "النسخة التي تم تنزيلها (بناء $archiveVersionCode) أقدم من النسخة المثبتة حالياً (بناء $installedVersionCode)."
                } else {
                    "Downloaded APK (build $archiveVersionCode) is older than installed build ($installedVersionCode)."
                }
            )
        }

        val installedCert = getInstalledCertSha256()
        val downloadedCert = extractCertSha256(archiveInfo)
        val mismatch = installedCert.isNotBlank() && downloadedCert.isNotBlank() && installedCert != downloadedCert
        Log.d(
            TAG,
            "APK inspect ok: pkg=${archiveInfo.packageName} ver=$archiveVersionCode mismatch=$mismatch installed=${installedCert.take(12)} downloaded=${downloadedCert.take(12)}"
        )

        return ApkInspectionResult(
            isValid = true,
            signatureMismatch = mismatch,
            installedCertShort = installedCert.take(17),
            downloadedCertShort = downloadedCert.take(17)
        )
    }

    private fun getInstalledCertSha256(): String {
        val pm = context.packageManager
        val flags = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            PackageManager.GET_SIGNING_CERTIFICATES
        } else {
            @Suppress("DEPRECATION")
            PackageManager.GET_SIGNATURES
        }
        val pkgInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(context.packageName, PackageManager.PackageInfoFlags.of(flags.toLong()))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(context.packageName, flags)
            }
        }.getOrNull() ?: return ""
        return extractCertSha256(pkgInfo)
    }

    private fun extractCertSha256(pkgInfo: PackageInfo): String {
        val certBytes: ByteArray? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val signingInfo = pkgInfo.signingInfo
            val sigs = if (signingInfo?.hasMultipleSigners() == true) {
                signingInfo.apkContentsSigners
            } else {
                signingInfo?.signingCertificateHistory
            }
            sigs?.firstOrNull()?.toByteArray()
        } else {
            @Suppress("DEPRECATION")
            pkgInfo.signatures?.firstOrNull()?.toByteArray()
        }
        if (certBytes == null) return ""
        val digest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        return digest.joinToString(":") { b -> "%02X".format(b) }
    }

    private fun extractBuildNumber(tag: String): Int {
        // Matches e.g. "v1.0.9-build.29947110", "v1.0-build.14", "v1.0.14", or "build-14"
        Regex("""build[._-]?(\d+)""", RegexOption.IGNORE_CASE).find(tag)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        Regex("""\d+\.\d+\.(\d+)""").find(tag)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        Regex("""(\d+)$""").find(tag)
            ?.groupValues?.getOrNull(1)?.toIntOrNull()?.let { return it }
        return 0
    }
}
