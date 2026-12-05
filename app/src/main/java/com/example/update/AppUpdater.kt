package com.example.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import com.example.BuildConfig
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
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

object AppUpdater {
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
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

    fun startApkDownload(context: Context, info: UpdateCheckResult.UpdateAvailable): Boolean {
        return runCatching {
            val uri = Uri.parse(info.apkUrl)
            if (info.isDirectApk) {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
                if (dm != null) {
                    val fileName = "Scribbles-v${info.versionName.replace(Regex("[^a-zA-Z0-9._-]"), "_")}.apk"
                    val request = DownloadManager.Request(uri).apply {
                        setTitle("Scribbles v${info.versionName}")
                        setDescription("Downloading updated Scribbles APK...")
                        setMimeType("application/vnd.android.package-archive")
                        setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                        setAllowedOverMetered(true)
                        setAllowedOverRoaming(true)
                    }
                    dm.enqueue(request)
                    return true
                }
            }
            val viewIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(viewIntent)
            true
        }.getOrDefault(false)
    }
}
