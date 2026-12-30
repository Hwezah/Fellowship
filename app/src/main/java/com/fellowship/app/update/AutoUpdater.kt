package com.fellowship.app.update

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.FileProvider
import com.fellowship.app.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

data class UpdateInfo(
    val releaseName: String,
    val buildNumber: Int,
    val publishedAt: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val isNewer: Boolean
)

/**
 * WatchHub-style background auto-updater wired to GitHub pre-release tag `phone-latest`.
 * Compares GitHub Actions Build #N & published timestamp against the installed APK,
 * silently downloads the update in the background, and surfaces a sleek "Install" strip.
 */
object AutoUpdater {
    private const val PREFS = "fellowship_updater"
    private const val KEY_LAST_STAMP = "last_installed_stamp"
    private const val KEY_LAST_BUILD = "last_installed_build"
    private const val UPDATE_FILE_NAME = "fellowship-update.apk"

    private val _isDownloading = MutableStateFlow(false)
    val isDownloading: StateFlow<Boolean> = _isDownloading.asStateFlow()

    private val _isReadyToInstall = MutableStateFlow(false)
    val isReadyToInstall: StateFlow<Boolean> = _isReadyToInstall.asStateFlow()

    private val _downloadProgress = MutableStateFlow(0f)
    val downloadProgress: StateFlow<Float> = _downloadProgress.asStateFlow()

    private var activeDownloadId: Long = -1L
    private var activeBuildNumber: Int = 0

    private fun parseBuildNumber(name: String): Int {
        val m = Regex("Build #(\\d+)").find(name)
        return m?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
    }

    private fun parseIsoEpochMs(iso: String): Long = runCatching {
        val fmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        fmt.parse(iso)?.time ?: 0L
    }.getOrDefault(0L)

    private fun installedApkTimeMs(context: Context): Long = runCatching {
        context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime
    }.getOrDefault(0L)

    private fun downloadsDir(context: Context): File? =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)

    private fun updateFile(context: Context, buildNumber: Int = activeBuildNumber): File =
        File(downloadsDir(context), if (buildNumber > 0) "fellowship-update-b$buildNumber.apk" else UPDATE_FILE_NAME)

    private fun cleanOldApks(context: Context, keepBuild: Int) {
        val keepName = if (keepBuild > 0) "fellowship-update-b$keepBuild.apk" else null
        downloadsDir(context)?.listFiles()?.forEach { f ->
            if (f.name.startsWith("fellowship-update") && f.name.endsWith(".apk") && f.name != keepName) {
                runCatching { f.delete() }
            }
        }
    }

    suspend fun checkForUpdate(context: Context): UpdateInfo? = withContext(Dispatchers.IO) {
        try {
            val apiUrl = "https://api.github.com/repos/${BuildConfig.GITHUB_REPO}/releases/tags/${BuildConfig.UPDATE_TAG}"
            val conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 7000
                readTimeout = 7000
                useCaches = false
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "FellowshipAndroid/1.0")
                setRequestProperty("Cache-Control", "no-cache")
            }
            if (conn.responseCode != 200) return@withContext null

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val json = JSONObject(body)
            val name = json.optString("name", BuildConfig.UPDATE_TAG)
            val publishedAt = json.optString("published_at", "")
            val assets = json.optJSONArray("assets") ?: return@withContext null

            var apkUrl: String? = null
            var sizeBytes = 0L
            for (i in 0 until assets.length()) {
                val asset = assets.getJSONObject(i)
                val assetName = asset.optString("name", "")
                if (assetName.endsWith(".apk")) {
                    apkUrl = asset.optString("browser_download_url")
                    sizeBytes = asset.optLong("size", 0L)
                    break
                }
            }
            if (apkUrl.isNullOrBlank()) return@withContext null

            val buildNum = parseBuildNumber(name)
            val pkgCode = runCatching {
                val pi = context.packageManager.getPackageInfo(context.packageName, 0)
                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) pi.longVersionCode.toInt()
                else @Suppress("DEPRECATION") pi.versionCode
            }.getOrDefault(BuildConfig.VERSION_CODE)
            val installedCode = maxOf(BuildConfig.VERSION_CODE, pkgCode)
            val isNewer = when {
                buildNum > 0 -> buildNum > installedCode
                else -> false
            }

            activeBuildNumber = buildNum
            cleanOldApks(context, keepBuild = if (isNewer) buildNum else -1)
            val cachedApk = updateFile(context, buildNum)
            if (isNewer && cachedApk.exists() && cachedApk.length() > 100_000L) {
                _isReadyToInstall.value = true
            } else {
                _isReadyToInstall.value = false
            }

            UpdateInfo(
                releaseName = name,
                buildNumber = buildNum,
                publishedAt = publishedAt,
                downloadUrl = apkUrl,
                sizeBytes = sizeBytes,
                isNewer = isNewer
            )
        } catch (_: Exception) {
            null
        }
    }

    fun downloadAndPromptInstall(context: Context, info: UpdateInfo): Long {
        if (_isDownloading.value) return -1L
        activeBuildNumber = info.buildNumber
        cleanOldApks(context, keepBuild = -1)
        val fileName = if (info.buildNumber > 0) "fellowship-update-b${info.buildNumber}.apk" else UPDATE_FILE_NAME
        val outFile = File(downloadsDir(context), fileName)
        if (outFile.exists()) outFile.delete()
        _isReadyToInstall.value = false
        _downloadProgress.value = 0f
        _isDownloading.value = true

        val request = DownloadManager.Request(Uri.parse(info.downloadUrl))
            .setTitle("Jehovah Ezer Update")
            .setDescription(info.releaseName)
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, fileName)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val id = dm.enqueue(request)
        activeDownloadId = id
        return id
    }

    fun pollDownloadProgress(context: Context): Boolean {
        val id = activeDownloadId
        if (id < 0L || !_isDownloading.value) return false
        return runCatching {
            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            dm.query(DownloadManager.Query().setFilterById(id)).use { cursor ->
                if (cursor != null && cursor.moveToFirst()) {
                    val status = cursor.getInt(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                    val downloaded = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                    val total = cursor.getLong(cursor.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                    if (total > 0L) {
                        _downloadProgress.value = (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f)
                    }
                    when (status) {
                        DownloadManager.STATUS_SUCCESSFUL -> {
                            _downloadProgress.value = 1f
                            false
                        }
                        DownloadManager.STATUS_FAILED -> {
                            _isDownloading.value = false
                            _downloadProgress.value = 0f
                            false
                        }
                        else -> true
                    }
                } else {
                    false
                }
            }
        }.getOrDefault(false)
    }

    fun onDownloadComplete(context: Context, info: UpdateInfo?) {
        _isDownloading.value = false
        _downloadProgress.value = 1f
        activeDownloadId = -1L
        val targetBuild = info?.buildNumber ?: activeBuildNumber
        if (updateFile(context, targetBuild).let { it.exists() && it.length() > 100_000L }) {
            _isReadyToInstall.value = true
            info?.let { markUpdatePrompted(context, it) }
            launchInstallerIfPresent(context)
        }
    }

    fun markUpdatePrompted(context: Context, info: UpdateInfo) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_LAST_STAMP, info.publishedAt)
            .putInt(KEY_LAST_BUILD, info.buildNumber)
            .apply()
    }

    fun launchInstallerIfPresent(context: Context) {
        val apkFile = updateFile(context, activeBuildNumber)
        if (!apkFile.exists()) return
        runCatching {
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
}
