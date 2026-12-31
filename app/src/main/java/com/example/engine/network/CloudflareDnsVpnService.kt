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

private data class CachedDnsReply(
    val responseBytes: ByteArray,
    val expiresAtMs: Long,
)

class CloudflareDnsVpnService : VpnService() {

    private class SafeVpnFd(val pfd: ParcelFileDescriptor) {
        private val closed = AtomicBoolean(false)

        fun closeOnce() {
            if (closed.compareAndSet(false, true)) {
                runCatching { pfd.close() }
            }
        }
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val writeLock = Any()
    private val stateLock = Any()

    @Volatile
    private var vpnInterface: SafeVpnFd? = null

    private var setupJob: Job? = null
    private var tunnelJob: Job? = null

    private val dnsResponseCache = object : LruCache<String, CachedDnsReply>(512) {}

    private val cloudflareBootstrapDns = object : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            return when (hostname.lowercase()) {
                "1.1.1.1" -> listOf(InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1)))
                "1.0.0.1" -> listOf(InetAddress.getByAddress(byteArrayOf(1, 0, 0, 1)))
                "cloudflare-dns.com" -> listOf(
                    InetAddress.getByAddress(byteArrayOf(1, 1, 1, 1)),
                    InetAddress.getByAddress(byteArrayOf(1, 0, 0, 1)),
                )
                else -> throw UnknownHostException("Blocked non-bootstrap DNS lookup in VPN tunnel: $hostname")
            }
        }
    }

    private fun prepareProtectedSocket(socket: Socket, physicalNet: Network? = findBestPhysicalNetwork()): Socket {
        protect(socket)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && physicalNet != null) {
            runCatching { physicalNet.bindSocket(socket) }
        }
        return socket
    }

    private fun findBestPhysicalNetwork(): Network? {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return null
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
            @Suppress("DEPRECATION")
            val candidate = cm.allNetworks.firstOrNull { net ->
                val caps = cm.getNetworkCapabilities(net) ?: return@firstOrNull false
                !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                    caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_VPN)
            }
            if (candidate != null) return candidate
        }
        val active = cm.activeNetwork ?: return null
        val caps = cm.getNetworkCapabilities(active)
        return if (caps != null && !caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)) active else null
    }

    private val protectedDohClient: OkHttpClient by lazy {
        val protectedFactory = object : SocketFactory() {
            override fun createSocket(): Socket = prepareProtectedSocket(Socket())

            override fun createSocket(host: String?, port: Int): Socket {
                val addr = if (host.isNullOrBlank()) InetAddress.getLoopbackAddress() else InetAddress.getByName(host)
                return createSocket(addr, port)
            }

            override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket {
                val addr = if (host.isNullOrBlank()) InetAddress.getLoopbackAddress() else InetAddress.getByName(host)
                return createSocket(addr, port, localHost, localPort)
            }

            override fun createSocket(host: InetAddress?, port: Int): Socket {
                val sock = prepareProtectedSocket(Socket())
                return try {
                    sock.connect(InetSocketAddress(host, port), 1500)
                    sock
                } catch (t: Throwable) {
                    runCatching { sock.close() }
                    throw t
                }
            }

            override fun createSocket(
                address: InetAddress?,
                port: Int,
                localAddress: InetAddress?,
                localPort: Int,
            ): Socket {
                val sock = prepareProtectedSocket(Socket())
                return try {
                    if (localAddress != null) {
                        sock.bind(InetSocketAddress(localAddress, localPort))
                    }
                    sock.connect(InetSocketAddress(address, port), 1500)
                    sock
                } catch (t: Throwable) {
                    runCatching { sock.close() }
                    throw t
                }
            }
        }
        val dispatcher = Dispatcher().apply {
            maxRequests = 32
            maxRequestsPerHost = 12
        }
        OkHttpClient.Builder()
            .dispatcher(dispatcher)
            .connectionPool(ConnectionPool(6, 2, TimeUnit.MINUTES))
            .socketFactory(protectedFactory)
            .dns(cloudflareBootstrapDns)
            .followRedirects(false)
            .followSslRedirects(false)
            .retryOnConnectionFailure(true)
            .connectTimeout(1200, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .writeTimeout(1200, TimeUnit.MILLISECONDS)
            .callTimeout(1800, TimeUnit.MILLISECONDS)
            .build()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpnTunnel()
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, null -> {
                // Always enter foreground immediately to avoid ForegroundServiceDidNotStartInTimeException
                ensureNotificationChannel()
                val foregroundStarted = startForegroundTunnelNotification()
                if (!foregroundStarted) {
                    _isVpnActive.value = false
                    _vpnErrorMessage.value = "Unable to start foreground 1.1.1.1 VPN notification"
                    stopSelf()
                    return START_NOT_STICKY
                }
                if (prepare(this) != null) {
                    _isVpnActive.value = false
                    _vpnErrorMessage.value = "VPN permission required before enabling 1.1.1.1 DNS"
                    stopForegroundCompat()
                    stopSelf()
                    return START_NOT_STICKY
                }
                startVpnTunnelAsync()
            }
        }
        return START_STICKY
    }

    override fun onRevoke() {
        _vpnErrorMessage.value = "1.1.1.1 VPN was revoked by Android system settings"
        stopVpnTunnel()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        stopVpnTunnel()
        scope.cancel()
        super.onDestroy()
    }

    private fun startVpnTunnelAsync() {
        synchronized(stateLock) {
            if (tunnelJob?.isActive == true && vpnInterface != null) {
                _isVpnActive.value = true
                _vpnErrorMessage.value = null
                return
            }
            if (setupJob?.isActive == true) {
                return
            }
            setupJob = scope.launch {
                val physicalNet = runCatching { findBestPhysicalNetwork() }.getOrNull()
                val pfd = runCatching {
                    Builder().apply {
                        setSession("Blackhole 1.1.1.1 VPN")
                        addAddress(VIRTUAL_CLIENT_IP, 30)
                        addDnsServer(VIRTUAL_DNS_IP)
                        addRoute(VIRTUAL_DNS_IP, 32)
                        setMtu(1500)
                        setBlocking(true)
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                            setMetered(false)
                        }
                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && physicalNet != null) {
                            setUnderlyingNetworks(arrayOf(physicalNet))
                        }
                    }.establish()
                }.getOrElse { err ->
                    if (err is CancellationException) throw err
                    _vpnErrorMessage.value = err.message ?: "Failed to create 1.1.1.1 VPN interface"
                    null
                }

                if (pfd == null) {
                    _isVpnActive.value = false
                    if (_vpnErrorMessage.value.isNullOrBlank()) {
                        _vpnErrorMessage.value = "Could not establish 1.1.1.1 VPN interface"
                    }
                    stopForegroundCompat()
                    stopSelf()
                    return@launch
                }

                val safeFd = SafeVpnFd(pfd)
                synchronized(stateLock) {
                    vpnInterface?.closeOnce()
                    vpnInterface = safeFd
                }
                _vpnErrorMessage.value = null
                _isVpnActive.value = true
                launchTunPacketLoop(safeFd)
            }
        }
    }

    private fun launchTunPacketLoop(safeFd: SafeVpnFd) {
        tunnelJob?.cancel()
        tunnelJob = scope.launch {
            // Do NOT close FileInputStream / FileOutputStream wrapping pfd.fileDescriptor directly;
            // closing them triggers fdsan double-close native abort when ParcelFileDescriptor is closed.
            val fd = safeFd.pfd.fileDescriptor
            val input = FileInputStream(fd)
            val output = FileOutputStream(fd)
            val buffer = ByteArray(4096)
            val queryChannel = Channel<ParsedIpv4UdpDnsPacket>(
                capacity = 64,
                onBufferOverflow = BufferOverflow.DROP_OLDEST,
            )

            val workers = List(8) {
                launch {
                    for (parsed in queryChannel) {
                        if (!isActive || vpnInterface !== safeFd) break
                        val responseDns = resolveOverCloudflare1111(parsed.dnsPayload) ?: continue
                        val responsePacket = DnsPacketCodec.buildIpv4UdpDnsResponse(parsed, responseDns)
                        synchronized(writeLock) {
                            if (vpnInterface === safeFd) {
                                runCatching { output.write(responsePacket) }
                            }
                        }
                        _dnsQueriesResolved.value = _dnsQueriesResolved.value + 1L
                    }
                }
            }

            try {
                while (isActive && vpnInterface === safeFd) {
                    val length = runCatching { input.read(buffer) }.getOrDefault(-1)
                    if (length <= 0) {
                        if (length < 0) break
                        continue
                    }
                    val packetCopy = buffer.copyOf(length)

                    val tcpSyn = DnsPacketCodec.parseIpv4TcpSynPacket(packetCopy, length)
                    if (tcpSyn != null) {
                        // Immediately reset DoT (853) / TCP DNS (53) probes so netd falls back to UDP in <1ms
                        val rstPacket = DnsPacketCodec.buildIpv4TcpRstResponse(tcpSyn)
                        synchronized(writeLock) {
                            if (vpnInterface === safeFd) {
                                runCatching { output.write(rstPacket) }
                            }
                        }
                        continue
                    }

                    val parsed = DnsPacketCodec.parseIpv4UdpDnsPacket(packetCopy, length) ?: continue
                    val cachedReply = resolveFromCacheOnly(parsed.dnsPayload)
                    if (cachedReply != null) {
                        val responsePacket = DnsPacketCodec.buildIpv4UdpDnsResponse(parsed, cachedReply)
                        synchronized(writeLock) {
                            if (vpnInterface === safeFd) {
                                runCatching { output.write(responsePacket) }
                            }
                        }
                        _dnsQueriesResolved.value = _dnsQueriesResolved.value + 1L
                    } else {
                        queryChannel.trySend(parsed)
                    }
                }
            } finally {
                queryChannel.close()
                workers.forEach { it.cancel() }
                safeFd.closeOnce()
                synchronized(stateLock) {
                    if (vpnInterface === safeFd) {
                        vpnInterface = null
                        _isVpnActive.value = false
                    }
                }
            }
        }
    }

    private fun resolveFromCacheOnly(dnsQuery: ByteArray): ByteArray? {
        val cacheKey = DnsPacketCodec.extractDnsQuestionCacheKey(dnsQuery) ?: return null
        val cached = synchronized(dnsResponseCache) { dnsResponseCache.get(cacheKey) } ?: return null
        if (cached.expiresAtMs <= System.currentTimeMillis()) return null
        return DnsPacketCodec.rewriteTransactionId(cached.responseBytes, dnsQuery)
    }

    private fun resolveOverCloudflare1111(dnsQuery: ByteArray): ByteArray? {
        val cacheKey = DnsPacketCodec.extractDnsQuestionCacheKey(dnsQuery)
        resolveFromCacheOnly(dnsQuery)?.let { return it }

        // Primary: Encrypted Cloudflare 1.1.1.1 DNS-over-HTTPS
        val mediaType = "application/dns-message".toMediaType()
        val dohBytes = runCatching {
            val request = Request.Builder()
                .url("https://1.1.1.1/dns-query")
                .post(dnsQuery.toRequestBody(mediaType))
                .header("Accept", "application/dns-message")
                .header("Content-Type", "application/dns-message")
                .build()
            protectedDohClient.newCall(request).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.bytes() else null
            }
        }.getOrNull()
        if (dohBytes != null && dohBytes.size >= 12) {
            cacheResolvedReply(cacheKey, dohBytes)
            return dohBytes
        }

        // Fast protected direct UDP fallback to Cloudflare 1.1.1.1 & 1.0.0.1:53
        val udpResolvers = listOf(
            byteArrayOf(1, 1, 1, 1),
            byteArrayOf(1, 0, 0, 1),
        )
        val physicalNet = runCatching { findBestPhysicalNetwork() }.getOrNull()
        for (ipBytes in udpResolvers) {
            val bytes = runCatching {
                DatagramSocket().use { sock ->
                    protect(sock)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP_MR1 && physicalNet != null) {
                        runCatching { physicalNet.bindSocket(sock) }
                    }
                    sock.soTimeout = 1200
                    val addr = InetAddress.getByAddress(ipBytes)
                    sock.send(DatagramPacket(dnsQuery, dnsQuery.size, addr, 53))
                    val respBuf = ByteArray(4096)
                    val respPacket = DatagramPacket(respBuf, respBuf.size)
                    sock.receive(respPacket)
                    respBuf.copyOf(respPacket.length)
                }
            }.getOrNull()
            if (bytes != null && bytes.size >= 12) {
                cacheResolvedReply(cacheKey, bytes)
                return bytes
            }
        }
        return null
    }

    private fun cacheResolvedReply(cacheKey: String?, responseBytes: ByteArray) {
        if (cacheKey == null || responseBytes.size < 12) return
        val rcode = responseBytes[3].toInt() and 0x0F
        val ttlMs = if (rcode == 0) 60_000L else 10_000L
        synchronized(dnsResponseCache) {
            dnsResponseCache.put(
                cacheKey,
                CachedDnsReply(
                    responseBytes = responseBytes,
                    expiresAtMs = System.currentTimeMillis() + ttlMs,
                ),
            )
        }
    }

    private fun ensureNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(NotificationManager::class.java) ?: return
            val channel = NotificationChannel(
                VPN_CHANNEL_ID,
                "1.1.1.1 DNS Shield",
                NotificationManager.IMPORTANCE_LOW,
            ).apply {
                description = "Encrypted DNS-over-HTTPS tunnel"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun startForegroundTunnelNotification(): Boolean {
        val openIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification: Notification = NotificationCompat.Builder(this, VPN_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_vpn_shield)
            .setContentTitle("Blackhole 1.1.1.1 DNS Shield")
            .setContentText("Encrypted DNS-over-HTTPS tunnel active")
            .setOngoing(true)
            .setSilent(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setContentIntent(openIntent)
            .build()
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            runCatching {
                startForeground(
                    VPN_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
                true
            }.recoverCatching {
                startForeground(VPN_NOTIFICATION_ID, notification)
                true
            }.getOrDefault(false)
        } else {
            runCatching {
                startForeground(VPN_NOTIFICATION_ID, notification)
                true
            }.getOrDefault(false)
        }
    }

    private fun stopForegroundCompat() {
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                stopForeground(STOP_FOREGROUND_REMOVE)
            } else {
                @Suppress("DEPRECATION")
                stopForeground(true)
            }
        }
    }

    private fun stopVpnTunnel() {
        synchronized(stateLock) {
            setupJob?.cancel()
            setupJob = null
            tunnelJob?.cancel()
            tunnelJob = null
            val activePfd = vpnInterface
            vpnInterface = null
            activePfd?.closeOnce()
        }
        _isVpnActive.value = false
        stopForegroundCompat()
    }

    companion object {
        private const val VPN_CHANNEL_ID = "blackhole_dns_vpn"
        private const val VPN_NOTIFICATION_ID = 4099
        private const val VIRTUAL_CLIENT_IP = "10.111.111.1"
        private const val VIRTUAL_DNS_IP = "10.111.111.2"
        const val ACTION_START = "com.example.action.VPN_1111_START"
        const val ACTION_STOP = "com.example.action.VPN_1111_STOP"

        private val _isVpnActive = MutableStateFlow(false)
        val isVpnActive: StateFlow<Boolean> = _isVpnActive.asStateFlow()

        private val _dnsQueriesResolved = MutableStateFlow(0L)
        val dnsQueriesResolved: StateFlow<Long> = _dnsQueriesResolved.asStateFlow()

        private val _vpnErrorMessage = MutableStateFlow<String?>(null)
        val vpnErrorMessage: StateFlow<String?> = _vpnErrorMessage.asStateFlow()

        fun clearVpnError() {
            _vpnErrorMessage.value = null
        }

        fun start(context: Context) {
            _vpnErrorMessage.value = null
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, CloudflareDnsVpnService::class.java).apply {
                action = ACTION_START
            }
            runCatching {
                ContextCompat.startForegroundService(appCtx, intent)
            }.onFailure { err ->
                _isVpnActive.value = false
                _vpnErrorMessage.value = err.message ?: "Unable to start 1.1.1.1 VPN service"
            }
        }

        fun stop(context: Context) {
            if (!_isVpnActive.value) return
            val appCtx = context.applicationContext
            val intent = Intent(appCtx, CloudflareDnsVpnService::class.java).apply {
                action = ACTION_STOP
            }
            runCatching {
                appCtx.startService(intent)
            }.onFailure {
                _isVpnActive.value = false
            }
        }
    }
}
