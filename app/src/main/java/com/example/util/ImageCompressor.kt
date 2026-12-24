package com.example.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class CompressedImageResult(
    val filePath: String,
    val displayName: String,
    val sizeBytes: Long,
    val width: Int,
    val height: Int
)

data class TextFileAttachmentResult(
    val displayName: String,
    val content: String,
    val sizeBytes: Long,
    val truncated: Boolean
)

object ImageCompressor {
    const val MAX_DIMENSION_PX = 1024
    private const val JPEG_QUALITY = 80
    private const val MAX_TEXT_FILE_BYTES = 64 * 1024

    suspend fun compressUriToCache(
        context: Context,
        uri: Uri
    ): Result<CompressedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(context, uri) ?: "image.jpg"

            val boundsOptions = BitmapFactory.Options().apply {
                inJustDecodeBounds = true
            }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOptions)
            } ?: error("Unable to open image stream.")

            val srcW = boundsOptions.outWidth
            val srcH = boundsOptions.outHeight
            if (srcW <= 0 || srcH <= 0) error("Invalid image file.")

            val sampleSize = calculateInSampleSize(srcW, srcH, MAX_DIMENSION_PX)
            val decodeOptions = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val decoded = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOptions)
            } ?: error("Failed to decode image.")

            val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION_PX)
            if (scaled !== decoded) {
                decoded.recycle()
            }

            try {
                writeBitmapToAttachments(context, scaled, displayName)
            } finally {
                scaled.recycle()
            }
        }
    }

    suspend fun saveBitmapToCache(
        context: Context,
        bitmap: Bitmap,
        displayName: String = "camera_${System.currentTimeMillis()}.jpg"
    ): Result<CompressedImageResult> = withContext(Dispatchers.IO) {
        runCatching {
            val scaled = scaleDownIfNeeded(bitmap, MAX_DIMENSION_PX)
            try {
                writeBitmapToAttachments(context, scaled, displayName)
            } finally {
                if (scaled !== bitmap) {
                    scaled.recycle()
                }
            }
        }
    }

    suspend fun loadBitmapForAi(filePath: String): Bitmap? = withContext(Dispatchers.IO) {
        val file = File(filePath)
        if (!file.exists()) return@withContext null
        val options = BitmapFactory.Options().apply {
            inPreferredConfig = Bitmap.Config.ARGB_8888
        }
        val decoded = BitmapFactory.decodeFile(file.absolutePath, options) ?: return@withContext null
        val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION_PX)
        if (scaled !== decoded) {
            decoded.recycle()
        }
        scaled
    }

    suspend fun readTextFile(
        context: Context,
        uri: Uri
    ): Result<TextFileAttachmentResult> = withContext(Dispatchers.IO) {
        runCatching {
            val displayName = resolveDisplayName(context, uri) ?: "document.txt"
            val bytes = context.contentResolver.openInputStream(uri)?.use { input ->
                val buffer = ByteArray(MAX_TEXT_FILE_BYTES + 1)
                var total = 0
                while (total < buffer.size) {
                    val read = input.read(buffer, total, buffer.size - total)
                    if (read <= 0) break
                    total += read
                }
                buffer.copyOf(total)
            } ?: error("Unable to read text file.")

            val truncated = bytes.size > MAX_TEXT_FILE_BYTES
            val safeBytes = if (truncated) bytes.copyOf(MAX_TEXT_FILE_BYTES) else bytes
            val text = safeBytes.toString(Charsets.UTF_8)
            TextFileAttachmentResult(
                displayName = displayName,
                content = text,
                sizeBytes = safeBytes.size.toLong(),
                truncated = truncated
            )
        }
    }

    fun deleteAttachmentFile(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        runCatching { File(filePath).delete() }
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun writeBitmapToAttachments(
        context: Context,
        bitmap: Bitmap,
        displayName: String
    ): CompressedImageResult {
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val file = File(dir, "img_${UUID.randomUUID()}.jpg")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, out)
        }
        return CompressedImageResult(
            filePath = file.absolutePath,
            displayName = displayName,
            sizeBytes = file.length(),
            width = bitmap.width,
            height = bitmap.height
        )
    }

    private fun calculateInSampleSize(srcW: Int, srcH: Int, maxDim: Int): Int {
        var sample = 1
        while (max(srcW / sample, srcH / sample) > maxDim * 2) {
            sample *= 2
        }
        return sample
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDim: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDim) return bitmap
        val ratio = maxDim.toFloat() / maxSide.toFloat()
        val newW = (bitmap.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (bitmap.height * ratio).roundToInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, newW, newH, true)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
        }.getOrNull()
    }
}
