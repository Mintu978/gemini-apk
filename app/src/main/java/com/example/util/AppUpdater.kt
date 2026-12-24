package com.example.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.core.net.toUri
import com.example.BuildConfig
import com.example.data.model.AppUpdateInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.longOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed class UpdateCheckResult {
    data class UpdateAvailable(val info: AppUpdateInfo) : UpdateCheckResult()
    data class UpToDate(val currentVersion: String, val latestTag: String?) : UpdateCheckResult()
    data class Error(val message: String) : UpdateCheckResult()
}

sealed class InstallLaunchResult {
    data object Launched : InstallLaunchResult()
    data object NeedsInstallPermission : InstallLaunchResult()
    data class Error(val message: String) : InstallLaunchResult()
}

object AppUpdater {
    private val REPO_REGEX = Regex("^[A-Za-z0-9._-]+/[A-Za-z0-9._-]+$")
    private val V_PATCH_CODE_REGEX = Regex("^v?1\\.0\\.(\\d+)$", RegexOption.IGNORE_CASE)
    private val COMMIT_SHA_REGEX = Regex("Commit:\\s*`?([0-9a-fA-F]{7,40})`?")
    private val json = Json { ignoreUnknownKeys = true }

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .callTimeout(180, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    fun normalizeRepoSlug(raw: String): String {
        val cleaned = raw.trim()
            .removePrefix("https://github.com/")
            .removePrefix("http://github.com/")
            .removePrefix("github.com/")
            .removeSuffix(".git")
            .trim('/')
        return cleaned
    }

    fun isValidRepoSlug(raw: String): Boolean = REPO_REGEX.matches(normalizeRepoSlug(raw))

    suspend fun checkForUpdates(rawRepo: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val slug = normalizeRepoSlug(rawRepo)
        if (!REPO_REGEX.matches(slug)) {
            return@withContext UpdateCheckResult.Error(
                "Enter a valid GitHub repository in owner/repo format."
            )
        }

        val apiUrl = "https://api.github.com/repos/$slug/releases/latest"
        val request = Request.Builder()
            .url(apiUrl)
            .header("Accept", "application/vnd.github+json")
            .header("User-Agent", "GeminiLiteAndroid/${BuildConfig.VERSION_NAME}")
            .build()

        runCatching {
            client.newCall(request).execute().use { response ->
                when {
                    response.code == 404 -> {
                        return@withContext UpdateCheckResult.UpToDate(
                            currentVersion = BuildConfig.VERSION_NAME,
                            latestTag = null
                        )
                    }
                    response.code == 403 -> {
                        error("GitHub API rate limit reached. Try again later.")
                    }
                    !response.isSuccessful -> {
                        error("GitHub returned HTTP ${response.code}.")
                    }
                }

                val body = response.body?.string().orEmpty()
                if (body.isBlank()) error("Empty response from GitHub Releases API.")
                val obj = json.parseToJsonElement(body).jsonObject
                val tagName = obj["tag_name"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val releaseTitle = obj["name"]?.jsonPrimitive?.contentOrNull.orEmpty().ifBlank { tagName }
                val releaseBody = obj["body"]?.jsonPrimitive?.contentOrNull.orEmpty().trim()
                val htmlUrl = obj["html_url"]?.jsonPrimitive?.contentOrNull.orEmpty()
                val assets = obj["assets"]?.jsonArray.orEmpty()

                val apkAsset = assets
                    .mapNotNull { runCatching { it.jsonObject }.getOrNull() }
                    .firstOrNull { asset ->
                        val name = asset["name"]?.jsonPrimitive?.contentOrNull.orEmpty()
                        name.endsWith(".apk", ignoreCase = true)
                    }

                val downloadUrl = apkAsset?.get("browser_download_url")?.jsonPrimitive?.contentOrNull.orEmpty()
                val apkName = apkAsset?.get("name")?.jsonPrimitive?.contentOrNull ?: "gemini-lite-update.apk"
                val apkSize = apkAsset?.get("size")?.jsonPrimitive?.longOrNull ?: 0L

                if (tagName.isBlank()) {
                    return@withContext UpdateCheckResult.UpToDate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        latestTag = null
                    )
                }

                if (downloadUrl.isBlank() || !downloadUrl.startsWith("https://")) {
                    return@withContext UpdateCheckResult.Error(
                        "Latest release ($tagName) has no APK asset attached yet."
                    )
                }

                val remoteCommit = COMMIT_SHA_REGEX.find(releaseBody)?.groupValues?.getOrNull(1)?.take(7)
                val isNewer = isRemoteNewer(
                    remoteTag = tagName,
                    currentVersionCode = BuildConfig.VERSION_CODE,
                    currentVersionName = BuildConfig.VERSION_NAME
                )

                if (isNewer) {
                    UpdateCheckResult.UpdateAvailable(
                        AppUpdateInfo(
                            tagName = tagName,
                            title = releaseTitle,
                            releaseNotes = releaseBody,
                            commitSha = remoteCommit,
                            apkName = apkName,
                            apkSizeBytes = apkSize,
                            downloadUrl = downloadUrl,
                            htmlUrl = htmlUrl
                        )
                    )
                } else {
                    UpdateCheckResult.UpToDate(
                        currentVersion = BuildConfig.VERSION_NAME,
                        latestTag = tagName
                    )
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.localizedMessage ?: "Couldn't check GitHub Releases.")
        }
    }

    suspend fun downloadApk(
        context: Context,
        info: AppUpdateInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!info.downloadUrl.startsWith("https://")) {
                error("Refusing to download APK over insecure connection.")
            }

            val updatesDir = File(context.filesDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

            val dest = File(updatesDir, "gemini-lite-update.apk")
            val request = Request.Builder()
                .url(info.downloadUrl)
                .header("User-Agent", "GeminiLiteAndroid/${BuildConfig.VERSION_NAME}")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Download failed (HTTP ${response.code}).")
                }
                val body = response.body ?: error("Empty download response from GitHub.")
                val totalBytes = body.contentLength().takeIf { it > 0L } ?: info.apkSizeBytes
                var downloaded = 0L

                body.byteStream().use { input ->
                    FileOutputStream(dest).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = input.read(buffer)
                            if (read <= 0) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (totalBytes > 0L) {
                                onProgress((downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f))
                            }
                        }
                    }
                }
            }

            if (!dest.exists() || dest.length() == 0L) {
                error("Downloaded APK file is empty.")
            }
            onProgress(1f)
            dest
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openInstallPermissionSettings(context: Context): Result<Unit> = runCatching {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                "package:${context.packageName}".toUri()
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkPath: String): InstallLaunchResult {
        if (!canInstallPackages(context)) {
            return InstallLaunchResult.NeedsInstallPermission
        }
        return runCatching {
            val file = File(apkPath)
            if (!file.exists() || file.length() == 0L) {
                return InstallLaunchResult.Error("Update APK file not found. Please download it again.")
            }
            val apkUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                file
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            InstallLaunchResult.Launched
        }.getOrElse { err ->
            InstallLaunchResult.Error(err.localizedMessage ?: "Couldn't open package installer.")
        }
    }

    internal fun isRemoteNewer(
        remoteTag: String,
        currentVersionCode: Int,
        currentVersionName: String
    ): Boolean {
        val ciPatchCode = V_PATCH_CODE_REGEX.find(remoteTag.trim())?.groupValues?.getOrNull(1)?.toIntOrNull()
        if (ciPatchCode != null && currentVersionCode > 0) {
            return ciPatchCode > currentVersionCode
        }

        val remoteParts = parseSemverParts(remoteTag)
        val localParts = parseSemverParts(currentVersionName)
        if (remoteParts != null && localParts != null) {
            val maxLen = maxOf(remoteParts.size, localParts.size)
            for (i in 0 until maxLen) {
                val r = remoteParts.getOrElse(i) { 0 }
                val l = localParts.getOrElse(i) { 0 }
                if (r != l) return r > l
            }
            return false
        }

        return remoteTag.removePrefix("v").removePrefix("V") != currentVersionName.removePrefix("v").removePrefix("V")
    }

    private fun parseSemverParts(raw: String): List<Int>? {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-')
        val parts = cleaned.split('.')
        if (parts.isEmpty()) return null
        val ints = parts.map { it.toIntOrNull() ?: return null }
        return ints
    }
}
