package com.fellowship.app.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.fellowship.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class UpdateInfo(
    val releaseName: String,
    val buildNumber: Int,
    val publishedAt: String,
    val downloadUrl: String,
    val isNewer: Boolean
)

/**
 * WatchHub-style auto-updater wired to GitHub pre-release tag `phone-latest`.
 * Compares the GitHub Actions Build #N and re-checks on every app resume.
 */
object AutoUpdater {
    private const val PREFS = "fellowship_updater"
    private const val KEY_LAST_STAMP = "last_installed_stamp"
    private const val KEY_LAST_BUILD = "last_installed_build"

    private fun parseBuildNumber(name: String): Int {
        val m = Regex("Build #(\\d+)").find(name)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    suspend fun checkForUpdate(context: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val apiUrl = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/tags/${BuildConfig.UPDATE_TAG}"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 6000
                readTimeout = 6000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode != 200) return@withContext null

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val name = json.optString("name", BuildConfig.UPDATE_TAG)
            val publishedAt = json.optString("published_at", "")
            val assets = json.optJSONArray("assets") ?: return@withContext null

            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val assetName = asset.optString("name", "")
                if (assetName.endsWith(".apk")) {
                    apkUrl = asset.optString("browser_download_url")
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return@withContext null

            val buildNum = parseBuildNumber(name)
            val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            val seenBuild = prefs.getInt(KEY_LAST_BUILD, 0)
            val seenStamp = prefs.getString(KEY_LAST_STAMP, "") ?: ""

            val isNewer = when {
                buildNum > 0 && seenBuild > 0 -> buildNum > seenBuild
                publishedAt.isNotBlank() -> publishedAt != seenStamp
                else -> false
            }

            UpdateInfo(
                releaseName = name,
                buildNumber = buildNum,
                publishedAt = publishedAt,
                downloadUrl = apkUrl,
                isNewer = isNewer
            )
        } catch (_: Exception) {
            null
        }
    }

    fun downloadAndPromptInstall(context: Context, info: UpdateInfo): Long {
        val fileName = "fellowship-update.apk"
        val destDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val outFile = File(destDir, fileName)
        if (outFile.exists()) outFile.delete()

        val request = DownloadManager.Request(Uri.parse(info.downloadUrl))
            .setTitle("Fellowship Update")
            .setDescription(info.releaseName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        return dm.enqueue(request)
    }

    fun markUpdatePrompted(context: Context, info: UpdateInfo) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_STAMP, info.publishedAt)
            .putInt(KEY_LAST_BUILD, info.buildNumber)
            .apply()
    }

    fun launchInstallerIfPresent(context: Context) {
        val apkFile = File(
            context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
            "fellowship-update.apk"
        )
        if (!apkFile.exists()) return
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        val intent = Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(uri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }
}
