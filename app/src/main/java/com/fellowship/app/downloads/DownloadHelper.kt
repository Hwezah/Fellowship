package com.fellowship.app.downloads

import android.app.DownloadManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import android.os.StatFs
import android.widget.Toast
import androidx.core.content.FileProvider
import com.fellowship.app.model.MessageItem
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.IOException

enum class MediaFormat(val label: String, val ext: String, val mime: String, val hint: String) {
    VIDEO_MP4("Video (MP4)", "mp4", "video/mp4", "Full video message"),
    AUDIO_M4A("Audio (M4A)", "m4a", "audio/mp4", "Compact sermon audio"),
    AUDIO_MP3("Audio (MP3)", "mp3", "audio/mpeg", "Universal audio file"),
    NOTES_TXT("Notes & Summary (TXT)", "txt", "text/plain", "Title, speaker, date & notes")
}

data class ActiveDownload(
    val id: String,
    val messageId: String,
    val title: String,
    val speaker: String,
    val format: MediaFormat,
    val resolution: String,
    val dmId: Long = -1L,
    val progress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val paused: Boolean = false,
    val error: String? = null
)

data class FinishedDownload(
    val file: File,
    val name: String,
    val ext: String,
    val sizeBytes: Long,
    val lastModified: Long
)

fun formatRelativeAge(timestampMs: Long): String {
    val diff = (System.currentTimeMillis() - timestampMs).coerceAtLeast(0L)
    val mins = diff / 60_000L
    val hours = mins / 60L
    val days = hours / 24L
    return when {
        days >= 30L -> "${days / 30L}mo ago"
        days >= 1L -> "${days}d ago"
        hours >= 1L -> "${hours}h ago"
        mins >= 1L -> "${mins}m ago"
        else -> "Just now"
    }
}

fun formatBytes(b: Long): String {
    if (b <= 0L) return "0 B"
    val kb = b / 1024.0
    val mb = kb / 1024.0
    val gb = mb / 1024.0
    return when {
        gb >= 1.0 -> "%.2f GB".format(gb)
        mb >= 1.0 -> "%.1f MB".format(mb)
        kb >= 1.0 -> "%.0f KB".format(kb)
        else -> "$b B"
    }
}

private fun isNoSpace(t: Throwable): Boolean {
    val msg = (t.message ?: "").lowercase()
    return msg.contains("enospc") || msg.contains("no space left") || msg.contains("not enough space")
}

object DownloadHelper {
    private const val PREFS = "fellowship_downloads"
    private const val KEY_IDS = "downloaded_ids"
    private const val MIN_FREE_BYTES = 30L * 1024 * 1024
    const val FOLDER_NAME = "Jehovah Ezer"
    fun folderDisplayPath(): String = "Downloads/$FOLDER_NAME"

    private val _active = MutableStateFlow<List<ActiveDownload>>(emptyList())
    val active: StateFlow<List<ActiveDownload>> = _active

    private val _finished = MutableStateFlow<List<FinishedDownload>>(emptyList())
    val finished: StateFlow<List<FinishedDownload>> = _finished

    fun getDownloadedIds(context: Context): Set<String> {
        return context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_IDS, emptySet())
            ?.toSet() ?: emptySet()
    }

    fun removeDownloaded(context: Context, id: String): Set<String> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val next = (prefs.getStringSet(KEY_IDS, emptySet())?.toSet() ?: emptySet()) - id
        prefs.edit().putStringSet(KEY_IDS, next).apply()
        return next
    }

    fun downloadsDir(context: Context): File {
        val pub = runCatching {
            File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), FOLDER_NAME).apply { mkdirs() }
        }.getOrNull()
        return if (pub != null && pub.exists()) pub
        else (context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir).apply { mkdirs() }
    }

    fun hasEnoughSpace(context: Context): Boolean = runCatching {
        val stat = StatFs(downloadsDir(context).absolutePath)
        stat.availableBytes >= MIN_FREE_BYTES
    }.getOrDefault(true)

    fun refresh(context: Context) {
        val dir = downloadsDir(context)
        val files = dir.listFiles().orEmpty()
            .filter { it.isFile && it.length() > 0L }
            .sortedByDescending { it.lastModified() }
            .map { f ->
                FinishedDownload(
                    file = f,
                    name = f.nameWithoutExtension.replace('_', ' '),
                    ext = f.extension.uppercase(),
                    sizeBytes = f.length(),
                    lastModified = f.lastModified()
                )
            }
        _finished.value = files

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val updated = _active.value.mapNotNull { row ->
            if (row.dmId < 0L) return@mapNotNull row
            val q = DownloadManager.Query().setFilterById(row.dmId)
            dm.query(q)?.use { c ->
                if (!c.moveToFirst()) return@mapNotNull null
                val status = c.getInt(c.getColumnIndexOrThrow(DownloadManager.COLUMN_STATUS))
                val dl = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_BYTES_DOWNLOADED_SO_FAR))
                val total = c.getLong(c.getColumnIndexOrThrow(DownloadManager.COLUMN_TOTAL_SIZE_BYTES))
                val pct = if (total > 0L) (dl.toFloat() / total.toFloat()).coerceIn(0f, 1f) else row.progress
                when (status) {
                    DownloadManager.STATUS_SUCCESSFUL -> null
                    DownloadManager.STATUS_FAILED -> row.copy(
                        paused = true,
                        downloadedBytes = dl,
                        totalBytes = total.coerceAtLeast(0L),
                        progress = pct,
                        error = "Download paused — tap retry or choose another format"
                    )
                    DownloadManager.STATUS_PAUSED -> row.copy(
                        paused = true,
                        downloadedBytes = dl,
                        totalBytes = total.coerceAtLeast(0L),
                        progress = pct
                    )
                    else -> row.copy(
                        paused = false,
                        downloadedBytes = dl,
                        totalBytes = total.coerceAtLeast(0L),
                        progress = pct,
                        error = null
                    )
                }
            } ?: row
        }
        _active.value = updated
    }

    fun togglePause(id: String) {
        _active.value = _active.value.map {
            if (it.id == id) it.copy(paused = !it.paused) else it
        }
    }

    fun cancel(context: Context, id: String) {
        val target = _active.value.find { it.id == id }
        if (target != null && target.dmId >= 0L) {
            runCatching {
                val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                dm.remove(target.dmId)
            }
        }
        _active.value = _active.value.filterNot { it.id == id }
    }

    fun pauseAll() {
        _active.value = _active.value.map { it.copy(paused = true) }
    }

    fun resumeAll() {
        _active.value = _active.value.map { it.copy(paused = false, error = null) }
    }

    fun clearActive(context: Context) {
        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        _active.value.forEach { if (it.dmId >= 0L) runCatching { dm.remove(it.dmId) } }
        _active.value = emptyList()
    }

    fun deleteFinished(context: Context, file: File) {
        runCatching { file.delete() }
        refresh(context)
    }

    fun clearNotesCache(context: Context) {
        downloadsDir(context).listFiles().orEmpty()
            .filter { it.isFile && it.name.endsWith("_notes.txt") }
            .forEach { runCatching { it.delete() } }
        refresh(context)
    }

    fun openFinished(context: Context, f: FinishedDownload) {
        val mime = when (f.ext.lowercase()) {
            "mp4", "mkv", "webm" -> "video/*"
            "mp3", "m4a", "wav", "ogg", "aac" -> "audio/*"
            "jpg", "jpeg", "png", "webp" -> "image/*"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            else -> "*/*"
        }
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f.file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mime)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, f.name))
        }.onFailure {
            Toast.makeText(context, "No app found to open ${f.ext}", Toast.LENGTH_SHORT).show()
        }
    }

    fun shareFinished(context: Context, f: FinishedDownload) {
        val mime = when (f.ext.lowercase()) {
            "mp4", "mkv", "webm" -> "video/*"
            "mp3", "m4a", "wav", "ogg", "aac" -> "audio/*"
            "jpg", "jpeg", "png", "webp" -> "image/*"
            "pdf" -> "application/pdf"
            "txt" -> "text/plain"
            else -> "*/*"
        }
        runCatching {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f.file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = mime
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, f.name)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Share ${f.name}"))
        }
    }

    fun downloadMessage(
        context: Context,
        item: MessageItem,
        format: MediaFormat,
        resolution: String,
        onMarkedDownloaded: (String) -> Unit
    ) {
        if (!hasEnoughSpace(context)) {
            Toast.makeText(context, "Low storage — free up space before downloading", Toast.LENGTH_LONG).show()
            return
        }

        if (format == MediaFormat.NOTES_TXT) {
            try {
                val file = writeNotesFile(context, item)
                markDownloaded(context, item.id)
                onMarkedDownloaded(item.id)
                refresh(context)
                Toast.makeText(context, "Saved notes: ${file.name}", Toast.LENGTH_SHORT).show()
            } catch (e: IOException) {
                val msg = if (isNoSpace(e)) "Not enough storage space to save notes" else "Could not save notes"
                Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
            }
            return
        }

        val queueId = "${item.id}_${format.ext}"
        val rawUrl = item.videoUrl.orEmpty()
        val isYouTube = item.id.startsWith("yt_") ||
            rawUrl.contains("youtube.com", ignoreCase = true) ||
            rawUrl.contains("youtu.be", ignoreCase = true)
        if (isYouTube) {
            Toast.makeText(
                context,
                "YouTube videos can't be downloaded directly — use YouTube's Download button or share Notes.",
                Toast.LENGTH_LONG
            ).show()
            return
        }
        if (item.videoUrl.isNullOrBlank()) {
            markDownloaded(context, item.id)
            onMarkedDownloaded(item.id)
            val existing = _active.value.any { it.id == queueId }
            if (!existing) {
                _active.value = listOf(
                    ActiveDownload(
                        id = queueId,
                        messageId = item.id,
                        title = item.title,
                        speaker = item.speaker,
                        format = format,
                        resolution = resolution,
                        progress = 0f,
                        paused = true
                    )
                ) + _active.value
            }
            val resLabel = if (format == MediaFormat.VIDEO_MP4) " · $resolution" else ""
            Toast.makeText(context, "Queued ${format.label}$resLabel", Toast.LENGTH_SHORT).show()
            return
        }

        try {
            val safeName = item.id.replace(Regex("[^a-zA-Z0-9_-]"), "_") + ".${format.ext}"
            val target = File(downloadsDir(context), safeName)
            if (target.exists()) target.delete()

            val request = DownloadManager.Request(Uri.parse(item.videoUrl))
                .setTitle("${item.title} (${format.ext.uppercase()})")
                .setDescription("Downloading from ${item.speaker}")
                .setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                .setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "$FOLDER_NAME/$safeName")

            val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
            val dmId = dm.enqueue(request)

            _active.value = listOf(
                ActiveDownload(
                    id = queueId,
                    messageId = item.id,
                    title = item.title,
                    speaker = item.speaker,
                    format = format,
                    resolution = resolution,
                    dmId = dmId
                )
            ) + _active.value.filterNot { it.id == queueId }

            markDownloaded(context, item.id)
            onMarkedDownloaded(item.id)
            Toast.makeText(context, "Downloading \"${item.title}\" (${format.label})…", Toast.LENGTH_SHORT).show()
        } catch (e: Throwable) {
            val msg = if (isNoSpace(e)) "Not enough storage space" else "Could not start download"
            Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
        }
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
        val localFile = File(downloadsDir(context), safeName)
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
        val dir = downloadsDir(context)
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
