package com.example.engine.network

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.Dns
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean
import javax.net.SocketFactory

internal data class ParsedIpv4UdpDnsPacket(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray,
)

internal data class ParsedIpv4TcpSynPacket(
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val seqNum: Long,
)

internal object DnsPacketCodec {

    fun parseIpv4UdpDnsPacket(packet: ByteArray, length: Int): ParsedIpv4UdpDnsPacket? {
        if (length < 28 || length > packet.size) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || ihl + 8 > length) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 17) return null // UDP only

        val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        if (dstPort != 53) return null

        val udpLength = ((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)
        val payloadEnd = minOf(length, ihl + udpLength)
        val payloadStart = ihl + 8
        if (payloadEnd - payloadStart < 12) return null

        val srcIp = packet.copyOfRange(12, 16)
        val dstIp = packet.copyOfRange(16, 20)
        val dnsPayload = packet.copyOfRange(payloadStart, payloadEnd)
        return ParsedIpv4UdpDnsPacket(
            srcIp = srcIp,
            dstIp = dstIp,
            srcPort = srcPort,
            dstPort = dstPort,
            dnsPayload = dnsPayload,
        )
    }

    fun parseIpv4TcpSynPacket(packet: ByteArray, length: Int): ParsedIpv4TcpSynPacket? {
        if (length < 40 || length > packet.size) return null
        val version = (packet[0].toInt() ushr 4) and 0x0F
        if (version != 4) return null
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || ihl + 20 > length) return null
        val protocol = packet[9].toInt() and 0xFF
        if (protocol != 6) return null // TCP only

        val flags = packet[ihl + 13].toInt() and 0xFF
        val isSynOnly = (flags and 0x02) != 0 && (flags and 0x10) == 0 && (flags and 0x04) == 0
        if (!isSynOnly) return null

        val srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF)
        val dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF)
        val seqNum = ((packet[ihl + 4].toLong() and 0xFFL) shl 24) or
            ((packet[ihl + 5].toLong() and 0xFFL) shl 16) or
            ((packet[ihl + 6].toLong() and 0xFFL) shl 8) or
            (packet[ihl + 7].toLong() and 0xFFL)

        return ParsedIpv4TcpSynPacket(
            srcIp = packet.copyOfRange(12, 16),
            dstIp = packet.copyOfRange(16, 20),
            srcPort = srcPort,
            dstPort = dstPort,
            seqNum = seqNum,
        )
    }

    fun buildIpv4TcpRstResponse(
        syn: ParsedIpv4TcpSynPacket,
        identification: Int = 0x1112,
    ): ByteArray {
        val totalLen = 40 // 20 IPv4 + 20 TCP
        val out = ByteArray(totalLen)

        out[0] = 0x45.toByte()
        out[1] = 0x00
        out[2] = 0x00
        out[3] = 40.toByte()
        out[4] = ((identification ushr 8) and 0xFF).toByte()
        out[5] = (identification and 0xFF).toByte()
        out[6] = 0x40.toByte()
        out[7] = 0x00
        out[8] = 64.toByte()
        out[9] = 6.toByte() // TCP
        System.arraycopy(syn.dstIp, 0, out, 12, 4)
        System.arraycopy(syn.srcIp, 0, out, 16, 4)

        val ipChecksum = computeChecksum(out, 0, 20)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        // TCP header (20 bytes)
        out[20] = ((syn.dstPort ushr 8) and 0xFF).toByte()
        out[21] = (syn.dstPort and 0xFF).toByte()
        out[22] = ((syn.srcPort ushr 8) and 0xFF).toByte()
        out[23] = (syn.srcPort and 0xFF).toByte()
        // Seq = 0
        // Ack = syn.seqNum + 1
        val ack = (syn.seqNum + 1L) and 0xFFFF_FFFFL
        out[28] = ((ack ushr 24) and 0xFFL).toByte()
        out[29] = ((ack ushr 16) and 0xFFL).toByte()
        out[30] = ((ack ushr 8) and 0xFFL).toByte()
        out[31] = (ack and 0xFFL).toByte()
        out[32] = 0x50.toByte() // Data offset = 5 (20 bytes)
        out[33] = 0x14.toByte() // RST + ACK

        val tcpChecksum = computeTransportIpv4Checksum(
            srcIp = syn.dstIp,
            dstIp = syn.srcIp,
            protocol = 6L,
            segment = out,
            segmentOffset = 20,
            segmentLen = 20,
        )
        out[36] = ((tcpChecksum ushr 8) and 0xFF).toByte()
        out[37] = (tcpChecksum and 0xFF).toByte()
        return out
    }

    fun buildIpv4UdpDnsResponse(
        query: ParsedIpv4UdpDnsPacket,
        dnsResponsePayload: ByteArray,
        identification: Int = 0x1111,
    ): ByteArray {
        val ipHeaderLen = 20
        val udpLen = 8 + dnsResponsePayload.size
        val totalLen = ipHeaderLen + udpLen
        val out = ByteArray(totalLen)

        // IPv4 Header (20 bytes)
        out[0] = 0x45.toByte() // Version 4, IHL 5
        out[1] = 0x00
        out[2] = ((totalLen ushr 8) and 0xFF).toByte()
        out[3] = (totalLen and 0xFF).toByte()
        out[4] = ((identification ushr 8) and 0xFF).toByte()
        out[5] = (identification and 0xFF).toByte()
        out[6] = 0x40.toByte() // Don't fragment
        out[7] = 0x00
        out[8] = 64.toByte() // TTL
        out[9] = 17.toByte() // Protocol UDP
        out[10] = 0x00
        out[11] = 0x00
        // Swap src <-> dst IPs
        System.arraycopy(query.dstIp, 0, out, 12, 4)
        System.arraycopy(query.srcIp, 0, out, 16, 4)

        val ipChecksum = computeChecksum(out, 0, ipHeaderLen)
        out[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        out[11] = (ipChecksum and 0xFF).toByte()

        // UDP Header (8 bytes) - swap src <-> dst ports
        out[20] = ((query.dstPort ushr 8) and 0xFF).toByte()
        out[21] = (query.dstPort and 0xFF).toByte()
        out[22] = ((query.srcPort ushr 8) and 0xFF).toByte()
        out[23] = (query.srcPort and 0xFF).toByte()
        out[24] = ((udpLen ushr 8) and 0xFF).toByte()
        out[25] = (udpLen and 0xFF).toByte()
        out[26] = 0x00
        out[27] = 0x00

        System.arraycopy(dnsResponsePayload, 0, out, 28, dnsResponsePayload.size)

        val rawUdpChecksum = computeTransportIpv4Checksum(
            srcIp = query.dstIp,
            dstIp = query.srcIp,
            protocol = 17L,
            segment = out,
            segmentOffset = 20,
            segmentLen = udpLen,
        )
        val udpChecksum = if (rawUdpChecksum == 0) 0xFFFF else rawUdpChecksum
        out[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        out[27] = (udpChecksum and 0xFF).toByte()

        return out
    }

    fun extractDnsQuestionCacheKey(dnsQuery: ByteArray): String? {
        if (dnsQuery.size < 17) return null
        val qdCount = ((dnsQuery[4].toInt() and 0xFF) shl 8) or (dnsQuery[5].toInt() and 0xFF)
        if (qdCount != 1) return null
        var pos = 12
        val labels = StringBuilder()
        var safety = 0
        while (pos < dnsQuery.size && safety++ < 128) {
            val len = dnsQuery[pos].toInt() and 0xFF
            if (len == 0) {
                pos += 1
                break
            }
            if ((len and 0xC0) != 0) return null
            pos += 1
            if (pos + len > dnsQuery.size) return null
            if (labels.isNotEmpty()) labels.append('.')
            for (i in 0 until len) {
                labels.append((dnsQuery[pos + i].toInt() and 0xFF).toChar().lowercaseChar())
            }
            pos += len
        }
        if (pos + 4 > dnsQuery.size || labels.isEmpty()) return null
        val qtype = ((dnsQuery[pos].toInt() and 0xFF) shl 8) or (dnsQuery[pos + 1].toInt() and 0xFF)
        val qclass = ((dnsQuery[pos + 2].toInt() and 0xFF) shl 8) or (dnsQuery[pos + 3].toInt() and 0xFF)
        return "$labels|$qtype|$qclass"
    }

    fun rewriteTransactionId(cachedResponse: ByteArray, query: ByteArray): ByteArray? {
        if (cachedResponse.size < 12 || query.size < 2) return null
        return cachedResponse.copyOf().also { copy ->
            copy[0] = query[0]
            copy[1] = query[1]
        }
    }

    internal fun computeChecksum(buf: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            val word = ((buf[i].toInt() and 0xFF) shl 8) or (buf[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (buf[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFFL).toInt()
    }

    private fun computeTransportIpv4Checksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        protocol: Long,
        segment: ByteArray,
        segmentOffset: Int,
        segmentLen: Int,
    ): Int {
        var sum = 0L
        sum += ((srcIp[0].toInt() and 0xFF) shl 8) or (srcIp[1].toInt() and 0xFF)
        sum += ((srcIp[2].toInt() and 0xFF) shl 8) or (srcIp[3].toInt() and 0xFF)
        sum += ((dstIp[0].toInt() and 0xFF) shl 8) or (dstIp[1].toInt() and 0xFF)
        sum += ((dstIp[2].toInt() and 0xFF) shl 8) or (dstIp[3].toInt() and 0xFF)
        sum += protocol
        sum += segmentLen.toLong()

        var i = segmentOffset
        val end = segmentOffset + segmentLen
        while (i + 1 < end) {
            val word = ((segment[i].toInt() and 0xFF) shl 8) or (segment[i + 1].toInt() and 0xFF)
            sum += word
            i += 2
        }
        if (i < end) {
            sum += (segment[i].toInt() and 0xFF) shl 8
        }
        while ((sum ushr 16) != 0L) {
            sum = (sum and 0xFFFFL) + (sum ushr 16)
        }
        return (sum.inv() and 0xFFFFL).toInt()
    }
}
