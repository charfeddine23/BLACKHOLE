package com.example

import com.example.data.local.BrowserOmniboxUrlResolver
import com.example.data.local.BrowserPreferencesStore
import com.example.data.local.BrowserProfile
import com.example.data.local.BrowserSearchEngine
import com.example.engine.extractor.InstagramUrlHelper
import com.example.engine.extractor.VideoStreamExtractor
import com.example.engine.network.ClientSpoofer
import com.example.engine.network.DnsPacketCodec
import com.example.ui.screens.VaultVideoQualityMetrics
import com.example.ui.screens.VaultVideoQualityRanker
import com.example.ui.theme.AlexandriaFontFamily
import com.example.ui.theme.AmiriFontFamily
import com.example.ui.theme.PlayfairDisplayFontFamily
import com.example.ui.theme.luxuryFontFamilyFor
import com.example.vault.data.VaultCategory
import com.example.vault.data.VaultCipher
import com.example.vault.data.VaultDecryptedChunkCache
import okhttp3.Request
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import kotlin.concurrent.thread

class BlackholeCoreUnitTest {

    @Test
    fun `dns packet codec parses ipv4 udp dns query and swaps headers cleanly`() {
        val dnsQuery = byteArrayOf(
            0x12, 0x34,
            0x01, 0x00,
            0x00, 0x01,
            0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x07, 'e'.code.toByte(), 'x'.code.toByte(), 'a'.code.toByte(), 'm'.code.toByte(),
            'p'.code.toByte(), 'l'.code.toByte(), 'e'.code.toByte(),
            0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00,
            0x00, 0x01, 0x00, 0x01,
        )
        val totalLen = 20 + 8 + dnsQuery.size
        val packet = ByteArray(totalLen)
        packet[0] = 0x45.toByte()
        packet[2] = ((totalLen ushr 8) and 0xFF).toByte()
        packet[3] = (totalLen and 0xFF).toByte()
        packet[8] = 64.toByte()
        packet[9] = 17.toByte()
        packet[12] = 10; packet[13] = 111; packet[14] = 111; packet[15] = 1
        packet[16] = 1; packet[17] = 1; packet[18] = 1; packet[19] = 1
        packet[20] = (49152 ushr 8).toByte(); packet[21] = (49152 and 0xFF).toByte()
        packet[22] = 0; packet[23] = 53
        val udpLen = 8 + dnsQuery.size
        packet[24] = (udpLen ushr 8).toByte(); packet[25] = (udpLen and 0xFF).toByte()
        System.arraycopy(dnsQuery, 0, packet, 28, dnsQuery.size)

        val parsed = DnsPacketCodec.parseIpv4UdpDnsPacket(packet, packet.size)
        assertNotNull(parsed)
        assertEquals(49152, parsed!!.srcPort)
        assertEquals(53, parsed.dstPort)
        assertArrayEquals(dnsQuery, parsed.dnsPayload)

        val respPacket = DnsPacketCodec.buildIpv4UdpDnsResponse(parsed, dnsQuery)
        assertEquals(0, DnsPacketCodec.computeChecksum(respPacket, 0, 20))
        assertArrayEquals(byteArrayOf(1, 1, 1, 1), respPacket.copyOfRange(12, 16))
        assertArrayEquals(byteArrayOf(10, 111, 111, 1), respPacket.copyOfRange(16, 20))

        // Non-DNS UDP port 443 must be rejected
        val nonDns = packet.copyOf().also { it[22] = 1; it[23] = 0xBB.toByte() }
        assertNull(DnsPacketCodec.parseIpv4UdpDnsPacket(nonDns, nonDns.size))
    }

    @Test
    fun `vault cipher nonce and counter increments handle carry across byte boundaries`() {
        val baseNonce = ByteArray(12) { 0x00 }.also { it[11] = 0xFE.toByte() }
        val step1 = VaultCipher.incrementNonce12(baseNonce, 1L)
        val step2 = VaultCipher.incrementNonce12(baseNonce, 2L)
        assertEquals(0xFF.toByte(), step1[11])
        assertEquals(0x00.toByte(), step1[10])
        assertEquals(0x00.toByte(), step2[11])
        assertEquals(0x01.toByte(), step2[10])

        val baseIv = ByteArray(16) { 0x00 }.also { it[15] = 0xFF.toByte() }
        val ivNext = VaultCipher.incrementCounterIv(baseIv, 1L)
        assertEquals(0x00.toByte(), ivNext[15])
        assertEquals(0x01.toByte(), ivNext[14])

        val aadNormal = VaultCipher.buildChunkAad(2, VaultCategory.VIDEOS, 0L, isFinal = false)
        val aadFinal = VaultCipher.buildChunkAad(2, VaultCategory.VIDEOS, 0L, isFinal = true)
        assertEquals(15, aadNormal.size)
        assertFalse(aadNormal.contentEquals(aadFinal))
    }

    @Test
    fun `okHttp redirect loop tracker stops deep 302 loop before protocol exception 21`() {
        val server = ServerSocket(0, 50, InetAddress.getByName("127.0.0.1"))
        val serverThread = thread(isDaemon = true) {
            var hop = 0
            while (!server.isClosed && hop < 25) {
                val socket = runCatching { server.accept() }.getOrNull() ?: break
                hop += 1
                socket.use { s ->
                    val reader = BufferedReader(InputStreamReader(s.getInputStream()))
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val nextTarget = "http://127.0.0.1:${server.localPort}/loop?step=$hop"
                    val response = "HTTP/1.1 302 Found\r\nLocation: $nextTarget\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                    s.getOutputStream().write(response.toByteArray(Charsets.US_ASCII))
                    s.getOutputStream().flush()
                }
            }
        }

        try {
            val client = VideoStreamExtractor.defaultOkHttpClient()
            val req = Request.Builder()
                .url("http://127.0.0.1:${server.localPort}/start")
                .build()
            client.newCall(req).execute().use { resp ->
                assertEquals(302, resp.code)
                val stoppedTarget = resp.header(VideoStreamExtractor.HEADER_REDIRECT_STOPPED)
                assertNotNull("Expected redirect loop to stop cleanly with marker header", stoppedTarget)
                assertTrue(stoppedTarget!!.contains("/loop?step="))
            }
        } finally {
            server.close()
            serverThread.join(1000)
        }
    }

    @Test
    fun `client spoofer omits Origin header on instagram page probes and matches chrome 133`() {
        val headers = ClientSpoofer.buildHeadersForUrl("https://www.instagram.com/reel/ABC123/")
        assertFalse("GET page probe headers must not inject Origin", headers.containsKey("Origin"))
        assertEquals("https://www.instagram.com/", headers["Referer"])
        assertTrue(headers["Sec-CH-UA"].orEmpty().contains("133"))
        assertTrue(headers["User-Agent"].orEmpty().contains("Chrome/133"))
    }

    @Test
    fun `standard and vault browser profiles use completely disjoint storage and english labels`() {
        val standard = BrowserProfile.STANDARD
        val vault = BrowserProfile.VAULT
        assertFalse(standard.prefsName == vault.prefsName)
        assertFalse(standard.secureVaultName == vault.secureVaultName)
        assertFalse(standard.backupVaultFileName == vault.backupVaultFileName)
        assertFalse(standard.legacyCookiesFileName == vault.legacyCookiesFileName)

        val allDefaultLabels = BrowserPreferencesStore.DEFAULT_PINNED_SITES.map { it.label } +
            BrowserPreferencesStore.DEFAULT_VAULT_PINNED_SITES.map { it.label }
        assertTrue(allDefaultLabels.isNotEmpty())
        allDefaultLabels.forEach { label ->
            assertFalse(
                "Label '$label' must not contain Arabic characters",
                label.any { ch -> ch in '\u0600'..'\u06FF' },
            )
        }
    }

    @Test
    fun `instagram html canonical extractor handles share wrapper og url and escaped json`() {
        val html = """
            <html><head>
            <meta property="og:url" content="https://www.instagram.com/reel/Cx9AbCdEf12/?igsh=foo" />
            </head></html>
        """.trimIndent()
        val extracted = InstagramUrlHelper.extractCanonicalMediaUrlFromHtml(html)
        assertEquals("https://www.instagram.com/reel/Cx9AbCdEf12/", extracted)

        val escapedJsonHtml = """
            {"canonical_url":"https:\/\/www.instagram.com\/p\/Zz987654321\/?utm_source=ig"}
        """.trimIndent()
        assertEquals(
            "https://www.instagram.com/p/Zz987654321/",
            InstagramUrlHelper.extractCanonicalMediaUrlFromHtml(escapedJsonHtml),
        )
    }

    @Test
    fun `luxury typography picks editorial serif per script and alexandria for body`() {
        assertEquals(PlayfairDisplayFontFamily, luxuryFontFamilyFor("BlackHole Vault", editorialDisplay = true))
        assertEquals(AmiriFontFamily, luxuryFontFamilyFor("فيديو إنستغرام", editorialDisplay = true))
        assertEquals(AlexandriaFontFamily, luxuryFontFamilyFor("Mixed Title عنوان", editorialDisplay = false))
    }

    @Test
    fun `browser omnibox resolver handles bare domains localhost urls and search queries`() {
        assertEquals(
            BrowserOmniboxUrlResolver.HOME_URL,
            BrowserOmniboxUrlResolver.resolveInputToUrl("   ", BrowserSearchEngine.GOOGLE),
        )
        assertEquals(
            BrowserOmniboxUrlResolver.HOME_URL,
            BrowserOmniboxUrlResolver.resolveInputToUrl("about:home", BrowserSearchEngine.DUCKDUCKGO),
        )
        assertEquals(
            "https://instagram.com/reel/abc",
            BrowserOmniboxUrlResolver.resolveInputToUrl("instagram.com/reel/abc", BrowserSearchEngine.GOOGLE),
        )
        assertEquals(
            "http://localhost:8080/api",
            BrowserOmniboxUrlResolver.resolveInputToUrl("localhost:8080/api", BrowserSearchEngine.GOOGLE),
        )
        assertEquals(
            "http://example.org/watch",
            BrowserOmniboxUrlResolver.resolveInputToUrl("http://example.org/watch", BrowserSearchEngine.GOOGLE),
        )
        assertEquals(
            "https://duckduckgo.com/?q=kotlin%20compose%20guide",
            BrowserOmniboxUrlResolver.resolveInputToUrl("kotlin compose guide", BrowserSearchEngine.DUCKDUCKGO),
        )
    }

    @Test
    fun `vault video quality ranker prioritizes resolution then bitrate then file size`() {
        val sdLow = VaultVideoQualityMetrics(
            width = 1280,
            height = 720,
            bitrateBps = 3_000_000L,
            durationMs = 15_000L,
            sizeBytes = 5_000_000L,
            lastModifiedMs = 1000L,
        )
        val fhdHighBitrate = VaultVideoQualityMetrics(
            width = 1080,
            height = 1920,
            bitrateBps = 12_000_000L,
            durationMs = 10_000L,
            sizeBytes = 15_000_000L,
            lastModifiedMs = 2000L,
        )
        val uhd4k = VaultVideoQualityMetrics(
            width = 3840,
            height = 2160,
            bitrateBps = 20_000_000L,
            durationMs = 8_000L,
            sizeBytes = 20_000_000L,
            lastModifiedMs = 500L,
        )
        val fhdLowerBitrate = VaultVideoQualityMetrics(
            width = 1080,
            height = 1920,
            bitrateBps = 5_000_000L,
            durationMs = 10_000L,
            sizeBytes = 6_250_000L,
            lastModifiedMs = 9000L,
        )

        assertEquals(2, VaultVideoQualityRanker.selectBestIndex(listOf(sdLow, fhdHighBitrate, uhd4k)))
        assertEquals(0, VaultVideoQualityRanker.selectBestIndex(listOf(fhdHighBitrate, fhdLowerBitrate)))
        assertEquals(-1, VaultVideoQualityRanker.selectBestIndex(emptyList()))
    }

    @Test
    fun `dns packet codec builds tcp rst for dot probes and extracts cache keys`() {
        val synPacket = ByteArray(40)
        synPacket[0] = 0x45.toByte()
        synPacket[2] = 0x00; synPacket[3] = 40.toByte()
        synPacket[8] = 64.toByte()
        synPacket[9] = 6.toByte() // TCP
        synPacket[12] = 10; synPacket[13] = 111; synPacket[14] = 111; synPacket[15] = 1
        synPacket[16] = 10; synPacket[17] = 111; synPacket[18] = 111; synPacket[19] = 2
        synPacket[20] = (41234 ushr 8).toByte(); synPacket[21] = (41234 and 0xFF).toByte()
        synPacket[22] = (853 ushr 8).toByte(); synPacket[23] = (853 and 0xFF).toByte()
        synPacket[27] = 99.toByte() // seq = 99
        synPacket[32] = 0x50.toByte()
        synPacket[33] = 0x02.toByte() // SYN

        val parsedSyn = DnsPacketCodec.parseIpv4TcpSynPacket(synPacket, synPacket.size)
        assertNotNull(parsedSyn)
        assertEquals(853, parsedSyn!!.dstPort)
        assertEquals(99L, parsedSyn.seqNum)

        val rstPacket = DnsPacketCodec.buildIpv4TcpRstResponse(parsedSyn)
        assertEquals(40, rstPacket.size)
        assertEquals(0, DnsPacketCodec.computeChecksum(rstPacket, 0, 20))
        assertEquals(0x14, rstPacket[33].toInt() and 0xFF) // RST + ACK
        assertEquals(100, rstPacket[31].toInt() and 0xFF) // ack = seq + 1

        val dnsQuery = byteArrayOf(
            0x12, 0x34, 0x01, 0x00, 0x00, 0x01, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
            0x03, 'a'.code.toByte(), 'p'.code.toByte(), 'i'.code.toByte(),
            0x03, 'c'.code.toByte(), 'o'.code.toByte(), 'm'.code.toByte(),
            0x00, 0x00, 0x01, 0x00, 0x01,
        )
        assertEquals("api.com|1|1", DnsPacketCodec.extractDnsQuestionCacheKey(dnsQuery))
        val newQuery = dnsQuery.copyOf().also { it[0] = 0x7A; it[1] = 0x0B }
        val rewritten = DnsPacketCodec.rewriteTransactionId(dnsQuery, newQuery)
        assertNotNull(rewritten)
        assertEquals(0x7A.toByte(), rewritten!![0])
        assertEquals(0x0B.toByte(), rewritten[1])
    }

    @Test
    fun `vault decrypted chunk cache retains hot chunks and evicts oldest`() {
        val cache = VaultDecryptedChunkCache(maxChunks = 2)
        cache.put(0L, byteArrayOf(1, 2))
        cache.put(1L, byteArrayOf(3, 4))
        assertNotNull(cache.get(0L)) // access chunk 0 -> chunk 1 becomes eldest
        cache.put(2L, byteArrayOf(5, 6))
        assertNotNull(cache.get(0L))
        assertNull(cache.get(1L))
        assertNotNull(cache.get(2L))
    }
}

