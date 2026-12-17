package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream

/**
 * Persists custom album cover images inside app-private storage so Gallery hero banners
 * render reliably offline without holding ephemeral Photo Picker URI grants.
 */
object CoverImageStorage {

    private const val COVERS_DIR_NAME = "album_covers"
    private const val MAX_COVER_DIMENSION_PX = 1440

    suspend fun saveCoverFromUri(
        context: Context,
        sourceUri: Uri,
        prefix: String,
        previousPath: String?,
    ): String? = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        val bitmap = decodeScaledBitmap(appContext, sourceUri) ?: return@withContext null
        try {
            val coversDir = File(appContext.filesDir, COVERS_DIR_NAME).apply { mkdirs() }
            val outFile = File(coversDir, "${prefix}_${System.currentTimeMillis()}.jpg")
            FileOutputStream(outFile).use { fos ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 90, fos)
            }
            deleteCoverIfOwned(appContext, previousPath)
            outFile.absolutePath
        } catch (_: Throwable) {
            null
        } finally {
            bitmap.recycle()
        }
    }

    suspend fun deleteCoverFile(context: Context, path: String?) = withContext(Dispatchers.IO) {
        deleteCoverIfOwned(context.applicationContext, path)
    }

    suspend fun loadCoverBitmap(path: String?): Bitmap? = withContext(Dispatchers.IO) {
        val clean = path?.takeIf { it.isNotBlank() } ?: return@withContext null
        val file = File(clean)
        if (!file.exists() || !file.isFile) return@withContext null
        runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (longest / sampleSize > MAX_COVER_DIMENSION_PX && sampleSize < 16) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeFile(file.absolutePath, opts)
        }.getOrNull()
    }

    private fun deleteCoverIfOwned(appContext: Context, path: String?) {
        val clean = path?.takeIf { it.isNotBlank() } ?: return
        val coversDir = File(appContext.filesDir, COVERS_DIR_NAME)
        val target = File(clean)
        runCatching {
            if (target.exists() && target.parentFile?.canonicalPath == coversDir.canonicalPath) {
                target.delete()
            }
        }
    }

    private fun decodeScaledBitmap(context: Context, uri: Uri): Bitmap? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val decoded = runCatching {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val maxDim = maxOf(info.size.width, info.size.height).coerceAtLeast(1)
                    if (maxDim > MAX_COVER_DIMENSION_PX) {
                        val scale = MAX_COVER_DIMENSION_PX.toFloat() / maxDim.toFloat()
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
            if (decoded != null) return decoded
        }

        val streamDecoded = runCatching {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, bounds)
            }
            val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
            var sampleSize = 1
            while (longest / sampleSize > MAX_COVER_DIMENSION_PX && sampleSize < 16) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, opts)
            }
        }.getOrNull()
        if (streamDecoded != null) return streamDecoded

        return runCatching {
            context.contentResolver.openFileDescriptor(uri, "r")?.use { pfd ->
                val fd = pfd.fileDescriptor ?: return@use null
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                BitmapFactory.decodeFileDescriptor(fd, null, bounds)
                val longest = maxOf(bounds.outWidth, bounds.outHeight).coerceAtLeast(1)
                var sampleSize = 1
                while (longest / sampleSize > MAX_COVER_DIMENSION_PX && sampleSize < 16) {
                    sampleSize *= 2
                }
                val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
                BitmapFactory.decodeFileDescriptor(fd, null, opts)
            }
        }.getOrNull()
    }
}
