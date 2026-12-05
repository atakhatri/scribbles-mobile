package com.example.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

sealed interface UpdateCheckResult {
    data object Idle : UpdateCheckResult
    data object Checking : UpdateCheckResult
    data class UpToDate(val currentVersionName: String) : UpdateCheckResult
    data class UpdateAvailable(
        val versionCode: Int,
        val versionName: String,
        val apkUrl: String,
        val releaseNotes: String,
        val isDirectApk: Boolean,
    ) : UpdateCheckResult
    data class Error(val message: String) : UpdateCheckResult
}

sealed interface ApkDownloadState {
    data object Idle : ApkDownloadState
    data class Downloading(
        val versionName: String,
        val progress: Float?,
        val downloadedBytes: Long,
        val totalBytes: Long,
    ) : ApkDownloadState
    data class ReadyToInstall(
        val versionName: String,
        val apkFile: File,
        val needsUnknownSourcesPermission: Boolean,
    ) : ApkDownloadState
    data class Failed(val message: String) : ApkDownloadState
}

object AppUpdater {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    fun checkForUpdateBlocking(): UpdateCheckResult {
        val url = BuildConfig.SCRIBBLES_UPDATE_URL.trim()
        if (url.isEmpty() || url == "LOCAL_NONE" || (!url.startsWith("https://") && !url.startsWith("http://"))) {
            return UpdateCheckResult.Error(
                "Update server URL is not configured yet. Follow the APK Updates Guide to set SCRIBBLES_UPDATE_URL."
            )
        }

        return runCatching {
            val request = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "ScribblesAndroid/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@use UpdateCheckResult.Error("Update check failed (HTTP ${response.code}).")
                }
                val body = response.body?.string()?.trim().orEmpty()
                if (body.isEmpty()) {
                    return@use UpdateCheckResult.Error("Update server returned an empty response.")
                }

                val json = JSONObject(body)
                if (json.has("tag_name") && json.has("assets")) {
                    parseGitHubRelease(json)
                } else {
                    parseCustomManifest(json)
                }
            }
        }.getOrElse { err ->
            UpdateCheckResult.Error(err.localizedMessage ?: "Could not reach update server.")
        }
    }

    private fun parseCustomManifest(json: JSONObject): UpdateCheckResult {
        val remoteCode = json.optInt("versionCode", 0)
        val remoteName = json.optString("versionName", "1.0").trim().ifEmpty { "1.0" }
        val apkUrl = json.optString("apkUrl", "").trim()
        val notes = json.optString("releaseNotes", "Bug fixes and gameplay improvements.").trim()

        if (apkUrl.isEmpty()) {
            return UpdateCheckResult.Error("Update manifest is missing 'apkUrl'.")
        }

        val isNewer = isNewerVersion(
            remoteCode = remoteCode,
            remoteName = remoteName,
            currentCode = BuildConfig.VERSION_CODE,
            currentName = BuildConfig.VERSION_NAME,
        )
        return if (isNewer) {
            UpdateCheckResult.UpdateAvailable(
                versionCode = remoteCode,
                versionName = remoteName,
                apkUrl = apkUrl,
                releaseNotes = notes,
                isDirectApk = apkUrl.contains(".apk", ignoreCase = true),
            )
        } else {
            UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
        }
    }

    private fun parseGitHubRelease(json: JSONObject): UpdateCheckResult {
        val rawTag = json.optString("tag_name", "").trim()
        val cleanVersion = rawTag.removePrefix("v").removePrefix("V").trim().ifEmpty { "1.0" }
        val bodyNotes = json.optString("body", "").trim()
            .ifEmpty { "Latest Scribbles release ($rawTag)." }

        val versionCodeMatch = Regex("""versionCode\s*:\s*(\d+)""", RegexOption.IGNORE_CASE)
            .find(bodyNotes)
        val remoteCode = versionCodeMatch?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

        val assets = json.optJSONArray("assets")
        var apkAssetUrl = ""
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val dl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                    apkAssetUrl = dl
                    break
                }
            }
        }
        val fallbackPageUrl = json.optString("html_url", "").trim()
        val finalUrl = apkAssetUrl.ifEmpty { fallbackPageUrl }
        if (finalUrl.isEmpty()) {
            return UpdateCheckResult.Error("No APK asset found in latest release.")
        }

        val isNewer = isNewerVersion(
            remoteCode = remoteCode,
            remoteName = cleanVersion,
            currentCode = BuildConfig.VERSION_CODE,
            currentName = BuildConfig.VERSION_NAME,
        )
        return if (isNewer) {
            UpdateCheckResult.UpdateAvailable(
                versionCode = remoteCode,
                versionName = cleanVersion,
                apkUrl = finalUrl,
                releaseNotes = bodyNotes.replace(Regex("""\[?versionCode\s*:\s*\d+]?""", RegexOption.IGNORE_CASE), "").trim(),
                isDirectApk = apkAssetUrl.isNotEmpty(),
            )
        } else {
            UpdateCheckResult.UpToDate(BuildConfig.VERSION_NAME)
        }
    }

    private fun isNewerVersion(
        remoteCode: Int,
        remoteName: String,
        currentCode: Int,
        currentName: String,
    ): Boolean {
        if (remoteCode > 0) return remoteCode > currentCode
        val rParts = remoteName.removePrefix("v").removePrefix("V")
            .split(".", "-", "+")
            .mapNotNull { it.toIntOrNull() }
        val cParts = currentName.removePrefix("v").removePrefix("V")
            .split(".", "-", "+")
            .mapNotNull { it.toIntOrNull() }
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        return false
    }

    fun canInstallPackages(context: Context): Boolean {
        return Build.VERSION.SDK_INT < Build.VERSION_CODES.O ||
            context.packageManager.canRequestPackageInstalls()
    }

    suspend fun downloadApkToCache(
        context: Context,
        info: UpdateCheckResult.UpdateAvailable,
        onProgress: (ApkDownloadState) -> Unit,
    ): ApkDownloadState = withContext(Dispatchers.IO) {
        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        updatesDir.listFiles()?.forEach { old -> runCatching { old.delete() } }

        val safeVer = info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
        val partFile = File(updatesDir, "Scribbles-v$safeVer.apk.part")
        val finalFile = File(updatesDir, "Scribbles-v$safeVer.apk")

        try {
            val request = Request.Builder()
                .url(info.apkUrl)
                .header("User-Agent", "ScribblesAndroid/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext ApkDownloadState.Failed("Download failed (HTTP ${response.code}).")
                }
                val body = response.body ?: return@withContext ApkDownloadState.Failed("Empty APK response.")
                val totalBytes = body.contentLength()
                var downloaded = 0L
                var lastEmitBytes = 0L
                val buffer = ByteArray(8192)

                onProgress(
                    ApkDownloadState.Downloading(
                        versionName = info.versionName,
                        progress = if (totalBytes > 0) 0f else null,
                        downloadedBytes = 0L,
                        totalBytes = totalBytes,
                    )
                )

                body.byteStream().use { input ->
                    FileOutputStream(partFile).use { output ->
                        while (true) {
                            coroutineContext.ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            downloaded += read
                            if (downloaded - lastEmitBytes >= 64 * 1024L || (totalBytes > 0 && downloaded == totalBytes)) {
                                lastEmitBytes = downloaded
                                val pct = if (totalBytes > 0) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else null
                                onProgress(
                                    ApkDownloadState.Downloading(
                                        versionName = info.versionName,
                                        progress = pct,
                                        downloadedBytes = downloaded,
                                        totalBytes = totalBytes,
                                    )
                                )
                            }
                        }
                        output.flush()
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!partFile.renameTo(finalFile)) {
                    partFile.copyTo(finalFile, overwrite = true)
                    partFile.delete()
                }

                val ready = ApkDownloadState.ReadyToInstall(
                    versionName = info.versionName,
                    apkFile = finalFile,
                    needsUnknownSourcesPermission = !canInstallPackages(context),
                )
                onProgress(ready)
                ready
            }
        } catch (ce: CancellationException) {
            runCatching { partFile.delete() }
            throw ce
        } catch (e: Exception) {
            runCatching { partFile.delete() }
            ApkDownloadState.Failed(e.localizedMessage ?: "Download failed.")
        }
    }

    fun launchApkInstall(context: Context, apkFile: File): Boolean {
        if (!apkFile.exists()) return false
        return runCatching {
            if (!canInstallPackages(context)) {
                val settingsIntent = Intent(
                    Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                    Uri.parse("package:${context.packageName}"),
                ).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(settingsIntent)
                return false
            }

            val contentUri = FileProvider.getUriForFile(
                context,
                "${BuildConfig.APPLICATION_ID}.fileprovider",
                apkFile,
            )
            val installIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(contentUri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(installIntent)
            true
        }.getOrDefault(false)
    }

    fun openReleasePage(context: Context, url: String): Boolean {
        return runCatching {
            val viewIntent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)
    }
}
