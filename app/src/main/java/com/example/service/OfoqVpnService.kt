package com.example.service

import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress

private const val TAG = "OfoqVpnService"
private const val TUN_CLIENT_IP = "10.22.0.2"
private const val TUN_DNS_VIRTUAL_IP = "10.22.0.1"

enum class VpnDnsProfile(
    val key: String,
    val primaryDns: String,
    val labelAr: String,
    val labelEn: String
) {
    CLOUDFLARE("CLOUDFLARE", "1.1.1.1", "Cloudflare سريع (1.1.1.1)", "Cloudflare Fast (1.1.1.1)"),
    ADGUARD("ADGUARD", "94.140.14.14", "AdGuard مانع إعلانات", "AdGuard Ad-Blocker"),
    GOOGLE("GOOGLE", "8.8.8.8", "Google DNS (8.8.8.8)", "Google DNS (8.8.8.8)"),
    CUSTOM("CUSTOM", "1.1.1.1", "خادم DNS مخصص", "Custom DNS Server");

    companion object {
        fun fromKey(key: String): VpnDnsProfile =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: CLOUDFLARE
    }
}

object VpnControlBus {
    private val _isConnected = MutableStateFlow(false)
    val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

    private val _activeDns = MutableStateFlow("1.1.1.1")
    val activeDns: StateFlow<String> = _activeDns.asStateFlow()

    private val _queriesProtected = MutableStateFlow(0L)
    val queriesProtected: StateFlow<Long> = _queriesProtected.asStateFlow()

    private val _adsBlockedCount = MutableStateFlow(0L)
    val adsBlockedCount: StateFlow<Long> = _adsBlockedCount.asStateFlow()

    private val _localAdBlockEnabled = MutableStateFlow(true)
    val localAdBlockEnabled: StateFlow<Boolean> = _localAdBlockEnabled.asStateFlow()

    fun setLocalAdBlockEnabled(enabled: Boolean) {
        _localAdBlockEnabled.value = enabled
    }

    fun setConnected(connected: Boolean, dns: String = _activeDns.value) {
        _isConnected.value = connected
        _activeDns.value = dns
        if (!connected) {
            _queriesProtected.value = 0L
            _adsBlockedCount.value = 0L
        }
    }

    fun incrementQueries() {
        _queriesProtected.value = _queriesProtected.value + 1L
    }

    fun incrementAdsBlocked() {
        _adsBlockedCount.value = _adsBlockedCount.value + 1L
    }
}

class OfoqVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.START"
        const val ACTION_STOP = "com.example.vpn.STOP"
        const val EXTRA_DNS_SERVER = "extra_dns_server"
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var tunInterface: ParcelFileDescriptor? = null
    private var forwarderJob: Job? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpnTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                val dns = intent?.getStringExtra(EXTRA_DNS_SERVER)?.trim().takeIf { !it.isNullOrBlank() } ?: "1.1.1.1"
                startVpnTunnel(dns)
                return START_STICKY
            }
            else -> return START_NOT_STICKY
        }
    }

    override fun onRevoke() {
        stopVpnTunnel()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpnTunnel()
        scope.cancel()
        super.onDestroy()
    }

    private fun startVpnTunnel(upstreamDnsIp: String) {
        stopVpnTunnel()
        try {
            val builder = Builder()
                .setSession("Ofoq TV DNS Shield")
                .setMtu(1500)
                .addAddress(TUN_CLIENT_IP, 32)
                .addDnsServer(TUN_DNS_VIRTUAL_IP)
                .addRoute(TUN_DNS_VIRTUAL_IP, 32)
            // Keep our own local LAN server reachable without tunnel interference
            runCatching { builder.addDisallowedApplication(packageName) }

            val pfd = builder.establish() ?: run {
                VpnControlBus.setConnected(false)
                return
            }
            tunInterface = pfd
            VpnControlBus.setConnected(true, upstreamDnsIp)
            Log.d(TAG, "Ofoq DNS VPN Shield active -> upstream $upstreamDnsIp")

            forwarderJob = scope.launch {
                runDnsForwarderLoop(pfd, upstreamDnsIp)
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to establish VPN tunnel", e)
            VpnControlBus.setConnected(false)
        }
    }

    private fun stopVpnTunnel() {
        forwarderJob?.cancel()
        forwarderJob = null
        runCatching { tunInterface?.close() }
        tunInterface = null
        VpnControlBus.setConnected(false)
    }

    /**
     * Real IPv4/UDP DNS forwarder over the TUN interface:
     * Intercepts DNS packets to 10.22.0.1:53, forwards them via a protect()-ed DatagramSocket
     * to the chosen upstream privacy DNS (1.1.1.1 / 94.140.14.14 / 8.8.8.8 / custom),
     * and writes valid checksummed IPv4/UDP replies back to TUN.
     */
    private fun runDnsForwarderLoop(pfd: ParcelFileDescriptor, upstreamDnsIp: String) {
        val input = FileInputStream(pfd.fileDescriptor)
        val output = FileOutputStream(pfd.fileDescriptor)
        val packetBuf = ByteArray(4096)
        val upstreamAddr = runCatching { InetAddress.getByName(upstreamDnsIp) }
            .getOrElse { InetAddress.getByName("1.1.1.1") }

        while (scope.isActive) {
            val len = try {
                input.read(packetBuf)
            } catch (_: Exception) {
                break
            }
            if (len <= 28) continue

            val version = (packetBuf[0].toInt() ushr 4) and 0x0F
            if (version != 4) continue
            val ihl = (packetBuf[0].toInt() and 0x0F) * 4
            val protocol = packetBuf[9].toInt() and 0xFF
            if (protocol != 17 || len < ihl + 8) continue // UDP only

            val srcPort = ((packetBuf[ihl].toInt() and 0xFF) shl 8) or (packetBuf[ihl + 1].toInt() and 0xFF)
            val dstPort = ((packetBuf[ihl + 2].toInt() and 0xFF) shl 8) or (packetBuf[ihl + 3].toInt() and 0xFF)
            if (dstPort != 53) continue

            val srcIp = packetBuf.copyOfRange(12, 16)
            val dstIp = packetBuf.copyOfRange(16, 20)
            val payloadOffset = ihl + 8
            val dnsQueryLen = len - payloadOffset
            if (dnsQueryLen <= 0) continue
            val dnsQuery = packetBuf.copyOfRange(payloadOffset, len)

            scope.launch {
                val queryDomain = parseDnsQueryDomain(dnsQuery)
                val dnsReply = if (VpnControlBus.localAdBlockEnabled.value && isBlockedAdDomain(queryDomain)) {
                    VpnControlBus.incrementAdsBlocked()
                    buildDnsNxDomainResponse(dnsQuery)
                } else {
                    forwardUdpDnsQuery(dnsQuery, upstreamAddr)
                } ?: return@launch

                val responsePacket = buildIpv4UdpPacket(
                    srcIp = dstIp,
                    dstIp = srcIp,
                    srcPort = 53,
                    dstPort = srcPort,
                    payload = dnsReply
                )
                synchronized(output) {
                    runCatching { output.write(responsePacket) }
                }
                VpnControlBus.incrementQueries()
            }
        }
    }

    private fun parseDnsQueryDomain(dnsQuery: ByteArray): String {
        if (dnsQuery.size < 13) return ""
        val sb = StringBuilder()
        var idx = 12
        var guard = 0
        while (idx < dnsQuery.size && guard < 32) {
            val labelLen = dnsQuery[idx].toInt() and 0xFF
            if (labelLen == 0) break
            if ((labelLen and 0xC0) != 0) break // pointer not expected in QNAME
            idx++
            if (idx + labelLen > dnsQuery.size) break
            if (sb.isNotEmpty()) sb.append('.')
            for (k in 0 until labelLen) {
                sb.append((dnsQuery[idx + k].toInt() and 0xFF).toChar().lowercaseChar())
            }
            idx += labelLen
            guard++
        }
        return sb.toString()
    }

    private fun isBlockedAdDomain(domain: String): Boolean {
        if (domain.isBlank()) return false
        for (blocked in AD_BLOCK_SUFFIXES) {
            if (domain == blocked || domain.endsWith(".$blocked")) return true
        }
        return false
    }

    private fun buildDnsNxDomainResponse(query: ByteArray): ByteArray? {
        if (query.size < 12) return null
        val resp = query.copyOf()
        // QR = 1 (Response), RD preserved from query
        resp[2] = ((query[2].toInt() and 0x01) or 0x81).toByte()
        // RA = 1, RCODE = 3 (NXDOMAIN)
        resp[3] = 0x83.toByte()
        // ANCOUNT, NSCOUNT, ARCOUNT = 0
        resp[6] = 0
        resp[7] = 0
        resp[8] = 0
        resp[9] = 0
        resp[10] = 0
        resp[11] = 0
        return resp
    }

    private fun forwardUdpDnsQuery(query: ByteArray, upstream: InetAddress): ByteArray? {
        return runCatching {
            DatagramSocket().use { sock ->
                protect(sock)
                sock.soTimeout = 3500
                sock.send(DatagramPacket(query, query.size, upstream, 53))
                val replyBuf = ByteArray(2048)
                val replyPkt = DatagramPacket(replyBuf, replyBuf.size)
                sock.receive(replyPkt)
                replyBuf.copyOf(replyPkt.length)
            }
        }.getOrNull()
    }

    private fun buildIpv4UdpPacket(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + payload.size
        val totalLen = ipHeaderLen + udpLen
        val pkt = ByteArray(totalLen)

        // IPv4 Header
        pkt[0] = 0x45.toByte()
        pkt[1] = 0x00
        pkt[2] = ((totalLen ushr 8) and 0xFF).toByte()
        pkt[3] = (totalLen and 0xFF).toByte()
        pkt[4] = 0x00
        pkt[5] = 0x01
        pkt[6] = 0x40.toByte() // Don't fragment
        pkt[7] = 0x00
        pkt[8] = 64.toByte() // TTL
        pkt[9] = 17.toByte() // UDP
        // Checksum at 10..11 computed below
        System.arraycopy(srcIp, 0, pkt, 12, 4)
        System.arraycopy(dstIp, 0, pkt, 16, 4)

        val ipChecksum = computeChecksum(pkt, 0, ipHeaderLen)
        pkt[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        pkt[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header
        pkt[20] = ((srcPort ushr 8) and 0xFF).toByte()
        pkt[21] = (srcPort and 0xFF).toByte()
        pkt[22] = ((dstPort ushr 8) and 0xFF).toByte()
        pkt[23] = (dstPort and 0xFF).toByte()
        pkt[24] = ((udpLen ushr 8) and 0xFF).toByte()
        pkt[25] = (udpLen and 0xFF).toByte()
        pkt[26] = 0x00 // UDP checksum optional in IPv4
        pkt[27] = 0x00

        System.arraycopy(payload, 0, pkt, 28, payload.size)
        return pkt
    }

    private fun computeChecksum(buf: ByteArray, offset: Int, length: Int): Int {
        var sum = 0
        var i = offset
        while (i < offset + length) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        while ((sum ushr 16) != 0) {
            sum = (sum and 0xFFFF) + (sum ushr 16)
        }
        return sum.inv() and 0xFFFF
    }
}

private val AD_BLOCK_SUFFIXES = setOf(
    "doubleclick.net",
    "googlesyndication.com",
    "googleadservices.com",
    "adservice.google.com",
    "pagead2.googlesyndication.com",
    "ads.youtube.com",
    "ads-api.twitter.com",
    "ads.facebook.com",
    "an.facebook.com",
    "google-analytics.com",
    "app-measurement.com",
    "adnxs.com",
    "adsrvr.org",
    "taboola.com",
    "outbrain.com",
    "unityads.unity3d.com",
    "applovin.com",
    "applvn.com",
    "vungle.com",
    "mopub.com",
    "pubmatic.com",
    "criteo.com",
    "rubiconproject.com",
    "openx.net",
    "advertising.com",
    "scorecardresearch.com",
    "flurry.com",
    "adjust.com",
    "appsflyer.com",
    "chartboost.com",
    "inmobi.com",
    "ironsrc.com",
    "analytics.tiktok.com",
    "log-va.tiktokv.com",
    "samsungads.com",
    "lgad.cjpowercast.com"
)
