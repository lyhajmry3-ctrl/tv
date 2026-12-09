package com.example.network

import android.content.Context
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.URLDecoder
import java.nio.charset.StandardCharsets

private const val TAG = "TvLanServer"
const val OFOQ_LAN_PORT = 8765
const val OFOQ_UDP_DISCOVERY_PORT = 8766
const val OFOQ_NSD_SERVICE_TYPE = "_ofoqtv._tcp."
const val OFOQ_DISCOVERY_PROBE = "OFOQ_TV_DISCOVER_V1"
const val OFOQ_DISCOVERY_REPLY_PREFIX = "OFOQ_TV_HERE_V1|"

data class ReceivedFilePayload(
    val fileName: String,
    val localPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val autoDisplay: Boolean,
    val autoWallpaper: Boolean
)

class TvLanServer(
    private val context: Context,
    private val scope: CoroutineScope,
    private val tvNameProvider: () -> String = { "Ofoq TV" },
    private val statusProvider: suspend () -> JSONObject,
    private val commandHandler: suspend (action: String, payload: JSONObject) -> Pair<Boolean, String>,
    private val fileHandler: suspend (ReceivedFilePayload) -> Unit
) {
    private var serverSocket: ServerSocket? = null
    private var udpSocket: DatagramSocket? = null
    private var serverJob: Job? = null
    private var udpJob: Job? = null
    private var nsdManager: NsdManager? = null
    private var registrationListener: NsdManager.RegistrationListener? = null
    private var multicastLock: WifiManager.MulticastLock? = null

    @Volatile
    var isRunning: Boolean = false
        private set

    fun start(serviceName: String = "OfoqTV") {
        if (isRunning) return
        startUdpDiscoveryResponder()
        serverJob = scope.launch(Dispatchers.IO) {
            var attempt = 0
            while (isActive && attempt < 5) {
                attempt++
                try {
                    val socket = ServerSocket().apply {
                        reuseAddress = true
                        bind(InetSocketAddress("0.0.0.0", OFOQ_LAN_PORT))
                    }
                    serverSocket = socket
                    isRunning = true
                    registerNsd(serviceName)
                    Log.d(TAG, "Local LAN server listening on 0.0.0.0:$OFOQ_LAN_PORT")

                    while (isActive && !socket.isClosed) {
                        val client = try {
                            socket.accept()
                        } catch (_: Exception) {
                            break
                        }
                        launch(Dispatchers.IO) {
                            handleClient(client)
                        }
                    }
                    break
                } catch (e: Exception) {
                    Log.w(TAG, "LAN server bind/accept error (attempt $attempt)", e)
                    isRunning = false
                    runCatching { serverSocket?.close() }
                    serverSocket = null
                    delay(1_500L)
                }
            }
            isRunning = false
        }
    }

    fun stop() {
        isRunning = false
        unregisterNsd()
        runCatching { serverSocket?.close() }
        serverSocket = null
        runCatching { udpSocket?.close() }
        udpSocket = null
        releaseMulticastLock()
        serverJob?.cancel()
        serverJob = null
        udpJob?.cancel()
        udpJob = null
    }

    private fun startUdpDiscoveryResponder() {
        udpJob?.cancel()
        udpJob = scope.launch(Dispatchers.IO) {
            acquireMulticastLock()
            try {
                val sock = DatagramSocket(null).apply {
                    reuseAddress = true
                    broadcast = true
                    bind(InetSocketAddress("0.0.0.0", OFOQ_UDP_DISCOVERY_PORT))
                }
                udpSocket = sock
                val buf = ByteArray(512)
                Log.d(TAG, "UDP discovery responder listening on port $OFOQ_UDP_DISCOVERY_PORT")
                while (isActive && !sock.isClosed) {
                    val packet = DatagramPacket(buf, buf.size)
                    try {
                        sock.receive(packet)
                        val msg = String(packet.data, 0, packet.length, StandardCharsets.UTF_8).trim()
                        if (msg.startsWith(OFOQ_DISCOVERY_PROBE)) {
                            val name = tvNameProvider().replace("|", " ").ifBlank { "Ofoq TV" }
                            val replyBytes = "$OFOQ_DISCOVERY_REPLY_PREFIX$name|$OFOQ_LAN_PORT"
                                .toByteArray(StandardCharsets.UTF_8)
                            val reply = DatagramPacket(
                                replyBytes,
                                replyBytes.size,
                                packet.address,
                                packet.port
                            )
                            sock.send(reply)
                        }
                    } catch (_: Exception) {
                        if (sock.isClosed) break
                    }
                }
            } catch (e: Exception) {
                Log.w(TAG, "UDP discovery responder failed to bind", e)
            }
        }
    }

    private fun acquireMulticastLock() {
        runCatching {
            val wifi = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager ?: return
            if (multicastLock == null) {
                multicastLock = wifi.createMulticastLock("OfoqTvServerLock").apply {
                    setReferenceCounted(false)
                }
            }
            if (multicastLock?.isHeld == false) {
                multicastLock?.acquire()
            }
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }

    private fun registerNsd(serviceName: String) {
        runCatching {
            val mgr = context.getSystemService(Context.NSD_SERVICE) as? NsdManager ?: return
            nsdManager = mgr
            val info = NsdServiceInfo().apply {
                this.serviceName = serviceName.replace("[^A-Za-z0-9_-]".toRegex(), "").ifBlank { "OfoqTV" }
                this.serviceType = OFOQ_NSD_SERVICE_TYPE
                this.port = OFOQ_LAN_PORT
            }
            val listener = object : NsdManager.RegistrationListener {
                override fun onServiceRegistered(nsdServiceInfo: NsdServiceInfo) {
                    Log.d(TAG, "NSD registered: ${nsdServiceInfo.serviceName}")
                }
                override fun onRegistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {
                    Log.w(TAG, "NSD registration failed: $errorCode")
                }
                override fun onServiceUnregistered(arg0: NsdServiceInfo) {}
                override fun onUnregistrationFailed(serviceInfo: NsdServiceInfo, errorCode: Int) {}
            }
            registrationListener = listener
            mgr.registerService(info, NsdManager.PROTOCOL_DNS_SD, listener)
        }
    }

    private fun unregisterNsd() {
        runCatching {
            val listener = registrationListener ?: return
            nsdManager?.unregisterService(listener)
        }
        registrationListener = null
    }

    private suspend fun handleClient(socket: Socket) {
        socket.use { sock ->
            sock.soTimeout = 30_000
            val input = BufferedInputStream(sock.getInputStream())
            val output = sock.getOutputStream()

            val requestLine = readLineCrlf(input) ?: return
            val parts = requestLine.split(" ")
            if (parts.size < 2) return
            val method = parts[0].uppercase()
            val fullPath = parts[1]
            val path = fullPath.substringBefore("?")

            val headers = mutableMapOf<String, String>()
            while (true) {
                val line = readLineCrlf(input) ?: break
                if (line.isEmpty()) break
                val colon = line.indexOf(':')
                if (colon > 0) {
                    val key = line.substring(0, colon).trim().lowercase()
                    val value = line.substring(colon + 1).trim()
                    headers[key] = value
                }
            }
            val contentLength = headers["content-length"]?.toLongOrNull() ?: 0L

            when {
                method == "GET" && path == "/status" -> {
                    val statusJson = statusProvider().toString()
                    writeHttpJson(output, 200, statusJson)
                }

                method == "POST" && path == "/command" -> {
                    val bodyBytes = readFixedBytes(input, contentLength.coerceAtMost(512 * 1024L))
                    val json = runCatching {
                        JSONObject(String(bodyBytes, StandardCharsets.UTF_8))
                    }.getOrElse { JSONObject() }
                    val action = json.optString("action", "")
                    val payload = json.optJSONObject("payload") ?: JSONObject()
                    val (ok, msg) = commandHandler(action, payload)
                    val resp = JSONObject().apply {
                        put("ok", ok)
                        put("message", msg)
                    }
                    writeHttpJson(output, if (ok) 200 else 400, resp.toString())
                }

                method == "POST" && path == "/upload" -> {
                    if (contentLength <= 0L || contentLength > 200L * 1024L * 1024L) {
                        writeHttpJson(output, 400, """{"ok":false,"message":"Invalid file size"}""")
                        return
                    }
                    val rawName = headers["x-file-name"]?.let {
                        runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                    } ?: "shared_${System.currentTimeMillis()}"
                    val safeName = rawName.replace("[/\\\\:*?\"<>|]".toRegex(), "_").take(120)
                    val mimeType = headers["x-mime-type"]?.let {
                        runCatching { URLDecoder.decode(it, "UTF-8") }.getOrDefault(it)
                    } ?: "application/octet-stream"
                    val autoDisplay = headers["x-auto-display"] == "true"
                    val autoWallpaper = headers["x-auto-wallpaper"] == "true"

                    val dir = File(context.filesDir, "shared_media").apply { mkdirs() }
                    val targetFile = File(dir, "${System.currentTimeMillis()}_$safeName")

                    var totalWritten = 0L
                    FileOutputStream(targetFile).use { fos ->
                        val buffer = ByteArray(16 * 1024)
                        var remaining = contentLength
                        while (remaining > 0) {
                            val toRead = minOf(buffer.size.toLong(), remaining).toInt()
                            val read = input.read(buffer, 0, toRead)
                            if (read == -1) break
                            fos.write(buffer, 0, read)
                            remaining -= read
                            totalWritten += read
                        }
                    }

                    fileHandler(
                        ReceivedFilePayload(
                            fileName = safeName,
                            localPath = targetFile.absolutePath,
                            mimeType = mimeType,
                            sizeBytes = totalWritten,
                            autoDisplay = autoDisplay,
                            autoWallpaper = autoWallpaper
                        )
                    )
                    val resp = JSONObject().apply {
                        put("ok", true)
                        put("fileName", safeName)
                        put("sizeBytes", totalWritten)
                    }
                    writeHttpJson(output, 200, resp.toString())
                }

                else -> {
                    writeHttpJson(output, 404, """{"ok":false,"message":"Not found"}""")
                }
            }
        }
    }

    private fun readLineCrlf(input: BufferedInputStream): String? {
        val baos = ByteArrayOutputStream()
        var prev = -1
        while (true) {
            val b = input.read()
            if (b == -1) {
                return if (baos.size() == 0) null else baos.toString(StandardCharsets.UTF_8.name())
            }
            if (b == '\n'.code) {
                val bytes = baos.toByteArray()
                val len = if (prev == '\r'.code && bytes.isNotEmpty()) bytes.size - 1 else bytes.size
                return String(bytes, 0, len, StandardCharsets.UTF_8)
            }
            baos.write(b)
            prev = b
        }
    }

    private fun readFixedBytes(input: BufferedInputStream, length: Long): ByteArray {
        if (length <= 0) return ByteArray(0)
        val result = ByteArray(length.toInt())
        var offset = 0
        while (offset < result.size) {
            val read = input.read(result, offset, result.size - offset)
            if (read == -1) break
            offset += read
        }
        return if (offset == result.size) result else result.copyOf(offset)
    }

    private fun writeHttpJson(output: OutputStream, statusCode: Int, jsonBody: String) {
        val bytes = jsonBody.toByteArray(StandardCharsets.UTF_8)
        val statusText = when (statusCode) {
            200 -> "OK"
            400 -> "Bad Request"
            else -> "Not Found"
        }
        val header = buildString {
            append("HTTP/1.1 $statusCode $statusText\r\n")
            append("Content-Type: application/json; charset=utf-8\r\n")
            append("Content-Length: ${bytes.size}\r\n")
            append("Connection: close\r\n\r\n")
        }
        output.write(header.toByteArray(StandardCharsets.UTF_8))
        output.write(bytes)
        output.flush()
    }
}
