package com.example.network

import android.content.Context
import android.net.Uri
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.provider.OpenableColumns
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import okio.source
import org.json.JSONObject
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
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
    val vpnConnected: Boolean = false,
    val mouseActive: Boolean = false,
    val screensaverTimeoutMinutes: Int = 3,
    val screensaverSlideSeconds: Int = 18,
    val screensaverCategoriesCsv: String = "NATURE,SACRED,LANDMARKS,SHAPES",
    val screensaverIncludePhonePhotos: Boolean = true,
    val screensaverKenBurns: Boolean = true,
    val screensaverBurnInProtection: Boolean = true,
    val githubUpdateRepo: String = "",
    val activeInputFieldLabel: String = "",
    val blockOldScreensaverAndGuardWake: Boolean = true,
    val adhanAlertEnabled: Boolean = true,
    val preAdhanReminderMinutes: Int = 10,
    val khushuAutoDuckEnabled: Boolean = true,
    val floatingAdhanOverlayEnabled: Boolean = true,
    val autoNightDimEnabled: Boolean = false,
    val manualNightDimActive: Boolean = false,
    val nightDimStrength: Int = 2,
    val autoMorningEveningAzkar: Boolean = true,
    val azkarVoiceEnabled: Boolean = true,
    val isSpiritualAudioPlaying: Boolean = false,
    val ambientGlowLevel: Int = 2,
    val ambientGlowAnimated: Boolean = true,
    val ytAdAutoSkipEnabled: Boolean = true,
    val ytAdAutoMuteEnabled: Boolean = true,
    val dnsLocalAdBlockEnabled: Boolean = true,
    val ytAdsSkippedCount: Long = 0L,
    val vpnAdsBlockedCount: Long = 0L,
    val isSmartTubeInstalled: Boolean = false,
    val updateAvailableTag: String = "",
    val widgets: List<Pair<String, Boolean>>,
    val apps: List<Pair<String, String>> // packageName to label
)

class PhoneLanClient(private val context: Context) {

    private val client = OkHttpClient.Builder()
        .connectTimeout(3, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val _discoveredTvs = MutableStateFlow<List<DiscoveredTv>>(emptyList())
    val discoveredTvs: StateFlow<List<DiscoveredTv>> = _discoveredTvs.asStateFlow()

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private var nsdManager: NsdManager? = null
    private var discoveryListener: NsdManager.DiscoveryListener? = null
    private var isNsdDiscovering = false
    private var activeScanJob: Job? = null

    fun startDiscovery(scope: CoroutineScope, selfLocalIp: String? = null) {
        startNsdDiscovery(selfLocalIp)
        activeScanJob?.cancel()
        activeScanJob = scope.launch(Dispatchers.IO) {
            _isScanning.value = true
            try {
                // Layer 1 (Fastest ~50ms): UDP Broadcast Probe across LAN
                runUdpBroadcastProbe(selfLocalIp)
                // Layer 2 (~1.5s): Parallel /24 subnet scan on port 8765 for routers that block broadcast/mDNS
                if (!selfLocalIp.isNullOrBlank() && selfLocalIp != "127.0.0.1") {
                    runFastSubnetScan(selfLocalIp)
                }
            } finally {
                _isScanning.value = false
            }
        }
    }

    private fun addDiscoveredTv(tv: DiscoveredTv, selfLocalIp: String?) {
        if (tv.hostIp.isBlank() || tv.hostIp == "127.0.0.1" || tv.hostIp == selfLocalIp) return
        val current = _discoveredTvs.value.filterNot { it.hostIp == tv.hostIp }
        _discoveredTvs.value = current + tv
    }

    private suspend fun runUdpBroadcastProbe(selfLocalIp: String?) = withContext(Dispatchers.IO) {
        val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
        val lock = runCatching {
            wifi?.createMulticastLock("OfoqPhoneDiscoverLock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
        }.getOrNull()

        try {
            DatagramSocket().use { sock ->
                sock.broadcast = true
                sock.soTimeout = 450
                val probeBytes = OFOQ_DISCOVERY_PROBE.toByteArray(StandardCharsets.UTF_8)
                val targets = buildList {
                    add("255.255.255.255")
                    if (!selfLocalIp.isNullOrBlank() && selfLocalIp.count { it == '.' } == 3) {
                        val prefix = selfLocalIp.substringBeforeLast('.')
                        add("$prefix.255")
                    }
                }.distinct()

                repeat(2) { round ->
                    targets.forEach { target ->
                        runCatching {
                            val packet = DatagramPacket(
                                probeBytes,
                                probeBytes.size,
                                InetAddress.getByName(target),
                                OFOQ_UDP_DISCOVERY_PORT
                            )
                            sock.send(packet)
                        }
                    }
                    val deadline = System.currentTimeMillis() + 550L
                    val buf = ByteArray(512)
                    while (isActive && System.currentTimeMillis() < deadline) {
                        try {
                            val reply = DatagramPacket(buf, buf.size)
                            sock.receive(reply)
                            val ip = reply.address?.hostAddress ?: continue
                            val text = String(reply.data, 0, reply.length, StandardCharsets.UTF_8).trim()
                            if (text.startsWith(OFOQ_DISCOVERY_REPLY_PREFIX)) {
                                val rest = text.removePrefix(OFOQ_DISCOVERY_REPLY_PREFIX).split("|")
                                val name = rest.getOrNull(0)?.ifBlank { "Ofoq TV" } ?: "Ofoq TV"
                                val port = rest.getOrNull(1)?.toIntOrNull() ?: OFOQ_LAN_PORT
                                addDiscoveredTv(DiscoveredTv(name = name, hostIp = ip, port = port), selfLocalIp)
                            }
                        } catch (_: SocketTimeoutException) {
                            break
                        } catch (_: Exception) {
                            break
                        }
                    }
                    if (round == 0 && _discoveredTvs.value.isEmpty()) {
                        delay(150L)
                    }
                }
            }
        } catch (e: Exception) {
            Log.w(TAG, "UDP discovery probe failed", e)
        } finally {
            runCatching { if (lock?.isHeld == true) lock.release() }
        }
    }

    private suspend fun runFastSubnetScan(selfLocalIp: String) = coroutineScope {
        if (selfLocalIp.count { it == '.' } != 3) return@coroutineScope
        val prefix = selfLocalIp.substringBeforeLast('.')
        val hosts = (1..254).map { "$prefix.$it" }.filter { it != selfLocalIp }
        // Probe in batches of 36 so total scan takes ~1.2–1.8 seconds without exhausting sockets
        hosts.chunked(36).forEach { batch ->
            if (!isActive) return@coroutineScope
            batch.map { candidateIp ->
                async(Dispatchers.IO) {
                    val open = runCatching {
                        Socket().use { s ->
                            s.connect(InetSocketAddress(candidateIp, OFOQ_LAN_PORT), 260)
                            true
                        }
                    }.getOrDefault(false)
                    if (open) {
                        val snap = fetchStatus(candidateIp, OFOQ_LAN_PORT)
                        if (snap != null) {
                            addDiscoveredTv(
                                DiscoveredTv(name = snap.tvName, hostIp = candidateIp, port = OFOQ_LAN_PORT),
                                selfLocalIp
                            )
                        }
                    }
                }
            }.awaitAll()
        }
    }

    private fun startNsdDiscovery(selfLocalIp: String?) {
        if (isNsdDiscovering) return
        runCatching {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            nsdManager = mgr
            val listener = object : NsdManager.DiscoveryListener {
                override fun onDiscoveryStarted(regType: String) {
                    isNsdDiscovering = true
                }

                override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                    if (serviceInfo.serviceType.contains("_ofoqtv")) {
                        resolveService(mgr, serviceInfo, selfLocalIp)
                    }
                }

                override fun onServiceLost(serviceInfo: NsdServiceInfo) {}

                override fun onDiscoveryStopped(serviceType: String) {
                    isNsdDiscovering = false
                }

                override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                    isNsdDiscovering = false
                }

                override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                    isNsdDiscovering = false
                }
            }
            discoveryListener = listener
            mgr.discoverServices(OFOQ_NSD_SERVICE_TYPE, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            Log.w(TAG, "NSD discovery failed", it)
        }
    }

    @Suppress("DEPRECATION")
    private fun resolveService(mgr: NsdManager, serviceInfo: NsdServiceInfo, selfLocalIp: String?) {
        runCatching {
            mgr.resolveService(serviceInfo, object : NsdManager.ResolveListener {
                override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {}
                override fun onServiceResolved(info: NsdServiceInfo) {
                    val host = info.host?.hostAddress ?: return
                    addDiscoveredTv(
                        DiscoveredTv(
                            name = info.serviceName,
                            hostIp = host,
                            port = info.port
                        ),
                        selfLocalIp
                    )
                }
            })
        }
    }

    fun stopDiscovery() {
        activeScanJob?.cancel()
        activeScanJob = null
        _isScanning.value = false
        runCatching {
            val listener = discoveryListener ?: return
            nsdManager?.stopServiceDiscovery(listener)
        }
        discoveryListener = null
        isNsdDiscovering = false
    }

    suspend fun fetchStatus(hostIp: String, port: Int = OFOQ_LAN_PORT): RemoteTvSnapshot? =
        withContext(Dispatchers.IO) {
            if (hostIp.isBlank()) return@withContext null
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
                        vpnConnected = json.optBoolean("vpnConnected", false),
                        mouseActive = json.optBoolean("mouseActive", false),
                        screensaverTimeoutMinutes = json.optInt("screensaverTimeoutMinutes", 3),
                        screensaverSlideSeconds = json.optInt("screensaverSlideSeconds", 18),
                        screensaverCategoriesCsv = json.optString("screensaverCategoriesCsv", "NATURE,SACRED,LANDMARKS,SHAPES"),
                        screensaverIncludePhonePhotos = json.optBoolean("screensaverIncludePhonePhotos", true),
                        screensaverKenBurns = json.optBoolean("screensaverKenBurns", true),
                        screensaverBurnInProtection = json.optBoolean("screensaverBurnInProtection", true),
                        githubUpdateRepo = json.optString("githubUpdateRepo", ""),
                        activeInputFieldLabel = json.optString("activeInputFieldLabel", ""),
                        blockOldScreensaverAndGuardWake = json.optBoolean("blockOldScreensaverAndGuardWake", true),
                        adhanAlertEnabled = json.optBoolean("adhanAlertEnabled", true),
                        preAdhanReminderMinutes = json.optInt("preAdhanReminderMinutes", 10),
                        khushuAutoDuckEnabled = json.optBoolean("khushuAutoDuckEnabled", true),
                        floatingAdhanOverlayEnabled = json.optBoolean("floatingAdhanOverlayEnabled", true),
                        autoNightDimEnabled = json.optBoolean("autoNightDimEnabled", false),
                        manualNightDimActive = json.optBoolean("manualNightDimActive", false),
                        nightDimStrength = json.optInt("nightDimStrength", 2),
                        autoMorningEveningAzkar = json.optBoolean("autoMorningEveningAzkar", true),
                        azkarVoiceEnabled = json.optBoolean("azkarVoiceEnabled", true),
                        isSpiritualAudioPlaying = json.optBoolean("isSpiritualAudioPlaying", false),
                        ambientGlowLevel = json.optInt("ambientGlowLevel", 2),
                        ambientGlowAnimated = json.optBoolean("ambientGlowAnimated", true),
                        ytAdAutoSkipEnabled = json.optBoolean("ytAdAutoSkipEnabled", true),
                        ytAdAutoMuteEnabled = json.optBoolean("ytAdAutoMuteEnabled", true),
                        dnsLocalAdBlockEnabled = json.optBoolean("dnsLocalAdBlockEnabled", true),
                        ytAdsSkippedCount = json.optLong("ytAdsSkippedCount", 0L),
                        vpnAdsBlockedCount = json.optLong("vpnAdsBlockedCount", 0L),
                        isSmartTubeInstalled = json.optBoolean("isSmartTubeInstalled", false),
                        updateAvailableTag = json.optString("updateAvailableTag", ""),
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
        if (hostIp.isBlank()) return@withContext Result.failure(IllegalStateException("No TV IP connected"))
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
        if (hostIp.isBlank()) return@withContext Result.failure(IllegalStateException("No TV IP connected"))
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
