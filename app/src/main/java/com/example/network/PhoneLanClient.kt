package com.example.network

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private const val TAG = "PhoneLanClient"

data class DiscoveredTv(
    val name: String,
    val hostIp: String,
    val port: Int = OFOQ_LAN_PORT
)

data class RemoteTvSnapshot(
    val tvName: String,
    val languageCode: String,
    val wallpaperKey: String,
    val accentKey: String,
    val sceneName: String,
    val cityKey: String,
    val isAmbientMode: Boolean,
    val volumePercent: Int,
    val isMuted: Boolean,
    val mediaCount: Int,
    val widgets: List<Pair<String, Boolean>>,
    val apps: List<Pair<String, String>> // packageName to label
)

class PhoneLanClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isDiscovering = false

    fun startDiscovery() {
        if (isDiscovering) return
        runCatching {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            nsdManager = mgr
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    isDiscovering = true
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (serviceInfo.serviceType.contains("_ofoqtv")) {
                        resolveService(mgr, serviceInfo)
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                    _discoveredTvs.value = _discoveredTvs.value.filterNot {
                        it.name == serviceInfo.serviceName
                    }
                }

                override fun onDiscoveryStopped(serviceType: String) {
                    isDiscovering = false
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    isDiscovering = false
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    isDiscovering = false
                }
            }
            discoveryListener = listener
            mgr.discoverServices(OFOQ_NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            Log.w(TAG, "NSD discovery failed", it)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(mgr: NsdManager, serviceInfo: NsdServiceInfo) {
        runCatching {
            mgr.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress ?: return
                    val discovered = DiscoveredTv(
                        name = info.serviceName,
                        hostIp = host,
                        port = info.port
                    )
                    val current = _discoveredTvs.value.filterNot { it.hostIp == host }
                    _discoveredTvs.value = current + discovered
                }
            })
        }
    }

    fun stopDiscovery() {
        runCatching {
            val listener = discoveryListener ?: return
            nsdManager?.stopServiceDiscovery(listener)
        }
        discoveryListener = null
        isDiscovering = false
    }

    suspend fun fetchStatus(hostIp: String, port: Int = OFOQ_LAN_PORT): RemoteTvSnapshot? =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("http://$hostIp:$port/status")
                    .get()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use null
                    val raw = resp.body?.string() ?: return@use null
                    val json = JSONObject(raw)
                    val widgetsJson = json.optJSONArray("widgets")
                    val widgets = buildList {
                        if (widgetsJson != null) {
                            for (i in 0 until widgetsJson.length()) {
                                val obj = widgetsJson.getJSONObject(i)
                                add(obj.getString("id") to obj.getBoolean("enabled"))
                            }
                        }
                    }
                    val appsJson = json.optJSONArray("apps")
                    val apps = buildList {
                        if (appsJson != null) {
                            for (i in 0 until appsJson.length()) {
                                val obj = appsJson.getJSONObject(i)
                                add(obj.getString("packageName") to obj.getString("label"))
                            }
                        }
                    }
                    RemoteTvSnapshot(
                        tvName = json.optString("tvName", "Ofoq TV"),
                        languageCode = json.optString("language", "ar"),
                        wallpaperKey = json.optString("wallpaper", "aurora"),
                        accentKey = json.optString("accent", "sapphire"),
                        sceneName = json.optString("sceneName", ""),
                        cityKey = json.optString("cityKey", "riyadh"),
                        isAmbientMode = json.optBoolean("isAmbient", false),
                        volumePercent = json.optInt("volume", 50),
                        isMuted = json.optBoolean("isMuted", false),
                        mediaCount = json.optInt("mediaCount", 0),
                        widgets = widgets,
                        apps = apps
                    )
                }
            }.getOrNull()
        }

    suspend fun sendCommand(
        hostIp: String,
        action: String,
        payload: JSONObject = JSONObject(),
        port: Int = OFOQ_LAN_PORT
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val bodyJson = JSONObject().apply {
                put("action", action)
                put("payload", payload)
            }.toString()
            val req = Request.Builder()
                .url("http://$hostIp:$port/command")
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                val text = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("HTTP ${resp.code}: $text")
                }
                val parsed = runCatching { JSONObject(text) }.getOrNull()
                parsed?.optString("message", "OK") ?: "OK"
            }
        }
    }

    suspend fun uploadFileToTv(
        hostIp: String,
        uri: Uri,
        autoDisplay: Boolean,
        autoWallpaper: Boolean,
        port: Int = OFOQ_LAN_PORT
    ): Result<Pair<String, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var displayName = "shared_${System.currentTimeMillis()}"
            var sizeBytes = -1L

            resolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (cursor.moveToFirst()) {
                    if (nameIdx >= 0) displayName = cursor.getString(nameIdx) ?: displayName
                    if (sizeIdx >= 0) sizeBytes = cursor.getLong(sizeIdx)
                }
            }
            val mimeType = resolver.getType(uri) ?: "application/octet-stream"

            // If cursor didn't give exact length, buffer into bytes for reliable Content-Length
            val finalBytes: ByteArray? = if (sizeBytes <= 0L) {
                resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: error("Cannot read selected file")
            } else null

            val resolvedLength = finalBytes?.size?.toLong() ?: sizeBytes

            val requestBody = if (finalBytes != null) {
                finalBytes.toRequestBody(mimeType.toMediaType())
            } else {
                object : RequestBody() {
                    override fun contentType() = mimeType.toMediaType()
                    override fun contentLength() = resolvedLength
                    override fun writeTo(sink: BufferedSink) {
                        resolver.openInputStream(uri)?.use { input ->
                            sink.writeAll(input.source())
                        } ?: error("Cannot open file stream")
                    }
                }
            }

            val req = Request.Builder()
                .url("http://$hostIp:$port/upload")
                .header("X-File-Name", URLEncoder.encode(displayName, "UTF-8"))
                .header("X-Mime-Type", URLEncoder.encode(mimeType, "UTF-8"))
                .header("X-Auto-Display", autoDisplay.toString())
                .header("X-Auto-Wallpaper", autoWallpaper.toString())
                .post(requestBody)
                .build()

            client.newCall(req).execute().use { resp ->
                val respStr = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) error("Upload failed (${resp.code}): $respStr")
                displayName to resolvedLength
            }
        }
    }
}
