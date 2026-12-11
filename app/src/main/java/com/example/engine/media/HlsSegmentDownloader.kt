package com.example.engine.media

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.BufferedOutputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.URI
import java.nio.ByteBuffer
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

class HlsSegmentDownloader(private val client: OkHttpClient) {

    private data class HlsKeySpec(
        val method: String,
        val keyUri: String? = null,
        val ivHex: String? = null,
    )

    private data class HlsSegmentEntry(
        val url: String,
        val mediaSequence: Long,
        val keySpec: HlsKeySpec?,
        val isInitMap: Boolean = false,
    )

    private sealed interface ParsedPlaylist {
        data class VariantSelection(
            val videoPlaylistUrl: String,
            val audioPlaylistUrl: String?,
        ) : ParsedPlaylist

        data class MediaSegments(
            val segments: List<HlsSegmentEntry>,
        ) : ParsedPlaylist

        data object UnsupportedDrm : ParsedPlaylist
    }

    suspend fun downloadHlsToFile(
        playlistUrl: String,
        headers: Map<String, String>,
        outputFile: File,
        isCancelled: () -> Boolean,
        onProgress: (downloadedBytes: Long, estimatedTotalBytes: Long, speedBytesPerSec: Long) -> Unit,
        audioPlaylistUrl: String? = null,
    ): Boolean = withContext(Dispatchers.IO) {
        val (resolvedVideoUrl, detectedAudioUrl) = resolveVariantUrls(
            playlistUrl = playlistUrl,
            headers = headers,
            depth = 0,
        ) ?: return@withContext false

        val effectiveAudioUrl = audioPlaylistUrl?.takeIf { it.isNotBlank() } ?: detectedAudioUrl

        if (effectiveAudioUrl.isNullOrBlank()) {
            return@withContext downloadSinglePlaylistToFile(
                playlistUrl = resolvedVideoUrl,
                headers = headers,
                outputFile = outputFile,
                isCancelled = isCancelled,
                onProgress = onProgress,
            )
        }

        val stagingDir = File(
            outputFile.parentFile ?: outputFile.absoluteFile.parentFile,
            "hls_av_${System.currentTimeMillis()}",
        ).apply { mkdirs() }
        val videoTemp = File(stagingDir, "video_track.mp4")
        val audioTemp = File(stagingDir, "audio_track.mp4")

        val videoBytes = AtomicLong(0L)
        val audioBytes = AtomicLong(0L)
        val videoEstTotal = AtomicLong(0L)
        val audioEstTotal = AtomicLong(0L)
        val lastTick = AtomicLong(System.currentTimeMillis())
        val lastCombinedBytes = AtomicLong(0L)

        fun reportCombined() {
            val now = System.currentTimeMillis()
            val prev = lastTick.get()
            val elapsed = now - prev
            if (elapsed >= 200L && lastTick.compareAndSet(prev, now)) {
                val downloaded = videoBytes.get() + audioBytes.get()
                val estTotal = (videoEstTotal.get() + audioEstTotal.get()).takeIf { it > 0L } ?: -1L
                val prevBytes = lastCombinedBytes.getAndSet(downloaded)
                val speed = if (elapsed > 0L) ((downloaded - prevBytes) * 1000L) / elapsed else 0L
                onProgress(downloaded, estTotal, speed)
            }
        }

        try {
            val (videoOk, audioOk) = coroutineScope {
                val vJob = async(Dispatchers.IO) {
                    downloadSinglePlaylistToFile(
                        playlistUrl = resolvedVideoUrl,
                        headers = headers,
                        outputFile = videoTemp,
                        isCancelled = isCancelled,
                        onProgress = { dl, est, _ ->
                            videoBytes.set(dl)
                            if (est > 0L) videoEstTotal.set(est)
                            reportCombined()
                        },
                    )
                }
                val aJob = async(Dispatchers.IO) {
                    downloadSinglePlaylistToFile(
                        playlistUrl = effectiveAudioUrl,
                        headers = headers,
                        outputFile = audioTemp,
                        isCancelled = isCancelled,
                        onProgress = { dl, est, _ ->
                            audioBytes.set(dl)
                            if (est > 0L) audioEstTotal.set(est)
                            reportCombined()
                        },
                    )
                }
                vJob.await() to aJob.await()
            }

            if (!videoOk || isCancelled()) return@withContext false

            if (audioOk && audioTemp.exists() && audioTemp.length() > 0L) {
                val muxed = LocalMediaMuxer.mergeVideoAndAudio(videoTemp, audioTemp, outputFile)
                if (muxed && outputFile.exists() && outputFile.length() > 0L) {
                    return@withContext true
                }
            }

            // Fall back to copying videoTemp ONLY if it already contains an embedded audio track
            if (LocalMediaMuxer.hasAudioTrack(videoTemp)) {
                videoTemp.copyTo(outputFile, overwrite = true)
                return@withContext outputFile.exists() && outputFile.length() > 0L
            }
            false
        } finally {
            runCatching { stagingDir.deleteRecursively() }
        }
    }

    private fun resolveVariantUrls(
        playlistUrl: String,
        headers: Map<String, String>,
        depth: Int,
    ): Pair<String, String?>? {
        if (depth > MAX_PLAYLIST_REDIRECT_DEPTH) return null
        val playlistBody = fetchText(playlistUrl, headers) ?: return null
        return when (val parsed = parsePlaylist(playlistUrl, playlistBody)) {
            is ParsedPlaylist.UnsupportedDrm -> null
            is ParsedPlaylist.MediaSegments -> playlistUrl to null
            is ParsedPlaylist.VariantSelection -> {
                val nested = resolveVariantUrls(parsed.videoPlaylistUrl, headers, depth + 1)
                if (nested != null) {
                    nested.first to (nested.second ?: parsed.audioPlaylistUrl)
                } else {
                    parsed.videoPlaylistUrl to parsed.audioPlaylistUrl
                }
            }
        }
    }

    private suspend fun downloadSinglePlaylistToFile(
        playlistUrl: String,
        headers: Map<String, String>,
        outputFile: File,
        isCancelled: () -> Boolean,
        onProgress: (downloadedBytes: Long, estimatedTotalBytes: Long, speedBytesPerSec: Long) -> Unit,
    ): Boolean = coroutineScope {
        val (effectiveUrl, _) = resolveVariantUrls(playlistUrl, headers, depth = 0) ?: return@coroutineScope false
        val playlistBody = fetchText(effectiveUrl, headers) ?: return@coroutineScope false
        val segmentEntries = when (val parsed = parsePlaylist(effectiveUrl, playlistBody)) {
            is ParsedPlaylist.MediaSegments -> parsed.segments
            else -> emptyList()
        }
        if (segmentEntries.isEmpty()) return@coroutineScope false

        val segTempDir = File(
            outputFile.parentFile ?: outputFile.absoluteFile.parentFile,
            "hls_segs_${System.nanoTime()}",
        ).apply { mkdirs() }

        val keyCache = ConcurrentHashMap<String, ByteArray>()
        val uniqueKeyUris = segmentEntries.mapNotNull { it.keySpec?.keyUri }.distinct()
        for (keyUri in uniqueKeyUris) {
            if (isCancelled()) {
                runCatching { segTempDir.deleteRecursively() }
                return@coroutineScope false
            }
            val keyBytes = fetchBytes(keyUri, headers)
            if (keyBytes == null || keyBytes.size != 16) {
                runCatching { segTempDir.deleteRecursively() }
                return@coroutineScope false
            }
            keyCache[keyUri] = keyBytes
        }

        val totalBytes = AtomicLong(0L)
        val completedCount = AtomicInteger(0)
        val lastTick = AtomicLong(System.currentTimeMillis())
        val lastBytes = AtomicLong(0L)
        val semaphore = Semaphore(PARALLEL_SEGMENTS)

        fun maybeEmitProgress(force: Boolean = false) {
            val now = System.currentTimeMillis()
            val prev = lastTick.get()
            val elapsed = (now - prev).coerceAtLeast(1L)
            if ((force || elapsed >= 180L) && lastTick.compareAndSet(prev, now)) {
                val dl = totalBytes.get()
                val done = completedCount.get().coerceAtLeast(1)
                val prevB = lastBytes.getAndSet(dl)
                val speed = ((dl - prevB) * 1000L) / elapsed
                val avgPerSeg = dl / done
                val estTotal = avgPerSeg * segmentEntries.size
                onProgress(dl, estTotal, speed)
            }
        }

        try {
            val segmentFiles = segmentEntries.indices.map { idx ->
                File(segTempDir, "seg_${idx.toString().padStart(6, '0')}.part")
            }

            val jobs = segmentEntries.mapIndexed { index, entry ->
                async(Dispatchers.IO) {
                    semaphore.withPermit {
                        if (isCancelled()) throw CancellationException("Cancelled by user")
                        val targetSegFile = segmentFiles[index]
                        val aesKeyBytes = if (!entry.isInitMap && entry.keySpec?.method == "AES-128") {
                            entry.keySpec.keyUri?.let { keyCache[it] }
                                ?: throw IllegalStateException("Missing AES-128 key for segment $index")
                        } else {
                            null
                        }

                        var ok = false
                        for (attempt in 0 until 2) {
                            if (isCancelled()) throw CancellationException("Cancelled by user")
                            val reqBuilder = Request.Builder().url(entry.url)
                            headers.forEach { (k, v) -> reqBuilder.header(k, v) }

                            val downloadedThisTry = runCatching {
                                client.newCall(reqBuilder.build()).execute().use { response ->
                                    if (!response.isSuccessful) return@use -1L
                                    val stream = response.body?.byteStream() ?: return@use -1L

                                    if (aesKeyBytes != null) {
                                        val encryptedStream = ByteArrayOutputStream()
                                        val buffer = ByteArray(32 * 1024)
                                        while (true) {
                                            if (isCancelled()) throw CancellationException("Cancelled by user")
                                            val read = stream.read(buffer)
                                            if (read == -1) break
                                            encryptedStream.write(buffer, 0, read)
                                        }
                                        val rawEncrypted = encryptedStream.toByteArray()
                                        if (rawEncrypted.isEmpty()) return@use -1L
                                        val ivBytes = buildAesIv(entry.keySpec?.ivHex, entry.mediaSequence)
                                        val cipher = Cipher.getInstance("AES/CBC/PKCS7Padding").apply {
                                            init(
                                                Cipher.DECRYPT_MODE,
                                                SecretKeySpec(aesKeyBytes, "AES"),
                                                IvParameterSpec(ivBytes),
                                            )
                                        }
                                        val decrypted = cipher.doFinal(rawEncrypted)
                                        BufferedOutputStream(FileOutputStream(targetSegFile), 128 * 1024).use { out ->
                                            out.write(decrypted)
                                            out.flush()
                                        }
                                        val sizeLong = decrypted.size.toLong()
                                        totalBytes.addAndGet(sizeLong)
                                        maybeEmitProgress(force = false)
                                        sizeLong
                                    } else {
                                        var written = 0L
                                        BufferedOutputStream(FileOutputStream(targetSegFile), 128 * 1024).use { out ->
                                            val buffer = ByteArray(64 * 1024)
                                            while (true) {
                                                if (isCancelled()) throw CancellationException("Cancelled by user")
                                                val read = stream.read(buffer)
                                                if (read == -1) break
                                                out.write(buffer, 0, read)
                                                written += read
                                                totalBytes.addAndGet(read.toLong())
                                                maybeEmitProgress(force = false)
                                            }
                                            out.flush()
                                        }
                                        written
                                    }
                                }
                            }.getOrElse { err ->
                                if (err is CancellationException) throw err
                                -1L
                            }

                            if (downloadedThisTry > 0L) {
                                ok = true
                                completedCount.incrementAndGet()
                                maybeEmitProgress(force = false)
                                break
                            }
                        }
                        if (!ok) {
                            throw IllegalStateException("HLS segment $index failed to download")
                        }
                    }
                }
            }

            jobs.awaitAll()
            maybeEmitProgress(force = true)

            if (isCancelled()) throw CancellationException("Cancelled by user")

            // Concatenate segments in exact playlist order using 256 KB buffer
            outputFile.parentFile?.mkdirs()
            BufferedOutputStream(FileOutputStream(outputFile), 256 * 1024).use { out ->
                val copyBuf = ByteArray(128 * 1024)
                for (segFile in segmentFiles) {
                    if (isCancelled()) throw CancellationException("Cancelled by user")
                    FileInputStream(segFile).use { input ->
                        while (true) {
                            val read = input.read(copyBuf)
                            if (read == -1) break
                            out.write(copyBuf, 0, read)
                        }
                    }
                    runCatching { segFile.delete() }
                }
                out.flush()
            }

            outputFile.exists() && outputFile.length() > 0L
        } finally {
            runCatching { segTempDir.deleteRecursively() }
        }
    }

    private fun fetchText(url: String, headers: Map<String, String>): String? {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string() else null
            }
        }.getOrNull()
    }

    private fun fetchBytes(url: String, headers: Map<String, String>): ByteArray? {
        val reqBuilder = Request.Builder().url(url)
        headers.forEach { (k, v) -> reqBuilder.header(k, v) }
        return runCatching {
            client.newCall(reqBuilder.build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.bytes() else null
            }
        }.getOrNull()
    }

    private fun parsePlaylist(baseUrl: String, m3u8: String): ParsedPlaylist {
        val baseUri = runCatching { URI(baseUrl) }.getOrNull() ?: return ParsedPlaylist.MediaSegments(emptyList())
        val lines = m3u8.lines().map { it.trim() }.filter { it.isNotBlank() }

        // Check for master playlist variants (#EXT-X-STREAM-INF)
        val hasVariants = lines.any { it.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true) }
        if (hasVariants) {
            var bestVariantUrl: String? = null
            var bestScore = -1L
            var defaultAudioUrl: String? = null
            var fallbackAudioUrl: String? = null

            for (i in lines.indices) {
                val line = lines[i]
                if (line.startsWith("#EXT-X-MEDIA:", ignoreCase = true) &&
                    line.contains("TYPE=AUDIO", ignoreCase = true)
                ) {
                    val uriAttr = extractQuotedAttr(line, "URI")
                    if (!uriAttr.isNullOrBlank()) {
                        val resolved = baseUri.resolve(uriAttr).toString()
                        if (line.contains("DEFAULT=YES", ignoreCase = true)) {
                            defaultAudioUrl = resolved
                        } else if (fallbackAudioUrl == null) {
                            fallbackAudioUrl = resolved
                        }
                    }
                } else if (line.startsWith("#EXT-X-STREAM-INF:", ignoreCase = true)) {
                    val nextUrlLine = lines.drop(i + 1).firstOrNull { !it.startsWith("#") } ?: continue
                    val bandwidth = Regex("""BANDWIDTH=(\d+)""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)?.toLongOrNull() ?: 0L
                    val resMatch = Regex("""RESOLUTION=(\d+)x(\d+)""", RegexOption.IGNORE_CASE)
                        .find(line)
                    val pixels = if (resMatch != null) {
                        val w = resMatch.groupValues[1].toLongOrNull() ?: 0L
                        val h = resMatch.groupValues[2].toLongOrNull() ?: 0L
                        w * h
                    } else {
                        0L
                    }
                    val score = pixels * 10_000L + bandwidth
                    if (score > bestScore || bestVariantUrl == null) {
                        bestScore = score
                        bestVariantUrl = baseUri.resolve(nextUrlLine).toString()
                    }
                }
            }

            if (!bestVariantUrl.isNullOrBlank()) {
                return ParsedPlaylist.VariantSelection(
                    videoPlaylistUrl = bestVariantUrl,
                    audioPlaylistUrl = defaultAudioUrl ?: fallbackAudioUrl,
                )
            }
        }

        // Media playlist parsing with #EXT-X-MEDIA-SEQUENCE, #EXT-X-KEY, and #EXT-X-MAP
        val segments = mutableListOf<HlsSegmentEntry>()
        var currentSequence = 0L
        var activeKey: HlsKeySpec? = null

        for (line in lines) {
            when {
                line.startsWith("#EXT-X-MEDIA-SEQUENCE:", ignoreCase = true) -> {
                    currentSequence = line.substringAfter(":").trim().toLongOrNull() ?: 0L
                }
                line.startsWith("#EXT-X-KEY:", ignoreCase = true) -> {
                    val method = Regex("""METHOD=([A-Za-z0-9-]+)""", RegexOption.IGNORE_CASE)
                        .find(line)?.groupValues?.getOrNull(1)?.uppercase().orEmpty()
                    if (method == "NONE") {
                        activeKey = null
                    } else if (method == "SAMPLE-AES" || method == "SAMPLE-AES-CTR" || method == "SAMPLE-AES-CENC") {
                        return ParsedPlaylist.UnsupportedDrm
                    } else if (method == "AES-128") {
                        val uriAttr = extractQuotedAttr(line, "URI")
                        if (uriAttr.isNullOrBlank() || uriAttr.startsWith("skd://", ignoreCase = true)) {
                            return ParsedPlaylist.UnsupportedDrm
                        }
                        val ivAttr = Regex("""IV=(?:0x|0X)?([0-9a-fA-F]+)""")
                            .find(line)?.groupValues?.getOrNull(1)
                        activeKey = HlsKeySpec(
                            method = "AES-128",
                            keyUri = baseUri.resolve(uriAttr).toString(),
                            ivHex = ivAttr,
                        )
                    }
                }
                line.startsWith("#EXT-X-MAP:", ignoreCase = true) -> {
                    val uriAttr = extractQuotedAttr(line, "URI")
                    if (!uriAttr.isNullOrBlank()) {
                        segments.add(
                            HlsSegmentEntry(
                                url = baseUri.resolve(uriAttr).toString(),
                                mediaSequence = currentSequence,
                                keySpec = null,
                                isInitMap = true,
                            ),
                        )
                    }
                }
                !line.startsWith("#") -> {
                    segments.add(
                        HlsSegmentEntry(
                            url = baseUri.resolve(line).toString(),
                            mediaSequence = currentSequence,
                            keySpec = activeKey,
                            isInitMap = false,
                        ),
                    )
                    currentSequence += 1L
                }
            }
        }

        return ParsedPlaylist.MediaSegments(segments)
    }

    private fun extractQuotedAttr(line: String, attrName: String): String? {
        return Regex("""$attrName=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(line)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun buildAesIv(ivHex: String?, sequenceNumber: Long): ByteArray {
        val out = ByteArray(16)
        if (!ivHex.isNullOrBlank()) {
            val normalized = ivHex.trim().removePrefix("0x").removePrefix("0X").padStart(32, '0').takeLast(32)
            val parsedOk = runCatching {
                for (i in 0 until 16) {
                    out[i] = normalized.substring(i * 2, i * 2 + 2).toInt(16).toByte()
                }
                true
            }.getOrDefault(false)
            if (parsedOk) return out
        }
        // RFC 8216 default IV: 128-bit big-endian integer representation of media sequence number
        ByteBuffer.wrap(out).putLong(8, sequenceNumber)
        return out
    }

    companion object {
        private const val PARALLEL_SEGMENTS = 6
        private const val MAX_PLAYLIST_REDIRECT_DEPTH = 3
    }
}
