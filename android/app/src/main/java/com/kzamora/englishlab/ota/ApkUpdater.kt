package com.kzamora.englishlab.ota

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
import androidx.core.content.FileProvider
import com.kzamora.englishlab.BuildConfig
import com.kzamora.englishlab.core.RustBridge
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class ApkReleaseInfo(
    val tagName: String,
    val notes: String,
    val apkUrl: String,
    val apkFileName: String
)

sealed class ApkCheckResult {
    data object UpToDate : ApkCheckResult()
    data class UpdateAvailable(val release: ApkReleaseInfo) : ApkCheckResult()
    data class Failed(val message: String) : ApkCheckResult()
}

sealed class ApkDownloadResult {
    data class Ready(val file: File) : ApkDownloadResult()
    data class Failed(val message: String) : ApkDownloadResult()
}

/**
 * Consulta GitHub Releases, descarga la nueva APK con DownloadManager
 * y lanza el instalador nativo usando FileProvider.
 */
object ApkUpdater {
    const val RELEASES_API_URL = "https://api.github.com/repos/Kzamora951/EnglishLab/releases/latest"

    suspend fun checkLatestRelease(rustBridge: RustBridge?): ApkCheckResult =
        withContext(Dispatchers.IO) {
            try {
                val conn = (URL(RELEASES_API_URL).openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 10_000
                    readTimeout = 15_000
                    setRequestProperty("Accept", "application/vnd.github+json")
                }
                val body = try {
                    if (conn.responseCode !in 200..299) {
                        return@withContext ApkCheckResult.Failed(
                            "HTTP ${conn.responseCode} while checking GitHub Releases."
                        )
                    }
                    conn.inputStream.bufferedReader().use { it.readText() }
                } finally {
                    conn.disconnect()
                }

                val json = JSONObject(body)
                val tag = json.optString("tag_name", "")
                val notes = json.optString("body", "")
                val assets = json.optJSONArray("assets")

                var apkUrl: String? = null
                var apkName: String? = null
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk", ignoreCase = true)) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkName = name
                            break
                        }
                    }
                }

                if (tag.isBlank() || apkUrl.isNullOrBlank() || apkName.isNullOrBlank()) {
                    return@withContext ApkCheckResult.Failed("The release does not contain an APK file.")
                }

                val isNewer = rustBridge?.isAppUpdateAvailable(BuildConfig.VERSION_NAME, tag)
                    ?: (tag.removePrefix("v") != BuildConfig.VERSION_NAME)

                if (isNewer) {
                    ApkCheckResult.UpdateAvailable(
                        ApkReleaseInfo(
                            tagName = tag,
                            notes = notes,
                            apkUrl = apkUrl,
                            apkFileName = apkName
                        )
                    )
                } else {
                    ApkCheckResult.UpToDate
                }
            } catch (ex: Exception) {
                ApkCheckResult.Failed(ex.message ?: "Failed to check for APK updates.")
            }
        }

    fun enqueueApkDownload(context: Context, release: ApkReleaseInfo): Long {
        val downloadsDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val existingFile = downloadsDir?.let { File(it, release.apkFileName) }
        if (existingFile != null && existingFile.exists()) {
            existingFile.delete()
        }

        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(release.apkUrl))
            .setTitle("Dakota Update ${release.tagName}")
            .setDescription("Downloading APK package...")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(
                context,
                Environment.DIRECTORY_DOWNLOADS,
                release.apkFileName
            )
            .setMimeType("application/vnd.android.package-archive")

        return manager.enqueue(request)
    }

    fun resolveCompletedDownload(context: Context, downloadId: Long): ApkDownloadResult {
        val manager = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val query = DownloadManager.Query().setFilterById(downloadId)
        manager.query(query)?.use { cursor ->
            if (!cursor.moveToFirst()) {
                return ApkDownloadResult.Failed("Download entry was not found.")
            }
            val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
            if (status != DownloadManager.STATUS_SUCCESSFUL) {
                val reason = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_REASON))
                return ApkDownloadResult.Failed("Download failed (code $reason).")
            }
            val localUriString = cursor.getString(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_LOCAL_URI))
                ?: return ApkDownloadResult.Failed("Downloaded file URI is missing.")
            val path = Uri.parse(localUriString).path
                ?: return ApkDownloadResult.Failed("Could not resolve downloaded APK path.")
            val file = File(path)
            return if (file.exists()) {
                ApkDownloadResult.Ready(file)
            } else {
                ApkDownloadResult.Failed("Downloaded APK file does not exist.")
            }
        }
        return ApkDownloadResult.Failed("Could not query DownloadManager.")
    }

    fun canInstallPackages(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.O || context.packageManager.canRequestPackageInstalls()

    fun openUnknownAppSourcesSettings(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val intent = Intent(
            Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
            Uri.parse("package:${context.packageName}")
        ).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    fun launchInstaller(context: Context, apkFile: File): Boolean {
        if (!canInstallPackages(context)) {
            openUnknownAppSourcesSettings(context)
            return false
        }
        val authority = "${context.packageName}.fileprovider"
        val contentUri = FileProvider.getUriForFile(context, authority, apkFile)
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(contentUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
        return true
    }
}
