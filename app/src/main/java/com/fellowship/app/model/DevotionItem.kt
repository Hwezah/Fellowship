package com.fellowship.app.model

import android.content.Context
import android.content.SharedPreferences
import android.net.Uri
import java.io.File
import androidx.annotation.DrawableRes
import com.fellowship.app.R
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

enum class DevotionType(val label: String) {
    TEXT("Text"),
    VIDEO("Video")
}

data class DevotionItem(
    val id: String,
    val type: DevotionType,
    val title: String,
    val scriptureRef: String,
    val body: String,
    val author: String,
    val date: String,
    val videoUrl: String? = null,
    val duration: String = "3:00",
    @DrawableRes val thumbnailRes: Int = R.drawable.demo_thumb_2,
    val audience: String = "All",
    val isSeries: Boolean = false,
    val seriesName: String = "",
    val thumbnailPath: String? = null
)

class DevotionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("fellowship_devotions", Context.MODE_PRIVATE)

    private val seeds: List<DevotionItem> = emptyList()

    fun load(): List<DevotionItem> {
        val raw = prefs.getString("items_json", null) ?: return seeds
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<DevotionItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val type = runCatching { DevotionType.valueOf(o.getString("type")) }.getOrDefault(DevotionType.TEXT)
                val id = o.getString("id")
                if (id.startsWith("dev_seed_")) continue
                list.add(
                    DevotionItem(
                        id = id,
                        type = type,
                        title = o.getString("title"),
                        scriptureRef = o.optString("scriptureRef", ""),
                        body = o.optString("body", ""),
                        author = o.optString("author", "Jehovah Ezer"),
                        date = o.optString("date", todayLabel()),
                        videoUrl = o.optString("videoUrl", "").ifBlank { null },
                        duration = o.optString("duration", "3:00"),
                        thumbnailRes = if (type == DevotionType.VIDEO) R.drawable.demo_thumb_3 else R.drawable.demo_thumb_2,
                        audience = o.optString("audience", "All"),
                        isSeries = o.optBoolean("isSeries", false),
                        seriesName = o.optString("seriesName", ""),
                        thumbnailPath = o.optString("thumbnailPath", "").ifBlank { null }
                    )
                )
            }
            list
        }.getOrDefault(seeds)
    }

    fun add(
        type: DevotionType,
        title: String,
        scriptureRef: String,
        body: String,
        author: String,
        videoUrl: String?,
        audience: String = "All",
        isSeries: Boolean = false,
        seriesName: String = "",
        thumbnailPath: String? = null
    ): List<DevotionItem> {
        val current = load().toMutableList()
        val item = DevotionItem(
            id = "dev_${UUID.randomUUID().toString().take(8)}",
            type = type,
            title = title.trim(),
            scriptureRef = scriptureRef.trim(),
            body = body.trim(),
            author = author.trim().ifBlank { "Jehovah Ezer" },
            date = todayLabel(),
            videoUrl = videoUrl?.trim()?.ifBlank { null },
            duration = if (type == DevotionType.VIDEO) "Video" else "",
            thumbnailRes = if (type == DevotionType.VIDEO) R.drawable.demo_thumb_4 else R.drawable.demo_thumb_1,
            audience = audience.ifBlank { "All" },
            isSeries = isSeries,
            seriesName = if (isSeries) seriesName.trim() else "",
            thumbnailPath = thumbnailPath?.ifBlank { null }
        )
        current.add(0, item)
        save(current)
        return current
    }

    fun delete(id: String): List<DevotionItem> {
        val updated = load().filterNot { it.id == id }
        save(updated)
        return updated
    }

    private fun save(items: List<DevotionItem>) {
        val arr = JSONArray()
        items.forEach { d ->
            arr.put(
                JSONObject().apply {
                    put("id", d.id)
                    put("type", d.type.name)
                    put("title", d.title)
                    put("scriptureRef", d.scriptureRef)
                    put("body", d.body)
                    put("author", d.author)
                    put("date", d.date)
                    put("videoUrl", d.videoUrl.orEmpty())
                    put("duration", d.duration)
                    put("audience", d.audience)
                    put("isSeries", d.isSeries)
                    put("seriesName", d.seriesName)
                    put("thumbnailPath", d.thumbnailPath.orEmpty())
                }
            )
        }
        prefs.edit().putString("items_json", arr.toString()).apply()
    }


    fun saveThumbnailFromUri(context: Context, uri: Uri): String? = runCatching {
        val dir = File(context.applicationContext.filesDir, "devotion_thumbs").apply { mkdirs() }
        val file = File(dir, "thumb_${UUID.randomUUID().toString().take(8)}.jpg")
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        if (file.exists() && file.length() > 0L) file.absolutePath else null
    }.getOrNull()

    private fun todayLabel(): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
}
