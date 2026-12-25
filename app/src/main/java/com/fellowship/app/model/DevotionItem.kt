package com.fellowship.app.model

import android.content.Context
import android.content.SharedPreferences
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
    @DrawableRes val thumbnailRes: Int = R.drawable.demo_thumb_2
)

class DevotionStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("fellowship_devotions", Context.MODE_PRIVATE)

    private val seeds = listOf(
        DevotionItem(
            id = "dev_seed_1",
            type = DevotionType.TEXT,
            title = "Quiet Strength for Today",
            scriptureRef = "Isaiah 40:31",
            body = "Before the rush of the day begins, take two quiet minutes to hand your schedule to God. Renewal rarely comes from doing more — it comes from waiting well, trusting His timing, and taking the next faithful step in peace.",
            author = "Elder David",
            date = "Dec 24, 2026"
        ),
        DevotionItem(
            id = "dev_seed_2",
            type = DevotionType.VIDEO,
            title = "Morning Prayer & Reflection",
            scriptureRef = "Psalm 23:1–3",
            body = "A short 3-minute encouragement recorded for our church family to carry peace into work and home today.",
            author = "Grace M.",
            date = "Dec 23, 2026",
            duration = "3:18",
            thumbnailRes = R.drawable.demo_thumb_3
        )
    )

    fun load(): List<DevotionItem> {
        val raw = prefs.getString("items_json", null) ?: return seeds
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<DevotionItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val type = runCatching { DevotionType.valueOf(o.getString("type")) }.getOrDefault(DevotionType.TEXT)
                list.add(
                    DevotionItem(
                        id = o.getString("id"),
                        type = type,
                        title = o.getString("title"),
                        scriptureRef = o.optString("scriptureRef", ""),
                        body = o.optString("body", ""),
                        author = o.optString("author", "Jehovah Ezer"),
                        date = o.optString("date", todayLabel()),
                        videoUrl = o.optString("videoUrl", "").ifBlank { null },
                        duration = o.optString("duration", "3:00"),
                        thumbnailRes = if (type == DevotionType.VIDEO) R.drawable.demo_thumb_3 else R.drawable.demo_thumb_2
                    )
                )
            }
            list.ifEmpty { seeds }
        }.getOrDefault(seeds)
    }

    fun add(
        type: DevotionType,
        title: String,
        scriptureRef: String,
        body: String,
        author: String,
        videoUrl: String?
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
            thumbnailRes = if (type == DevotionType.VIDEO) R.drawable.demo_thumb_4 else R.drawable.demo_thumb_1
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
                }
            )
        }
        prefs.edit().putString("items_json", arr.toString()).apply()
    }

    private fun todayLabel(): String =
        SimpleDateFormat("MMM d, yyyy", Locale.US).format(Date())
}
