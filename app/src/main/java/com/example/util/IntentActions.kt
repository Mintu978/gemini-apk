package com.example.util

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.AlarmClock
import androidx.core.net.toUri
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetAddress
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit

object IntentActions {
    private const val MAX_FETCH_CHARS = 8_000
    private val HTML_TAG_REGEX = Regex("<(script|style)[^>]*>[\\s\\S]*?</\\1>|<[^>]+>", RegexOption.IGNORE_CASE)
    private val WHITESPACE_REGEX = Regex("\\s+")

    private val httpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(8, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(12, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun setAlarm(context: Context, hour: Int, minute: Int, label: String): Result<String> {
        val safeHour = hour.coerceIn(0, 23)
        val safeMinute = minute.coerceIn(0, 59)
        val intent = Intent(AlarmClock.ACTION_SET_ALARM).apply {
            putExtra(AlarmClock.EXTRA_HOUR, safeHour)
            putExtra(AlarmClock.EXTRA_MINUTES, safeMinute)
            putExtra(AlarmClock.EXTRA_MESSAGE, label.ifBlank { "Gemini reminder" })
            putExtra(AlarmClock.EXTRA_SKIP_UI, false)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafe(context, intent) {
            val formatted = String.format(Locale.US, "%02d:%02d", safeHour, safeMinute)
            "Opened Clock to set alarm for $formatted (${label.ifBlank { "Gemini reminder" }})."
        }
    }

    fun openDialer(context: Context, phoneNumber: String): Result<String> {
        val sanitized = phoneNumber.filter { it.isDigit() || it in "+*#-" }
        if (sanitized.isBlank()) {
            return Result.failure(IllegalArgumentException("Phone number is empty or invalid."))
        }
        val intent = Intent(Intent.ACTION_DIAL, "tel:$sanitized".toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafe(context, intent) { "Opened dialer for $sanitized." }
    }

    fun openUrl(context: Context, rawUrl: String): Result<String> {
        val normalized = normalizePublicUrl(rawUrl)
            ?: return Result.failure(IllegalArgumentException("Only valid http:// or https:// URLs are supported."))
        val intent = Intent(Intent.ACTION_VIEW, normalized.toUri()).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafe(context, intent) { "Opened $normalized in browser." }
    }

    fun shareText(context: Context, text: String, subject: String? = null): Result<String> {
        if (text.isBlank()) {
            return Result.failure(IllegalArgumentException("Nothing to share."))
        }
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
            if (!subject.isNullOrBlank()) {
                putExtra(Intent.EXTRA_SUBJECT, subject)
            }
        }
        val chooser = Intent.createChooser(sendIntent, subject ?: "Share via").apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        return launchSafe(context, chooser) { "Opened share sheet." }
    }

    suspend fun fetchUrlText(rawUrl: String): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val normalized = normalizePublicUrl(rawUrl)
                ?: error("Only public http:// or https:// URLs are allowed.")
            val uri = URI(normalized)
            val host = uri.host ?: error("URL host is missing.")
            val addresses = InetAddress.getAllByName(host)
            if (addresses.any { it.isLoopbackAddress || it.isSiteLocalAddress || it.isLinkLocalAddress || it.isAnyLocalAddress }) {
                error("Private or local network URLs are blocked for safety.")
            }

            val request = Request.Builder()
                .url(normalized)
                .header("User-Agent", "GeminiLiteAndroid/1.0")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("HTTP ${response.code}: ${response.message}")
                }
                val contentType = response.header("Content-Type").orEmpty().lowercase()
                if (contentType.isNotBlank() &&
                    !contentType.contains("text") &&
                    !contentType.contains("json") &&
                    !contentType.contains("xml")
                ) {
                    error("Unsupported content type: $contentType")
                }
                val rawBody = response.body?.string().orEmpty()
                val cleaned = if (contentType.contains("html")) {
                    rawBody.replace(HTML_TAG_REGEX, " ")
                        .replace("&nbsp;", " ")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace("&quot;", "\"")
                        .replace("&#39;", "'")
                        .replace(WHITESPACE_REGEX, " ")
                        .trim()
                } else {
                    rawBody.trim()
                }
                if (cleaned.length > MAX_FETCH_CHARS) {
                    cleaned.take(MAX_FETCH_CHARS) + "\n…[truncated]"
                } else {
                    cleaned
                }
            }
        }
    }

    fun normalizePublicUrl(rawUrl: String): String? {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return null
        val withScheme = if (trimmed.startsWith("http://", true) || trimmed.startsWith("https://", true)) {
            trimmed
        } else if (!trimmed.contains("://") && trimmed.contains(".")) {
            "https://$trimmed"
        } else {
            return null
        }
        return runCatching {
            val parsed = URI(withScheme)
            val scheme = parsed.scheme?.lowercase()
            if (scheme == "http" || scheme == "https") withScheme else null
        }.getOrNull()
    }

    private fun launchSafe(
        context: Context,
        intent: Intent,
        successMessage: () -> String
    ): Result<String> {
        return try {
            context.startActivity(intent)
            Result.success(successMessage())
        } catch (_: ActivityNotFoundException) {
            Result.failure(IllegalStateException("No app on this device can handle that action."))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
