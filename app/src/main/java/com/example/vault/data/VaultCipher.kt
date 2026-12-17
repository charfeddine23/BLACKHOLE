package com.example.vault.data

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.CipherInputStream
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

@Serializable
data class VaultHeaderMetadata(
    val n: String,
    val m: String,
)

data class VaultEncryptedHeader(
    val category: VaultCategory,
    val plaintextSize: Long,
    val payloadIv: ByteArray,
    val payloadStartOffset: Long,
    val metadata: VaultHeaderMetadata,
    val formatVersion: Byte = 1,
)

interface VaultRandomAccessReader : AutoCloseable {
    val totalLength: Long
    fun readAt(offset: Long, dest: ByteArray, destOffset: Int, length: Int): Int
}

class VaultDecryptedChunkCache(private val maxChunks: Int = 8) {
    private val cache = object : LinkedHashMap<Long, ByteArray>(maxChunks + 2, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Long, ByteArray>?): Boolean {
            return size > maxChunks
        }
    }

    @Synchronized
    fun get(chunkIndex: Long): ByteArray? = cache[chunkIndex]

    @Synchronized
    fun put(chunkIndex: Long, plainBytes: ByteArray) {
        cache[chunkIndex] = plainBytes
    }

    @Synchronized
    fun clear() {
        cache.clear()
    }
}

class FileVaultRandomAccessReader(private val file: File) : VaultRandomAccessReader {
    private val raf = RandomAccessFile(file, "r")
    override val totalLength: Long = raf.length()

    @Synchronized
    override fun readAt(offset: Long, dest: ByteArray, destOffset: Int, length: Int): Int {
        if (offset < 0L || offset >= totalLength || length <= 0) return -1
        raf.seek(offset)
        return raf.read(dest, destOffset, length)
    }

    override fun close() {
        runCatching { raf.close() }
    }
}

class ChannelVaultRandomAccessReader(
    private val pfd: android.os.ParcelFileDescriptor,
) : VaultRandomAccessReader {
    private val stream = java.io.FileInputStream(pfd.fileDescriptor)
    private val channel = stream.channel
    override val totalLength: Long = runCatching { channel.size() }.getOrDefault(0L)

    @Synchronized
    override fun readAt(offset: Long, dest: ByteArray, destOffset: Int, length: Int): Int {
        if (offset < 0L || offset >= totalLength || length <= 0) return -1
        val bb = ByteBuffer.wrap(dest, destOffset, length)
        var totalRead = 0
        var currOffset = offset
        while (bb.hasRemaining()) {
            val read = channel.read(bb, currOffset)
            if (read <= 0) break
            totalRead += read
            currOffset += read
        }
        return if (totalRead == 0) -1 else totalRead
    }

    override fun close() {
        runCatching { channel.close() }
        runCatching { stream.close() }
        runCatching { pfd.close() }
    }
}

class VaultCipher(
    context: Context,
    private val testKeyOverride: SecretKey? = null,
) {
    private val appContext = context.applicationContext
    private val secureRandom = SecureRandom()
    private val keyLock = Any()

    @Volatile
    private var cachedDek: SecretKey? = testKeyOverride

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    private fun getOrCreateDataKey(): SecretKey {
        cachedDek?.let { return it }
        synchronized(keyLock) {
            cachedDek?.let { return it }
            val prefs = appContext.getSharedPreferences(KEY_PREFS_NAME, Context.MODE_PRIVATE)
            val existing = loadStoredKey(prefs)
            if (existing != null) {
                cachedDek = existing
                return existing
            }
            val rawDek = ByteArray(AES_KEY_SIZE_BYTES).apply { secureRandom.nextBytes(this) }
            val newKey = SecretKeySpec(rawDek, "AES")
            storeDataKey(prefs, rawDek)
            cachedDek = newKey
            return newKey
        }
    }

    private fun loadStoredKey(prefs: SharedPreferences): SecretKey? {
        val wrappedCtB64 = prefs.getString(KEY_WRAPPED_DEK_CT, null)
        val wrappedIvB64 = prefs.getString(KEY_WRAPPED_DEK_IV, null)
        if (!wrappedCtB64.isNullOrBlank() && !wrappedIvB64.isNullOrBlank()) {
            val decrypted = runCatching {
                val masterKey = getOrCreateKeystoreMasterKey() ?: return@runCatching null
                val cipher = Cipher.getInstance(GCM_TRANSFORM)
                val iv = Base64.decode(wrappedIvB64, Base64.NO_WRAP)
                val ct = Base64.decode(wrappedCtB64, Base64.NO_WRAP)
                cipher.init(Cipher.DECRYPT_MODE, masterKey, GCMParameterSpec(GCM_TAG_BITS, iv))
                val raw = cipher.doFinal(ct)
                SecretKeySpec(raw, "AES")
            }.getOrNull()
            if (decrypted != null) {
                if (prefs.contains(KEY_FALLBACK_DEK)) {
                    prefs.edit().remove(KEY_FALLBACK_DEK).apply()
                }
                return decrypted
            }
        }

        // Migrate any legacy fallback key into KeyStore-wrapped storage immediately
        val rawFallbackB64 = prefs.getString(KEY_FALLBACK_DEK, null)
        if (!rawFallbackB64.isNullOrBlank()) {
            val raw = runCatching { Base64.decode(rawFallbackB64, Base64.NO_WRAP) }.getOrNull()
            if (raw != null && raw.size == AES_KEY_SIZE_BYTES) {
                storeDataKey(prefs, raw)
                return SecretKeySpec(raw, "AES")
            }
        }
        return null
    }

    private fun storeDataKey(prefs: SharedPreferences, rawDek: ByteArray) {
        val keystoreWrapped = runCatching {
            val masterKey = getOrCreateKeystoreMasterKey() ?: return@runCatching false
            val cipher = Cipher.getInstance(GCM_TRANSFORM)
            cipher.init(Cipher.ENCRYPT_MODE, masterKey)
            val wrappedCt = cipher.doFinal(rawDek)
            val wrappedIv = cipher.iv
            prefs.edit()
                .putString(KEY_WRAPPED_DEK_CT, Base64.encodeToString(wrappedCt, Base64.NO_WRAP))
                .putString(KEY_WRAPPED_DEK_IV, Base64.encodeToString(wrappedIv, Base64.NO_WRAP))
                .remove(KEY_FALLBACK_DEK)
                .commit()
        }.getOrDefault(false)

        if (!keystoreWrapped) {
            throw IllegalStateException("Failed to secure encryption key via Android KeyStore.")
        }
    }

    private fun getOrCreateKeystoreMasterKey(): SecretKey? {
        return runCatching {
            val ks = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
            val existing = ks.getKey(KEYSTORE_ALIAS, null) as? SecretKey
            if (existing != null) return@runCatching existing

            val keyGen = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
            val spec = KeyGenParameterSpec.Builder(
                KEYSTORE_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
            keyGen.init(spec)
            keyGen.generateKey()
        }.getOrNull()
    }

    fun encryptStreamToOutput(
        inputStream: InputStream,
        outputStream: OutputStream,
        metadata: VaultHeaderMetadata,
        category: VaultCategory,
        expectedPlaintextSize: Long,
        onBytesRead: (Long) -> Unit = {},
    ): Long {
        val dek = getOrCreateDataKey()
        val payloadIv = ByteArray(AES_BLOCK_SIZE).apply { secureRandom.nextBytes(this) }
        val metaJsonBytes = json.encodeToString(metadata).toByteArray(Charsets.UTF_8)

        val metaIv = ByteArray(GCM_IV_BYTES).apply { secureRandom.nextBytes(this) }
        val metaCipher = Cipher.getInstance(GCM_TRANSFORM).apply {
            init(Cipher.ENCRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, metaIv))
        }
        val metaCt = metaCipher.doFinal(metaJsonBytes)
        val metaBlob = metaIv + metaCt
        require(metaBlob.size <= 65_535) { "Vault header metadata exceeds limit." }

        val prefix = ByteBuffer.allocate(FIXED_PREFIX_BYTES).order(ByteOrder.BIG_ENDIAN).apply {
            put(MAGIC_BYTES)
            put(FORMAT_VERSION_V2)
            put(category.ordinal.toByte())
            putLong(expectedPlaintextSize)
            put(payloadIv)
            putShort(metaBlob.size.toShort())
        }.array()

        outputStream.write(prefix)
        outputStream.write(metaBlob)

        val baseNonce = payloadIv.copyOfRange(0, GCM_IV_BYTES)
        val chunkBuffer = ByteArray(CHUNK_PLAIN_BYTES)
        var filled = 0
        var chunkIndex = 0L
        var totalProcessed = 0L
        val gcmCipher = Cipher.getInstance(GCM_TRANSFORM)

        fun flushChunk(length: Int, isFinal: Boolean) {
            val nonce = incrementNonce12(baseNonce, chunkIndex)
            val aad = buildChunkAad(FORMAT_VERSION_V2, category, chunkIndex, isFinal)
            gcmCipher.init(Cipher.ENCRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, nonce))
            gcmCipher.updateAAD(aad)
            val encrypted = gcmCipher.doFinal(chunkBuffer, 0, length)
            outputStream.write(encrypted)
            chunkIndex++
        }

        while (true) {
            val read = inputStream.read(chunkBuffer, filled, CHUNK_PLAIN_BYTES - filled)
            if (read == -1) {
                flushChunk(filled, isFinal = true)
                break
            }
            filled += read
            totalProcessed += read
            onBytesRead(totalProcessed)
            if (filled == CHUNK_PLAIN_BYTES) {
                // Peek one byte to know if this full chunk is also the final chunk
                val peek = inputStream.read()
                if (peek == -1) {
                    flushChunk(filled, isFinal = true)
                    break
                } else {
                    flushChunk(filled, isFinal = false)
                    chunkBuffer[0] = peek.toByte()
                    filled = 1
                    totalProcessed += 1L
                    onBytesRead(totalProcessed)
                }
            }
        }

        outputStream.flush()
        return totalProcessed
    }

    fun patchPlaintextSizeInFile(file: File, actualSize: Long) {
        runCatching {
            RandomAccessFile(file, "rw").use { raf ->
                if (raf.length() >= FIXED_PREFIX_BYTES) {
                    raf.seek(6L)
                    raf.writeLong(actualSize)
                }
            }
        }
    }

    fun patchPlaintextSizeInUri(uri: Uri, actualSize: Long) {
        runCatching {
            appContext.contentResolver.openFileDescriptor(uri, "rw")?.use { pfd ->
                FileOutputStream(pfd.fileDescriptor).channel.use { channel ->
                    if (channel.size() >= FIXED_PREFIX_BYTES) {
                        val bb = ByteBuffer.allocate(8).order(ByteOrder.BIG_ENDIAN).putLong(actualSize)
                        bb.flip()
                        channel.write(bb, 6L)
                        channel.force(true)
                    }
                }
            }
        }
    }

    fun isEncryptedFile(file: File): Boolean {
        if (!file.exists() || !file.isFile || file.length() < FIXED_PREFIX_BYTES) return false
        return runCatching {
            file.inputStream().use { stream ->
                val magic = ByteArray(4)
                val read = stream.read(magic)
                read == 4 && magic.contentEquals(MAGIC_BYTES)
            }
        }.getOrDefault(false)
    }

    fun readHeader(file: File): VaultEncryptedHeader? {
        if (!file.exists() || !file.isFile || file.length() < FIXED_PREFIX_BYTES) return null
        return runCatching {
            BufferedInputStream(file.inputStream(), 1024).use { stream ->
                readHeaderFromStream(stream, file.length())
            }
        }.getOrNull()
    }

    fun readHeader(uri: Uri): VaultEncryptedHeader? {
        return runCatching {
            val totalLen = appContext.contentResolver.openAssetFileDescriptor(uri, "r")?.use { afd ->
                afd.length
            } ?: -1L
            appContext.contentResolver.openInputStream(uri)?.use { raw ->
                BufferedInputStream(raw, 1024).use { stream ->
                    readHeaderFromStream(stream, totalLen)
                }
            }
        }.getOrNull()
    }

    private fun readHeaderFromStream(
        stream: InputStream,
        totalContainerLength: Long = -1L,
    ): VaultEncryptedHeader? {
        val prefix = ByteArray(FIXED_PREFIX_BYTES)
        if (!readExact(stream, prefix)) return null
        if (!prefix.copyOfRange(0, 4).contentEquals(MAGIC_BYTES)) return null

        val bb = ByteBuffer.wrap(prefix).order(ByteOrder.BIG_ENDIAN)
        bb.position(4)
        val version = bb.get()
        if (version != FORMAT_VERSION_V1 && version != FORMAT_VERSION_V2) return null
        val catOrdinal = bb.get().toInt() and 0xFF
        val category = VaultCategory.entries.getOrElse(catOrdinal) { VaultCategory.FILES }
        val storedSize = bb.long
        val payloadIv = ByteArray(AES_BLOCK_SIZE).also { bb.get(it) }
        val metaBlobLen = bb.short.toInt() and 0xFFFF
        if (metaBlobLen <= GCM_IV_BYTES || metaBlobLen > 65_535) return null

        val metaBlob = ByteArray(metaBlobLen)
        if (!readExact(stream, metaBlob)) return null

        val dek = getOrCreateDataKey()
        val metaIv = metaBlob.copyOfRange(0, GCM_IV_BYTES)
        val metaCt = metaBlob.copyOfRange(GCM_IV_BYTES, metaBlob.size)
        val metaPlain = Cipher.getInstance(GCM_TRANSFORM).run {
            init(Cipher.DECRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, metaIv))
            doFinal(metaCt)
        }
        val metadata = json.decodeFromString<VaultHeaderMetadata>(metaPlain.toString(Charsets.UTF_8))
        val payloadStartOffset = FIXED_PREFIX_BYTES.toLong() + metaBlobLen.toLong()
        val resolvedSize = computePlaintextSizeFromContainer(
            version = version,
            storedSize = storedSize,
            totalContainerLength = totalContainerLength,
            payloadStartOffset = payloadStartOffset,
        )
        return VaultEncryptedHeader(
            category = category,
            plaintextSize = resolvedSize,
            payloadIv = payloadIv,
            payloadStartOffset = payloadStartOffset,
            metadata = metadata,
            formatVersion = version,
        )
    }

    fun resolvePlaintextLength(
        totalContainerLength: Long,
        header: VaultEncryptedHeader,
    ): Long {
        return computePlaintextSizeFromContainer(
            version = header.formatVersion,
            storedSize = header.plaintextSize,
            totalContainerLength = totalContainerLength,
            payloadStartOffset = header.payloadStartOffset,
        )
    }

    private fun computePlaintextSizeFromContainer(
        version: Byte,
        storedSize: Long,
        totalContainerLength: Long,
        payloadStartOffset: Long,
    ): Long {
        if (totalContainerLength < payloadStartOffset) {
            return storedSize.coerceAtLeast(0L)
        }
        val encodedPayload = (totalContainerLength - payloadStartOffset).coerceAtLeast(0L)
        if (version == FORMAT_VERSION_V1) {
            return if (storedSize > 0L) minOf(storedSize, encodedPayload) else encodedPayload
        }
        val maxPossibleFromContainer = deriveV2PlaintextSizeFromEncoded(encodedPayload)
        return if (storedSize >= 0L) {
            minOf(storedSize, maxPossibleFromContainer)
        } else {
            maxPossibleFromContainer
        }
    }

    private fun deriveV2PlaintextSizeFromEncoded(encodedLen: Long): Long {
        if (encodedLen <= GCM_TAG_BYTES.toLong()) return 0L
        val fullEncChunkSize = (CHUNK_PLAIN_BYTES + GCM_TAG_BYTES).toLong()
        val fullChunks = encodedLen / fullEncChunkSize
        val remainder = encodedLen % fullEncChunkSize
        return when {
            remainder >= GCM_TAG_BYTES.toLong() -> {
                fullChunks * CHUNK_PLAIN_BYTES.toLong() + (remainder - GCM_TAG_BYTES.toLong())
            }
            fullChunks > 0L -> fullChunks * CHUNK_PLAIN_BYTES.toLong()
            else -> 0L
        }
    }

    fun openDecryptedInputStream(file: File): InputStream {
        val raw = BufferedInputStream(file.inputStream(), 64 * 1024)
        raw.mark(FIXED_PREFIX_BYTES + 4)
        val magic = ByteArray(4)
        val read = raw.read(magic)
        raw.reset()
        if (read < 4 || !magic.contentEquals(MAGIC_BYTES)) {
            return raw
        }
        val header = readHeaderFromStream(raw, file.length())
            ?: throw IllegalStateException("Failed to read encrypted file header.")
        return wrapDecryptedStream(raw, header)
    }

    fun openDecryptedInputStream(uri: Uri): InputStream {
        val raw = appContext.contentResolver.openInputStream(uri)
            ?: throw IllegalStateException("Unable to open file from selected folder.")
        val buffered = BufferedInputStream(raw, 64 * 1024)
        buffered.mark(FIXED_PREFIX_BYTES + 4)
        val magic = ByteArray(4)
        val read = buffered.read(magic)
        buffered.reset()
        if (read < 4 || !magic.contentEquals(MAGIC_BYTES)) {
            return buffered
        }
        val header = readHeaderFromStream(buffered, -1L)
            ?: throw IllegalStateException("Failed to decrypt encrypted file header.")
        return wrapDecryptedStream(buffered, header)
    }

    private fun wrapDecryptedStream(payloadStream: InputStream, header: VaultEncryptedHeader): InputStream {
        val dek = getOrCreateDataKey()
        return if (header.formatVersion == FORMAT_VERSION_V1) {
            val cipher = Cipher.getInstance(CTR_TRANSFORM).apply {
                init(Cipher.DECRYPT_MODE, dek, IvParameterSpec(header.payloadIv))
            }
            CipherInputStream(payloadStream, cipher)
        } else {
            ChunkedGcmInputStream(payloadStream, dek, header)
        }
    }

    fun decryptRange(
        reader: VaultRandomAccessReader,
        header: VaultEncryptedHeader,
        plaintextOffset: Long,
        dest: ByteArray,
        destOffset: Int,
        length: Int,
        chunkCache: VaultDecryptedChunkCache? = null,
    ): Int {
        if (length <= 0) return 0
        if (header.formatVersion == FORMAT_VERSION_V1) {
            return decryptRangeLegacyV1(reader, header, plaintextOffset, dest, destOffset, length)
        }
        return decryptRangeGcmV2(reader, header, plaintextOffset, dest, destOffset, length, chunkCache)
    }

    private fun decryptRangeLegacyV1(
        reader: VaultRandomAccessReader,
        header: VaultEncryptedHeader,
        plaintextOffset: Long,
        dest: ByteArray,
        destOffset: Int,
        length: Int,
    ): Int {
        val payloadAvailable = (reader.totalLength - header.payloadStartOffset).coerceAtLeast(0L)
        val effectivePayloadLength = if (header.plaintextSize > 0L) {
            minOf(header.plaintextSize, payloadAvailable)
        } else {
            payloadAvailable
        }
        if (plaintextOffset < 0L || plaintextOffset >= effectivePayloadLength) return -1

        val bytesWanted = minOf(length.toLong(), effectivePayloadLength - plaintextOffset).toInt()
        if (bytesWanted <= 0) return -1

        val blockIndex = plaintextOffset / AES_BLOCK_SIZE.toLong()
        val intraBlockOffset = (plaintextOffset % AES_BLOCK_SIZE.toLong()).toInt()
        val ciphertextReadOffset = header.payloadStartOffset + (blockIndex * AES_BLOCK_SIZE.toLong())
        val rawToRead = bytesWanted + intraBlockOffset

        val ciphertextBuffer = ByteArray(rawToRead)
        var totalRead = 0
        while (totalRead < rawToRead) {
            val read = reader.readAt(
                ciphertextReadOffset + totalRead,
                ciphertextBuffer,
                totalRead,
                rawToRead - totalRead,
            )
            if (read <= 0) break
            totalRead += read
        }
        if (totalRead <= intraBlockOffset) return -1

        val dek = getOrCreateDataKey()
        val blockIv = incrementCounterIv(header.payloadIv, blockIndex)
        val cipher = Cipher.getInstance(CTR_TRANSFORM).apply {
            init(Cipher.DECRYPT_MODE, dek, IvParameterSpec(blockIv))
        }
        val decrypted = cipher.doFinal(ciphertextBuffer, 0, totalRead)
        val validPlainLen = (decrypted.size - intraBlockOffset).coerceAtMost(bytesWanted)
        if (validPlainLen <= 0) return -1
        System.arraycopy(decrypted, intraBlockOffset, dest, destOffset, validPlainLen)
        return validPlainLen
    }

    private fun decryptRangeGcmV2(
        reader: VaultRandomAccessReader,
        header: VaultEncryptedHeader,
        plaintextOffset: Long,
        dest: ByteArray,
        destOffset: Int,
        length: Int,
        chunkCache: VaultDecryptedChunkCache? = null,
    ): Int {
        val effectivePlainLen = resolvePlaintextLength(reader.totalLength, header)
        if (plaintextOffset < 0L || plaintextOffset >= effectivePlainLen) return -1

        val totalToCopy = minOf(length.toLong(), effectivePlainLen - plaintextOffset).toInt()
        if (totalToCopy <= 0) return -1

        val encChunkStride = (CHUNK_PLAIN_BYTES + GCM_TAG_BYTES).toLong()
        val lastChunkIndex = if (effectivePlainLen == 0L) 0L else (effectivePlainLen - 1L) / CHUNK_PLAIN_BYTES.toLong()
        val dek = getOrCreateDataKey()
        val baseNonce = header.payloadIv.copyOfRange(0, GCM_IV_BYTES)
        var cipher: Cipher? = null

        var copied = 0
        var currPlainOffset = plaintextOffset
        while (copied < totalToCopy) {
            val chunkIndex = currPlainOffset / CHUNK_PLAIN_BYTES.toLong()
            val intraChunkOffset = (currPlainOffset % CHUNK_PLAIN_BYTES.toLong()).toInt()
            val cachedPlain = chunkCache?.get(chunkIndex)
            val plainChunk = if (cachedPlain != null) {
                cachedPlain
            } else {
                val isFinal = chunkIndex == lastChunkIndex
                val encChunkStart = header.payloadStartOffset + chunkIndex * encChunkStride
                val encExpectedLen = if (!isFinal) {
                    (CHUNK_PLAIN_BYTES + GCM_TAG_BYTES)
                } else {
                    (reader.totalLength - encChunkStart)
                        .coerceIn(0L, (CHUNK_PLAIN_BYTES + GCM_TAG_BYTES).toLong())
                        .toInt()
                }
                if (encExpectedLen < GCM_TAG_BYTES) return if (copied > 0) copied else -1

                val encBuf = ByteArray(encExpectedLen)
                var encRead = 0
                while (encRead < encExpectedLen) {
                    val r = reader.readAt(encChunkStart + encRead, encBuf, encRead, encExpectedLen - encRead)
                    if (r <= 0) break
                    encRead += r
                }
                if (encRead != encExpectedLen) {
                    throw IOException("Corrupt or truncated encrypted vault chunk at index $chunkIndex.")
                }

                val activeCipher = cipher ?: Cipher.getInstance(GCM_TRANSFORM).also { cipher = it }
                val nonce = incrementNonce12(baseNonce, chunkIndex)
                val aad = buildChunkAad(FORMAT_VERSION_V2, header.category, chunkIndex, isFinal)
                activeCipher.init(Cipher.DECRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, nonce))
                activeCipher.updateAAD(aad)
                val decrypted = activeCipher.doFinal(encBuf, 0, encRead)
                chunkCache?.put(chunkIndex, decrypted)
                decrypted
            }
            val availInChunk = plainChunk.size - intraChunkOffset
            if (availInChunk <= 0) break
            val copyLen = minOf(availInChunk, totalToCopy - copied)
            System.arraycopy(plainChunk, intraChunkOffset, dest, destOffset + copied, copyLen)
            copied += copyLen
            currPlainOffset += copyLen
        }
        return if (copied > 0) copied else -1
    }

    private inner class ChunkedGcmInputStream(
        private val source: InputStream,
        private val dek: SecretKey,
        private val header: VaultEncryptedHeader,
    ) : InputStream() {
        private val encChunkMax = CHUNK_PLAIN_BYTES + GCM_TAG_BYTES
        private val baseNonce = header.payloadIv.copyOfRange(0, GCM_IV_BYTES)
        private val cipher = Cipher.getInstance(GCM_TRANSFORM)
        private val encBuf = ByteArray(encChunkMax)
        private var currentPlain: ByteArray = ByteArray(0)
        private var plainPos = 0
        private var plainLen = 0
        private var chunkIndex = 0L
        private var eofReached = false
        private var lookaheadByte: Int = source.read()

        override fun read(): Int {
            val single = ByteArray(1)
            val r = read(single, 0, 1)
            return if (r <= 0) -1 else (single[0].toInt() and 0xFF)
        }

        override fun read(b: ByteArray, off: Int, len: Int): Int {
            if (len <= 0) return 0
            if (plainPos >= plainLen && !decodeNextChunk()) {
                return -1
            }
            val available = plainLen - plainPos
            val toCopy = minOf(len, available)
            System.arraycopy(currentPlain, plainPos, b, off, toCopy)
            plainPos += toCopy
            return toCopy
        }

        private fun decodeNextChunk(): Boolean {
            if (eofReached) return false
            if (lookaheadByte == -1) {
                if (chunkIndex == 0L) {
                    throw IOException("Empty encrypted payload in v2 vault stream.")
                }
                eofReached = true
                return false
            }

            encBuf[0] = lookaheadByte.toByte()
            var encFilled = 1
            while (encFilled < encChunkMax) {
                val r = source.read(encBuf, encFilled, encChunkMax - encFilled)
                if (r == -1) break
                encFilled += r
            }

            lookaheadByte = source.read()
            val isFinal = lookaheadByte == -1
            if (encFilled < GCM_TAG_BYTES) {
                throw IOException("Truncated encrypted vault chunk at index $chunkIndex.")
            }

            val nonce = incrementNonce12(baseNonce, chunkIndex)
            val aad = buildChunkAad(FORMAT_VERSION_V2, header.category, chunkIndex, isFinal)
            cipher.init(Cipher.DECRYPT_MODE, dek, GCMParameterSpec(GCM_TAG_BITS, nonce))
            cipher.updateAAD(aad)
            currentPlain = cipher.doFinal(encBuf, 0, encFilled)
            plainPos = 0
            plainLen = currentPlain.size
            chunkIndex++
            if (isFinal) {
                eofReached = true
            }
            return plainLen > 0
        }

        override fun close() {
            source.close()
        }
    }

    private fun readExact(stream: InputStream, dest: ByteArray): Boolean {
        var offset = 0
        while (offset < dest.size) {
            val read = stream.read(dest, offset, dest.size - offset)
            if (read == -1) return false
            offset += read
        }
        return true
    }

    companion object {
        const val ENCRYPTED_VAULT_EXT = ".bhlock"
        private const val KEY_PREFS_NAME = "blackhole_vault_keystore_prefs"
        private const val KEY_WRAPPED_DEK_CT = "KEY_WRAPPED_DEK_CT"
        private const val KEY_WRAPPED_DEK_IV = "KEY_WRAPPED_DEK_IV"
        private const val KEY_FALLBACK_DEK = "KEY_FALLBACK_DEK"
        private const val KEYSTORE_ALIAS = "blackhole_vault_master_wrap_key"
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val GCM_TRANSFORM = "AES/GCM/NoPadding"
        private const val CTR_TRANSFORM = "AES/CTR/NoPadding"
        private const val GCM_TAG_BITS = 128
        private const val GCM_TAG_BYTES = 16
        private const val GCM_IV_BYTES = 12
        private const val CHUNK_PLAIN_BYTES = 64 * 1024
        private const val AES_KEY_SIZE_BYTES = 32
        private const val AES_BLOCK_SIZE = 16
        private const val FIXED_PREFIX_BYTES = 32
        private const val FORMAT_VERSION_V1: Byte = 1
        private const val FORMAT_VERSION_V2: Byte = 2
        private val MAGIC_BYTES = byteArrayOf(0x42, 0x48, 0x4C, 0x4B) // "BHLK"

        internal fun buildChunkAad(
            version: Byte,
            category: VaultCategory,
            chunkIndex: Long,
            isFinal: Boolean,
        ): ByteArray {
            return ByteBuffer.allocate(15).order(ByteOrder.BIG_ENDIAN).apply {
                put(MAGIC_BYTES)
                put(version)
                put(category.ordinal.toByte())
                putLong(chunkIndex)
                put(if (isFinal) 1.toByte() else 0.toByte())
            }.array()
        }

        internal fun incrementNonce12(baseNonce: ByteArray, chunkIndex: Long): ByteArray {
            require(baseNonce.size == GCM_IV_BYTES)
            val result = baseNonce.copyOf()
            if (chunkIndex == 0L) return result
            var carry = chunkIndex
            for (i in GCM_IV_BYTES - 1 downTo 0) {
                if (carry == 0L) break
                val byteVal = result[i].toInt() and 0xFF
                val add = carry and 0xFFL
                val sum = byteVal.toLong() + add
                result[i] = (sum and 0xFFL).toByte()
                carry = (carry ushr 8) + (sum ushr 8)
            }
            return result
        }

        fun incrementCounterIv(baseIv: ByteArray, blockOffset: Long): ByteArray {
            require(baseIv.size == AES_BLOCK_SIZE)
            val result = baseIv.copyOf()
            if (blockOffset == 0L) return result
            var carry = blockOffset
            for (i in AES_BLOCK_SIZE - 1 downTo 0) {
                if (carry == 0L) break
                val byteVal = result[i].toInt() and 0xFF
                val add = carry and 0xFFL
                val sum = byteVal.toLong() + add
                result[i] = (sum and 0xFFL).toByte()
                carry = (carry ushr 8) + (sum ushr 8)
            }
            return result
        }
    }
}
