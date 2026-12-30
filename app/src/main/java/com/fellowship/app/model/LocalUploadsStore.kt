package com.fellowship.app.model

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import com.fellowship.app.R
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

/**
 * Persists content uploaded directly inside the Fellowship app (recorded video,
 * picked video/audio, photo, or document) so it appears immediately in Library → All messages
 * and works completely offline without requiring YouTube.
 */
object LocalUploadsStore {
    private const val PREFS = "fellowship_local_uploads"
    private const val KEY_ITEMS = "items_json"

    private fun uploadsDir(context: Context): File =
        File(context.applicationContext.filesDir, "local_uploads").apply { mkdirs() }

    fun load(context: Context): List<MessageItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_ITEMS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val out = ArrayList<MessageItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val url = o.optString("videoUrl", "").ifBlank { null }
                val thumb = o.optInt("thumbRes", R.drawable.demo_thumb_2)
                out.add(
                    MessageItem(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        speaker = o.optString("speaker", "Uploaded in app"),
                        date = o.optString("date", todayLabel()),
                        duration = o.optString("duration", "Local"),
                        thumbnailRes = thumb,
                        description = o.optString("description", ""),
                        videoUrl = url,
                        isLocalDemo = false,
                        audience = o.optString("audience", "All"),
                        isSeries = o.optBoolean("isSeries", false),
                        seriesName = o.optString("seriesName", ""),
                        photoUrls = buildList {
                            val pa = o.optJSONArray("photoUrls")
                            if (pa != null) {
                                for (j in 0 until pa.length()) {
                                    val s = pa.optString(j, "")
                                    if (s.isNotBlank()) add(s)
                                }
                            }
                        }
                    )
                )
            }
            out
        }.getOrDefault(emptyList())
    }

    fun addFromUri(
        context: Context,
        uri: Uri,
        kindLabel: String,
        fallbackExt: String,
        audience: String = "All",
        isSeries: Boolean = false,
        seriesName: String = "",
        customTitle: String = "",
        customDescription: String = "",
        customSpeaker: String = ""
    ): List<MessageItem> {
        val displayName = resolveDisplayName(context, uri) ?: "$kindLabel ${todayLabel()}"
        val cleanTitle = customTitle.trim().ifBlank { displayName.substringBeforeLast(".").ifBlank { displayName } }
        val ext = displayName.substringAfterLast(".", fallbackExt).lowercase()
        val id = "local_${UUID.randomUUID().toString().take(8)}"
        val destFile = File(uploadsDir(context), "${id}.${ext}")

        runCatching {
            context.contentResolver.openInputStream(uri)?.use { input ->
                destFile.outputStream().use { output -> input.copyTo(output) }
            }
        }

        val item = MessageItem(
            id = id,
            title = cleanTitle,
            speaker = customSpeaker.trim().ifBlank { "Uploaded in app" },
            date = todayLabel(),
            duration = kindLabel,
            thumbnailRes = when (kindLabel) {
                "Video" -> R.drawable.demo_thumb_1
                "Photo" -> R.drawable.demo_thumb_3
                "Document" -> R.drawable.demo_thumb_4
                else -> R.drawable.demo_thumb_2
            },
            description = customDescription.trim().ifBlank { "Added directly to Jehovah Ezer ($displayName)." },
            videoUrl = if (destFile.exists() && destFile.length() > 0L) Uri.fromFile(destFile).toString() else uri.toString(),
            isLocalDemo = false,
            audience = audience.ifBlank { "All" },
            isSeries = isSeries,
            seriesName = if (isSeries) seriesName.trim() else ""
        )
        return prependAndSave(context, item)
    }


    fun addMultiplePhotos(
        context: Context,
        uris: List<Uri>,
        audience: String = "All",
        isSeries: Boolean = false,
        seriesName: String = "",
        customTitle: String = "",
        customDescription: String = "",
        customSpeaker: String = ""
    ): List<MessageItem> {
        if (uris.isEmpty()) return load(context)
        if (uris.size == 1) {
            return addFromUri(
                context, uris.first(), "Photo", "jpg",
                audience, isSeries, seriesName,
                customTitle, customDescription, customSpeaker
            )
        }
        val groupId = "local_${UUID.randomUUID().toString().take(8)}"
        val savedUrls = uris.mapIndexed { idx, uri ->
            val displayName = resolveDisplayName(context, uri) ?: "photo_${idx + 1}.jpg"
            val ext = displayName.substringAfterLast(".", "jpg").lowercase()
            val destFile = File(uploadsDir(context), "${groupId}_${idx}.$ext")
            runCatching {
                context.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { output -> input.copyTo(output) }
                }
            }
            if (destFile.exists() && destFile.length() > 0L) Uri.fromFile(destFile).toString() else uri.toString()
        }
        val firstName = resolveDisplayName(context, uris.first()) ?: "Event ${todayLabel()}"
        val cleanTitle = customTitle.trim().ifBlank { firstName.substringBeforeLast(".").ifBlank { "Event Photos" } }
        val item = MessageItem(
            id = groupId,
            title = cleanTitle,
            speaker = customSpeaker.trim().ifBlank { "Uploaded in app" },
            date = todayLabel(),
            duration = "${savedUrls.size} Photos",
            thumbnailRes = R.drawable.demo_thumb_3,
            description = customDescription.trim().ifBlank { "Shared ${savedUrls.size} photos to Jehovah Ezer." },
            videoUrl = savedUrls.first(),
            isLocalDemo = false,
            audience = audience.ifBlank { "All" },
            isSeries = isSeries,
            seriesName = if (isSeries) seriesName.trim() else "",
            photoUrls = savedUrls
        )
        return prependAndSave(context, item)
    }

    fun addRecordedFile(
        context: Context,
        file: File,
        audience: String = "All",
        isSeries: Boolean = false,
        seriesName: String = ""
    ): List<MessageItem> {
        val id = "rec_${UUID.randomUUID().toString().take(8)}"
        val dest = File(uploadsDir(context), "${id}.mp4")
        runCatching { file.copyTo(dest, overwrite = true) }
        val target = if (dest.exists() && dest.length() > 0L) dest else file

        val item = MessageItem(
            id = id,
            title = "Recorded Message (${todayLabel()})",
            speaker = "Uploaded in app",
            date = todayLabel(),
            duration = "Video",
            thumbnailRes = R.drawable.demo_thumb_1,
            description = "Recorded directly in the Jehovah Ezer app.",
            videoUrl = Uri.fromFile(target).toString(),
            isLocalDemo = false,
            audience = audience.ifBlank { "All" },
            isSeries = isSeries,
            seriesName = if (isSeries) seriesName.trim() else ""
        )
        return prependAndSave(context, item)
    }

    private fun prependAndSave(context: Context, item: MessageItem): List<MessageItem> {
        val next = listOf(item) + load(context)
        saveAll(context, next)
        return next
    }


    fun updateMeta(
        context: Context,
        id: String,
        title: String,
        description: String,
        speaker: String
    ): List<MessageItem> {
        val next = load(context).map { m ->
            if (m.id == id) {
                m.copy(
                    title = title.trim().ifBlank { m.title },
                    description = description.trim(),
                    speaker = speaker.trim().ifBlank { m.speaker }
                )
            } else m
        }
        saveAll(context, next)
        return next
    }

    fun delete(context: Context, id: String): List<MessageItem> {
        val current = load(context)
        val removed = current.firstOrNull { it.id == id }
        removed?.videoUrl?.let { uriStr ->
            runCatching {
                val path = Uri.parse(uriStr).path
                if (!path.isNullOrBlank()) {
                    val f = File(path)
                    if (f.exists() && f.absolutePath.startsWith(uploadsDir(context).absolutePath)) {
                        f.delete()
                    }
                }
            }
        }
        val next = current.filterNot { it.id == id }
        saveAll(context, next)
        return next
    }

    private fun saveAll(context: Context, items: List<MessageItem>) {
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("speaker", m.speaker)
                    put("date", m.date)
                    put("duration", m.duration)
                    put("thumbRes", m.thumbnailRes)
                    put("description", m.description)
                    put("videoUrl", m.videoUrl.orEmpty())
                    put("audience", m.audience)
                    put("isSeries", m.isSeries)
                    put("seriesName", m.seriesName)
                    if (m.photoUrls.isNotEmpty()) {
                        val pa = JSONArray()
                        m.photoUrls.forEach { pa.put(it) }
                        put("photoUrls", pa)
                    }
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_ITEMS, arr.toString())
            .apply()
    }


    private fun resolveDisplayName(context: Context, uri: Uri): String? = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getString(0) else null
        }
    }.getOrNull()

    private fun todayLabel(): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
}
