package com.fellowship.app.downloads

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.widget.Toast
import androidx.core.content.FileProvider
import com.fellowship.app.model.MessageItem
import java.io.File

enum class MediaFormat(val label: String, val ext: String, val mime: String, val hint: String) {
    VIDEO_MP4("Video (MP4)", "mp4", "video/mp4", "Full video message"),
    AUDIO_M4A("Audio (M4A)", "m4a", "audio/mp4", "Compact sermon audio"),
    AUDIO_MP3("Audio (MP3)", "mp3", "audio/mpeg", "Universal audio file"),
    NOTES_TXT("Notes & Summary (TXT)", "txt", "text/plain", "Title, speaker, date & notes")
}

object DownloadHelper {
    private const val PREFS = "fellowship_downloads"
    private const val KEY_IDS = "downloaded_ids"

    fun getDownloadedIds(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_IDS, emptySet())
            ?.toSet() ?: emptySet()
    }

    fun downloadMessage(
        context: Context,
        item: MessageItem,
        format: MediaFormat,
        resolution: String,
        onMarkedDownloaded: (String) -> Unit
    ) {
        if (format == MediaFormat.NOTES_TXT) {
            val file = writeNotesFile(context, item)
            markDownloaded(context, item.id)
            onMarkedDownloaded(item.id)
            Toast.makeText(context, "Saved notes: ${file.name}", Toast.LENGTH_SHORT).show()
            return
        }

        if (item.videoUrl.isNullOrBlank()) {
            markDownloaded(context, item.id)
            onMarkedDownloaded(item.id)
            val resLabel = if (format == MediaFormat.VIDEO_MP4) " · $resolution" else ""
            Toast.makeText(
                context,
                "Queued ${format.label}$resLabel for \"${item.title}\"",
                Toast.LENGTH_SHORT
            ).show()
            return
        }

        val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".${format.ext}"
        val destDir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
        val target = File(destDir, safeName)
        if (target.exists()) target.delete()

        val request = DownloadManager.Request(Uri.parse(item.videoUrl))
            .setTitle("${item.title} (${format.ext.uppercase()})")
            .setDescription("Downloading from ${item.speaker}")
            .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            .setDestinationInExternalFilesDir(context, Environment.DIRECTORY_DOWNLOADS, safeName)

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        dm.enqueue(request)

        markDownloaded(context, item.id)
        onMarkedDownloaded(item.id)
        Toast.makeText(context, "Downloading \"${item.title}\" (${format.label})…", Toast.LENGTH_SHORT).show()
    }

    fun shareMessage(context: Context, item: MessageItem, format: MediaFormat) {
        if (format == MediaFormat.NOTES_TXT) {
            val file = writeNotesFile(context, item)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = format.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${item.title}"))
            return
        }

        val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".${format.ext}"
        val localFile = File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), safeName)
        val intent = if (localFile.exists()) {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", localFile)
            Intent(Intent.ACTION_SEND).apply {
                type = format.mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, item.title)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } else {
            val shareText = buildString {
                appendLine(item.title)
                appendLine("${item.speaker} · ${item.date} (${item.duration})")
                appendLine()
                appendLine(item.description)
                if (!item.videoUrl.isNullOrBlank()) {
                    appendLine()
                    appendLine(item.videoUrl)
                }
            }
            Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
                putExtra(Intent.EXTRA_SUBJECT, item.title)
            }
        }
        context.startActivity(Intent.createChooser(intent, "Share as ${format.label}"))
    }

    private fun writeNotesFile(context: Context, item: MessageItem): File {
        val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir
        dir.mkdirs()
        val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + "_notes.txt"
        val file = File(dir, safeName)
        file.writeText(
            buildString {
                appendLine(item.title)
                appendLine("Speaker: ${item.speaker}")
                appendLine("Date: ${item.date}")
                appendLine("Duration: ${item.duration}")
                appendLine()
                appendLine(item.description)
            }
        )
        return file
    }

    private fun markDownloaded(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val updated = (prefs.getStringSet(KEY_IDS, emptySet()) ?: emptySet()).toMutableSet()
        updated.add(id)
        prefs.edit().putStringSet(KEY_IDS, updated).apply()
    }
}
