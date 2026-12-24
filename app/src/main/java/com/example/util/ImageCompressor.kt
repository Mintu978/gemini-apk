package com.example.util

import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import androidx.core.content.FileProvider
import androidx.core.graphics.scale
import com.example.data.model.AttachmentType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import java.util.UUID
import kotlin.math.max
import kotlin.math.roundToInt

data class PreparedAttachmentResult(
    val type: AttachmentType,
    val displayName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val filePath: String? = null,
    val textContent: String? = null,
    val warning: String? = null
)

object ImageCompressor {
    const val MAX_DIMENSION_PX = 1024
    const val MAX_INLINE_MEDIA_BYTES = 18L * 1024L * 1024L // Keep safely under 20MB inline server limit
    private const val JPEG_QUALITY = 80
    private const val MAX_TEXT_FILE_BYTES = 128 * 1024

    private val TEXT_EXTENSIONS = setOf(
        "txt", "md", "markdown", "json", "csv", "tsv", "xml", "yaml", "yml", "toml", "ini",
        "kt", "kts", "java", "py", "js", "ts", "tsx", "jsx", "html", "htm", "css", "scss",
        "sql", "sh", "bash", "c", "cpp", "h", "hpp", "rs", "go", "rb", "php", "swift", "log",
        "gradle", "properties", "env", "dockerfile"
    )

    suspend fun prepareAnyUri(
        context: Context,
        uri: Uri,
        onProgress: (Float) -> Unit = {}
    ): Result<PreparedAttachmentResult> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val displayName = resolveDisplayName(context, uri) ?: "file_${System.currentTimeMillis()}"
            val rawMime = resolver.getType(uri).orEmpty().ifBlank { guessMimeFromName(displayName) }
            val ext = displayName.substringAfterLast('.', "").lowercase()
            onProgress(0.15f)

            when {
                rawMime.startsWith("image/") -> {
                    val compressed = compressUriInternal(context, uri, displayName)
                    onProgress(1f)
                    PreparedAttachmentResult(
                        type = AttachmentType.IMAGE,
                        displayName = displayName,
                        mimeType = "image/jpeg",
                        sizeBytes = compressed.second,
                        filePath = compressed.first
                    )
                }

                rawMime.startsWith("text/") ||
                    rawMime in setOf("application/json", "application/xml", "application/javascript") ||
                    ext in TEXT_EXTENSIONS -> {
                    val (text, size, truncated) = readTextStream(context, uri)
                    onProgress(1f)
                    PreparedAttachmentResult(
                        type = AttachmentType.TEXT_FILE,
                        displayName = displayName,
                        mimeType = if (rawMime.isBlank() || rawMime == "application/octet-stream") "text/plain" else rawMime,
                        sizeBytes = size,
                        textContent = text,
                        warning = if (truncated) "First 128 KB read to save RAM" else null
                    )
                }

                else -> {
                    // Stream audio, video, PDF, or binary directly to app cache in 16KB chunks (never buffering whole file in RAM).
                    val (path, bytes) = streamUriToCache(context, uri, displayName) { pct ->
                        onProgress(0.2f + pct * 0.78f)
                    }
                    val warning = if (bytes > MAX_INLINE_MEDIA_BYTES) {
                        "Exceeds ~18 MB inline limit (${formatBytes(bytes)})"
                    } else {
                        null
                    }
                    onProgress(1f)
                    PreparedAttachmentResult(
                        type = AttachmentType.MEDIA_FILE,
                        displayName = displayName,
                        mimeType = rawMime.ifBlank { "application/octet-stream" },
                        sizeBytes = bytes,
                        filePath = path,
                        warning = warning
                    )
                }
            }
        }
    }

    suspend fun saveCameraBitmapToCache(
        context: Context,
        bitmap: Bitmap,
        displayName: String = "camera_${System.currentTimeMillis()}.jpg"
    ): Result<PreparedAttachmentResult> = withContext(Dispatchers.IO) {
        runCatching {
            val scaled = scaleDownIfNeeded(bitmap, MAX_DIMENSION_PX)
            try {
                val file = writeBitmapFile(context, "attachments", "img_${UUID.randomUUID()}.jpg", scaled)
                PreparedAttachmentResult(
                    type = AttachmentType.IMAGE,
                    displayName = displayName,
                    mimeType = "image/jpeg",
                    sizeBytes = file.length(),
                    filePath = file.absolutePath
                )
            } finally {
                if (scaled !== bitmap) scaled.recycle()
            }
        }
    }

    suspend fun saveGeneratedImage(
        context: Context,
        bitmap: Bitmap
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val file = writeBitmapFile(context, "generated", "gen_${UUID.randomUUID()}.png", bitmap, isPng = true)
            file.absolutePath
        }
    }

    suspend fun saveImageToGallery(
        context: Context,
        filePath: String,
        displayName: String = "Gemini_${System.currentTimeMillis()}.png"
    ): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val src = File(filePath)
            if (!src.exists()) error("Image file not found.")
            val mime = if (filePath.endsWith(".png", true)) "image/png" else "image/jpeg"
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
                put(MediaStore.Images.Media.MIME_TYPE, mime)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/GeminiLite")
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: error("Unable to create gallery entry.")
            resolver.openOutputStream(uri)?.use { out ->
                FileInputStream(src).use { input ->
                    input.copyTo(out, bufferSize = 16 * 1024)
                }
            } ?: error("Unable to write image to gallery.")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            "Saved to Pictures/GeminiLite"
        }
    }

    fun shareImageFile(context: Context, filePath: String): Result<String> {
        return runCatching {
            val file = File(filePath)
            if (!file.exists()) error("Image file not found.")
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val mime = if (filePath.endsWith(".png", true)) "image/png" else "image/jpeg"
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(intent, "Share image").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            "Opened share sheet."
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
        if (scaled !== decoded) decoded.recycle()
        scaled
    }

    suspend fun readBoundedMediaBytes(filePath: String): Result<ByteArray> = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(filePath)
            if (!file.exists()) error("Cached file expired or missing.")
            if (file.length() > MAX_INLINE_MEDIA_BYTES) {
                error("${file.name} (${formatBytes(file.length())}) exceeds the 18 MB inline transfer limit.")
            }
            file.readBytes()
        }
    }

    fun deleteAttachmentFile(filePath: String?) {
        if (filePath.isNullOrBlank()) return
        runCatching { File(filePath).delete() }
    }

    fun formatBytes(bytes: Long): String = when {
        bytes < 1024L -> "$bytes B"
        bytes < 1024L * 1024L -> "${(bytes / 1024L).coerceAtLeast(1L)} KB"
        else -> String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }

    fun isOnline(context: Context): Boolean {
        val cm = context.getSystemService(ConnectivityManager::class.java) ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    private fun compressUriInternal(
        context: Context,
        uri: Uri,
        displayName: String
    ): Pair<String, Long> {
        val resolver = context.contentResolver
        val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, boundsOptions)
        } ?: error("Unable to open $displayName.")

        val srcW = boundsOptions.outWidth
        val srcH = boundsOptions.outHeight
        if (srcW <= 0 || srcH <= 0) error("Invalid image file: $displayName")

        val decodeOptions = BitmapFactory.Options().apply {
            inSampleSize = calculateInSampleSize(srcW, srcH, MAX_DIMENSION_PX)
            inPreferredConfig = Bitmap.Config.RGB_565
        }
        val decoded = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOptions)
        } ?: error("Failed to decode $displayName.")

        val scaled = scaleDownIfNeeded(decoded, MAX_DIMENSION_PX)
        if (scaled !== decoded) decoded.recycle()

        return try {
            val file = writeBitmapFile(context, "attachments", "img_${UUID.randomUUID()}.jpg", scaled)
            file.absolutePath to file.length()
        } finally {
            scaled.recycle()
        }
    }

    private fun readTextStream(context: Context, uri: Uri): Triple<String, Long, Boolean> {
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
        return Triple(safeBytes.toString(Charsets.UTF_8), safeBytes.size.toLong(), truncated)
    }

    private fun streamUriToCache(
        context: Context,
        uri: Uri,
        displayName: String,
        onProgress: (Float) -> Unit
    ): Pair<String, Long> {
        val declaredSize = resolveFileSize(context, uri)
        val ext = displayName.substringAfterLast('.', "").take(8).lowercase()
        val dir = File(context.filesDir, "attachments").apply { mkdirs() }
        val fileName = if (ext.isNotBlank()) "med_${UUID.randomUUID()}.$ext" else "med_${UUID.randomUUID()}"
        val dest = File(dir, fileName)
        var copied = 0L

        context.contentResolver.openInputStream(uri)?.use { input ->
            FileOutputStream(dest).use { output ->
                val buffer = ByteArray(16 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    output.write(buffer, 0, read)
                    copied += read
                    if (declaredSize > 0) {
                        onProgress((copied.toFloat() / declaredSize.toFloat()).coerceIn(0f, 1f))
                    }
                    // Safety cap against filling device storage on accidental huge file selection
                    if (copied > 50L * 1024L * 1024L) {
                        break
                    }
                }
            }
        } ?: error("Unable to read $displayName.")

        return dest.absolutePath to copied
    }

    private fun writeBitmapFile(
        context: Context,
        folder: String,
        fileName: String,
        bitmap: Bitmap,
        isPng: Boolean = false
    ): File {
        val dir = File(context.filesDir, folder).apply { mkdirs() }
        val file = File(dir, fileName)
        FileOutputStream(file).use { out ->
            val format = if (isPng) Bitmap.CompressFormat.PNG else Bitmap.CompressFormat.JPEG
            val quality = if (isPng) 100 else JPEG_QUALITY
            bitmap.compress(format, quality, out)
        }
        return file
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
        return bitmap.scale(newW, newH)
    }

    private fun resolveDisplayName(context: Context, uri: Uri): String? =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getString(0) else null }
        }.getOrNull()

    private fun resolveFileSize(context: Context, uri: Uri): Long =
        runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)
                ?.use { cursor -> if (cursor.moveToFirst()) cursor.getLong(0) else 0L } ?: 0L
        }.getOrDefault(0L)

    private fun guessMimeFromName(name: String): String {
        return when (name.substringAfterLast('.', "").lowercase()) {
            "pdf" -> "application/pdf"
            "mp3" -> "audio/mpeg"
            "wav" -> "audio/wav"
            "m4a", "aac" -> "audio/mp4"
            "ogg" -> "audio/ogg"
            "mp4" -> "video/mp4"
            "webm" -> "video/webm"
            "jpg", "jpeg" -> "image/jpeg"
            "png" -> "image/png"
            "webp" -> "image/webp"
            "txt", "md", "log" -> "text/plain"
            "json" -> "application/json"
            "csv" -> "text/csv"
            else -> "application/octet-stream"
        }
    }
}
