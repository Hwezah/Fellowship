package com.fellowship.app.downloads

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import com.fellowship.app.model.MessageItem
import java.io.File

/**
 * Offline message download integration (inspired by WatchHub's download flow).
 * Uses Android's DownloadManager for real URLs and gracefully handles demo items offline.
 */
object DownloadHelper {
    private const val PREFS = "fellowship_downloads"
    private const val KEY_IDS = "downloaded_ids"

    fun getDownloadedIds(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_IDS, emptySet())
            ?.toSet() ?: emptySet()
    }

    fun downloadMessage(context: Context, item: MessageItem, onMarkedDownloaded: (String) -> Unit) {
        if (item.videoUrl.isNullOrBlank()) {
            // Demo placeholder: mark saved locally so the UI flow can be previewed cleanly
            markDownloaded(context, item.id)
            onMarkedDownloaded(item.id)
            Toast.makeText(
                context,
                "Saved \"${item.title}\" (demo offline queue)",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".mp4"
        val destDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val target = File(destDir, safeName)
        if (target.exists()) target.delete()

        val request = DownloadManager.Request(Uri.parse(item.videoUrl))
            .setTitle(item.title)
            .setDescription("Downloading from ${item.speaker}")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeName)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(request)

        markDownloaded(context, item.id)
        onMarkedDownloaded(item.id)
        Toast.makeText(context, "Downloading \"${item.title}\"…", Toast.LENGTH_SHORT).show()
    }

    private fun markDownloaded(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(id)
        prefs.edit().putStringSet(KEY_IDS, updated).apply()
    }
}
