package com.lumenchat.app.util

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.lumenchat.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

data class AppReleaseInfo(
    val tagName: String,
    val versionName: String,
    val releaseNotes: String,
    val apkFileName: String,
    val apkDownloadUrl: String,
    val apkSizeBytes: Long
)

object AppUpdateManager {

    private const val REPO_OWNER = "alanjameel"
    private const val REPO_NAME = "Lumen-AI"
    private const val LATEST_RELEASE_API =
        "https://api.github.com/repos/$REPO_OWNER/$REPO_NAME/releases/latest"
    private const val ALLOWED_DOWNLOAD_PREFIX =
        "https://github.com/$REPO_OWNER/$REPO_NAME/releases/download/"

    private const val CONNECT_TIMEOUT_MS = 12_000
    private const val READ_TIMEOUT_MS = 30_000

    /**
     * Checks GitHub Releases for a newer APK than the currently installed BuildConfig.VERSION_NAME.
     * Returns null when the app is already up to date or no published release exists yet.
     */
    suspend fun fetchAvailableUpdate(): Result<AppReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                useCaches = false
                connectTimeout = CONNECT_TIMEOUT_MS
                readTimeout = READ_TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
                setRequestProperty("User-Agent", "LumenChat-Android/${BuildConfig.VERSION_NAME}")
            }

            try {
                val code = conn.responseCode
                if (code == HttpURLConnection.HTTP_NOT_FOUND) {
                    return@runCatching null
                }
                if (code !in 200..299) {
                    error("Update server returned HTTP $code")
                }

                val body = conn.inputStream.bufferedReader().use { it.readText() }
                val json = JSONObject(body)
                if (json.optBoolean("draft", false)) {
                    return@runCatching null
                }

                val tagName = json.optString("tag_name").trim()
                if (tagName.isEmpty()) return@runCatching null
                val cleanVersion = tagName.removePrefix("v").removePrefix("V").trim()

                val assets = json.optJSONArray("assets") ?: return@runCatching null
                var apkUrl = ""
                var apkName = ""
                var apkSize = 0L

                for (i in 0 until assets.length()) {
                    val asset = assets.optJSONObject(i) ?: continue
                    val name = asset.optString("name")
                    val url = asset.optString("browser_download_url")
                    if (
                        name.endsWith(".apk", ignoreCase = true) &&
                        url.startsWith(ALLOWED_DOWNLOAD_PREFIX)
                    ) {
                        apkName = name
                        apkUrl = url
                        apkSize = asset.optLong("size", 0L)
                        break
                    }
                }

                if (apkUrl.isEmpty()) return@runCatching null

                if (!isNewerVersion(cleanVersion, BuildConfig.VERSION_NAME)) {
                    return@runCatching null
                }

                val rawNotes = json.optString("body").trim()
                AppReleaseInfo(
                    tagName = tagName,
                    versionName = cleanVersion,
                    releaseNotes = rawNotes.ifBlank { "Bug fixes and improvements." },
                    apkFileName = sanitizeFileName(apkName),
                    apkDownloadUrl = apkUrl,
                    apkSizeBytes = apkSize
                )
            } finally {
                conn.disconnect()
            }
        }
    }

    /**
     * Downloads the verified HTTPS APK into cache/updates/ and reports progress from 0f..1f.
     */
    suspend fun downloadApk(
        context: Context,
        release: AppReleaseInfo,
        onProgress: (Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            require(release.apkDownloadUrl.startsWith(ALLOWED_DOWNLOAD_PREFIX)) {
                "Invalid update download source."
            }

            val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
            updatesDir.listFiles()?.forEach { oldFile ->
                runCatching { oldFile.delete() }
            }

            val targetFile = File(updatesDir, release.apkFileName)
            var currentUrl = release.apkDownloadUrl
            var redirectCount = 0
            var conn: HttpURLConnection

            while (true) {
                conn = (URL(currentUrl).openConnection() as HttpURLConnection).apply {
                    instanceFollowRedirects = false
                    requestMethod = "GET"
                    connectTimeout = CONNECT_TIMEOUT_MS
                    readTimeout = READ_TIMEOUT_MS
                    setRequestProperty("User-Agent", "LumenChat-Android/${BuildConfig.VERSION_NAME}")
                }
                val code = conn.responseCode
                if (code in 300..399) {
                    val location = conn.getHeaderField("Location").orEmpty()
                    conn.disconnect()
                    if (location.isEmpty() || !location.startsWith("https://") || ++redirectCount > 5) {
                        error("Unable to follow update download redirect.")
                    }
                    currentUrl = location
                } else {
                    break
                }
            }

            try {
                if (conn.responseCode !in 200..299) {
                    error("Download failed (HTTP ${conn.responseCode}).")
                }

                val expectedBytes = conn.contentLengthLong.takeIf { it > 0L }
                    ?: release.apkSizeBytes.takeIf { it > 0L }
                    ?: -1L

                conn.inputStream.use { input ->
                    FileOutputStream(targetFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        var downloaded = 0L
                        var lastReported = -1
                        while (true) {
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (expectedBytes > 0L) {
                                val pct = ((downloaded * 100L) / expectedBytes).toInt().coerceIn(0, 100)
                                if (pct != lastReported) {
                                    lastReported = pct
                                    onProgress(pct / 100f)
                                }
                            }
                        }
                        output.flush()
                    }
                }

                onProgress(1f)
                if (!targetFile.exists() || targetFile.length() == 0L) {
                    error("Downloaded APK file is empty.")
                }
                targetFile
            } finally {
                conn.disconnect()
            }
        }
    }

    fun canInstallPackages(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun openUnknownSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val intent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            context.startActivity(intent)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val installIntent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(installIntent)
    }

    internal fun isNewerVersion(remote: String, local: String): Boolean {
        val remoteParts = remote.split(".").map { it.toIntOrNull() ?: 0 }
        val localParts = local.split(".").map { it.toIntOrNull() ?: 0 }
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r != l) return r > l
        }
        return false
    }

    private fun sanitizeFileName(raw: String): String {
        val safe = raw.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        return if (safe.endsWith(".apk", ignoreCase = true)) safe else "LumenChat-update.apk"
    }
}
