package com.fellowship.app.model

import android.content.Context
import android.util.Xml
import com.fellowship.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.playlist.PlaylistInfo
import org.schabi.newpipe.extractor.stream.StreamInfoItem
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone

/**
 * Fetches live video messages from a connected YouTube channel using YouTube's official public RSS feed
 * (zero API keys, zero OAuth secrets required). Resolves `@handle`, full channel URLs, or `UC...` IDs
 * automatically and caches pulled messages offline.
 */
object YouTubeChannelSync {
    private const val PREFS = "fellowship_youtube_sync"
    const val DEFAULT_CHANNEL_HANDLE = "@JehovahEzer-Ministries"
    const val DEFAULT_CHANNEL_TITLE = "Jehovah Ezer Ministries"
    private const val KEY_CHANNEL_INPUT = "channel_input"
    private const val KEY_CHANNEL_ID = "channel_id"
    private const val KEY_CHANNEL_TITLE = "channel_title"
    private const val KEY_CACHED_VIDEOS = "cached_videos_json"
    private const val KEY_HIDDEN_IDS = "hidden_video_ids"

    fun getHiddenIds(context: Context): Set<String> =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getStringSet(KEY_HIDDEN_IDS, emptySet())?.toSet() ?: emptySet()

    fun hideVideo(context: Context, id: String): List<MessageItem> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hidden = (prefs.getStringSet(KEY_HIDDEN_IDS, emptySet())?.toSet() ?: emptySet()) + id
        prefs.edit().putStringSet(KEY_HIDDEN_IDS, hidden).apply()
        return loadCachedMessages(context)
    }

    fun getSavedChannelInput(context: Context): String = DEFAULT_CHANNEL_HANDLE

    fun getSavedChannelId(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CHANNEL_ID, "") ?: ""

    fun getSavedChannelTitle(context: Context): String =
        (context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getString(KEY_CHANNEL_TITLE, "") ?: "")
            .ifBlank { DEFAULT_CHANNEL_TITLE }

    fun disconnect(context: Context) {
        // @JehovahEzer-Ministries is built-in and cannot be disconnected.
    }

    fun loadCachedMessages(context: Context): List<MessageItem> {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val hidden = prefs.getStringSet(KEY_HIDDEN_IDS, emptySet())?.toSet() ?: emptySet()
        val raw = prefs.getString(KEY_CACHED_VIDEOS, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            val list = ArrayList<MessageItem>(arr.length())
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val vidId = o.getString("id")
                if (hidden.contains(vidId)) continue
                list.add(
                    MessageItem(
                        id = o.getString("id"),
                        title = o.getString("title"),
                        speaker = o.optString("speaker", "YouTube"),
                        date = o.optString("date", ""),
                        duration = o.optString("duration", "YouTube"),
                        thumbnailRes = R.drawable.demo_thumb_1,
                        description = o.optString("description", ""),
                        videoUrl = o.optString("videoUrl", "").ifBlank { null },
                        isLocalDemo = false,
                        publishedAtMs = o.optLong("publishedAtMs", 0L)
                    )
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    /**
     * Connects a YouTube channel (`UC...` ID, `@handle`, or channel URL) and immediately fetches its videos.
     */
    suspend fun connectAndSync(context: Context, rawInput: String): Result<List<MessageItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val cleaned = rawInput.trim()
            if (cleaned.isEmpty()) error("Enter a YouTube channel URL, @handle, or UC... channel ID.")

            val channelId = resolveChannelId(cleaned)
                ?: error("Could not resolve channel ID. Try pasting the full YouTube channel URL or UC... ID.")

            val feedUrl = "https://www.youtube.com/feeds/videos.xml?channel_id=$channelId"
            val rssResult = runCatching {
                val xml = httpGet(feedUrl)
                parseAtomFeed(xml)
            }.getOrNull()
            val rssTitle = rssResult?.first ?: DEFAULT_CHANNEL_TITLE
            val rssItems = rssResult?.second ?: emptyList()

            val allItems = runCatching {
                fetchAllChannelVideosViaUploadsPlaylist(channelId, rssTitle, rssItems)
            }.getOrDefault(rssItems).ifEmpty { rssItems }

            if (allItems.isEmpty()) error("No videos found for $cleaned.")

            val sortedAll = allItems
                .distinctBy { it.id }
                .sortedByDescending { it.publishedAtMs }

            val hidden = getHiddenIds(context)
            saveCache(context, cleaned, channelId, rssTitle, sortedAll)
            sortedAll.filterNot { hidden.contains(it.id) }
        }
    }

    suspend fun syncIfConnected(context: Context): List<MessageItem> {
        return connectAndSync(context, DEFAULT_CHANNEL_HANDLE).getOrElse { loadCachedMessages(context) }
    }

    private fun resolveChannelId(input: String): String? {
        // Direct UC... channel ID
        val ucRegex = Regex("(UC[a-zA-Z0-9_-]{22})")
        ucRegex.find(input)?.let { return it.groupValues[1] }

        // Build target URL for @handle, /c/, /user/, or full URL
        val url = when {
            input.startsWith("http://") || input.startsWith("https://") -> input
            input.startsWith("@") -> "https://www.youtube.com/$input"
            input.contains("youtube.com/") -> "https://$input"
            else -> "https://www.youtube.com/@${input.replace(" ", "")}"
        }

        val html = runCatching { httpGet(url) }.getOrNull() ?: return null
        val patterns = listOf(
            Regex("\"channelId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{22})\""),
            Regex("\"externalId\"\\s*:\\s*\"(UC[a-zA-Z0-9_-]{22})\""),
            Regex("https://www\\.youtube\\.com/channel/(UC[a-zA-Z0-9_-]{22})")
        )
        for (p in patterns) {
            p.find(html)?.let { return it.groupValues[1] }
        }
        return null
    }

    private fun parseAtomFeed(xml: String): Pair<String, List<MessageItem>> {
        val parser = Xml.newPullParser()
        parser.setInput(StringReader(xml))

        val items = mutableListOf<MessageItem>()
        var inEntry = false
        var currentTag = ""
        var feedTitle = "YouTube Channel"

        var videoId = ""
        var title = ""
        var author = ""
        var published = ""
        var description = ""

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "entry") {
                        inEntry = true
                        videoId = ""
                        title = ""
                        author = ""
                        published = ""
                        description = ""
                    }
                }
                XmlPullParser.TEXT -> {
                    val txt = parser.text?.trim().orEmpty()
                    if (txt.isNotEmpty()) {
                        if (!inEntry && currentTag == "title") {
                            feedTitle = txt
                        } else if (inEntry) {
                            when (currentTag) {
                                "yt:videoId", "videoId" -> videoId = txt
                                "title" -> if (title.isEmpty()) title = txt
                                "name" -> if (author.isEmpty()) author = txt
                                "published" -> if (published.isEmpty()) published = txt
                                "media:description", "description" -> if (description.isEmpty()) description = txt
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "entry" && inEntry) {
                        inEntry = false
                        if (videoId.isNotBlank() && title.isNotBlank()) {
                            items.add(
                                MessageItem(
                                    id = "yt_$videoId",
                                    title = title,
                                    speaker = author.ifBlank { feedTitle },
                                    date = formatDate(published),
                                    duration = "YouTube",
                                    thumbnailRes = R.drawable.demo_thumb_1,
                                    description = description.ifBlank { "Published on $feedTitle" },
                                    videoUrl = "https://www.youtube.com/watch?v=$videoId",
                                    isLocalDemo = false,
                                    publishedAtMs = parseIsoMs(published)
                                )
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return feedTitle to items
    }



    /**
     * Fetches the channel's complete public uploads catalogue via YouTube's automatic `UU...`
     * uploads playlist (replaces leading `UC` with `UU`), bypassing the 15-video RSS feed cap.
     * Keeps exact RSS timestamps/descriptions for the newest 15 videos and places older uploads
     * strictly below them in exact YouTube newest-first order.
     */
    private fun fetchAllChannelVideosViaUploadsPlaylist(
        channelId: String,
        feedTitle: String,
        rssItems: List<MessageItem>
    ): List<MessageItem> {
        if (!channelId.startsWith("UC") || channelId.length < 4) return rssItems
        YouTubeNativeExtractor.init()
        val uploadsPlaylistId = "UU" + channelId.substring(2)
        val uploadsUrl = "https://www.youtube.com/playlist?list=$uploadsPlaylistId"
        val service = NewPipe.getServiceByUrl(uploadsUrl)
        val rssById = rssItems.associateBy { it.id }.toMutableMap()
        val oldestRssMs = rssItems.mapNotNull { it.publishedAtMs.takeIf { ts -> ts > 0L } }
            .minOrNull() ?: System.currentTimeMillis()

        val idRegex = Regex("(?:v=|shorts/|youtu\\.be/|embed/)([a-zA-Z0-9_-]{11})")
        val ordered = ArrayList<MessageItem>(rssItems.size + 64)
        val seenIds = HashSet<String>()
        var olderIndex = 0

        fun absorb(pageItems: List<StreamInfoItem>) {
            for (entry in pageItems) {
                val url = entry.url ?: continue
                val vidId = idRegex.find(url)?.groupValues?.getOrNull(1) ?: continue
                val msgId = "yt_$vidId"
                if (!seenIds.add(msgId)) continue

                val durLabel = formatDurationSec(entry.duration)
                val existing = rssById[msgId]
                if (existing != null) {
                    val upgraded = if (existing.duration == "YouTube" && durLabel != null) {
                        existing.copy(duration = durLabel)
                    } else existing
                    ordered.add(upgraded)
                } else {
                    val title = entry.name?.trim().orEmpty()
                    if (title.isEmpty()) continue
                    val speaker = entry.uploaderName?.trim().orEmpty().ifBlank { feedTitle }
                    val textualDate = entry.textualUploadDate?.trim().orEmpty()
                    ordered.add(
                        MessageItem(
                            id = msgId,
                            title = title,
                            speaker = speaker,
                            date = textualDate,
                            duration = durLabel ?: "YouTube",
                            thumbnailRes = R.drawable.demo_thumb_1,
                            description = "Published on $feedTitle",
                            videoUrl = "https://www.youtube.com/watch?v=$vidId",
                            isLocalDemo = false,
                            publishedAtMs = (oldestRssMs - (olderIndex + 1) * 60_000L).coerceAtLeast(1L)
                        )
                    )
                    olderIndex++
                }
            }
        }

        val info = PlaylistInfo.getInfo(uploadsUrl)
        absorb(info.relatedItems)
        var nextPage = if (info.hasNextPage()) info.nextPage else null
        var pagesFetched = 1
        while (nextPage != null && pagesFetched < 12) {
            val page = runCatching { PlaylistInfo.getMoreItems(service, uploadsUrl, nextPage) }.getOrNull() ?: break
            absorb(page.items)
            nextPage = if (page.hasNextPage()) page.nextPage else null
            pagesFetched++
        }

        // Include any RSS entry that might not have appeared in the playlist page response
        for (item in rssItems) {
            if (seenIds.add(item.id)) ordered.add(item)
        }
        return ordered
    }

    private fun formatDurationSec(seconds: Long): String? {
        if (seconds <= 0L) return null
        val h = seconds / 3600L
        val m = (seconds % 3600L) / 60L
        val s = seconds % 60L
        return if (h > 0L) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    private fun parseIsoMs(iso: String): Long {
        if (iso.isBlank()) return 0L
        return runCatching {
            val inFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            inFmt.parse(iso.take(19))?.time ?: 0L
        }.getOrDefault(0L)
    }

    private fun formatDate(iso: String): String {
        if (iso.isBlank()) return ""
        return runCatching {
            val inFmt = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.US).apply {
                timeZone = TimeZone.getTimeZone("UTC")
            }
            val parsed = inFmt.parse(iso.take(19)) ?: return@runCatching iso.take(10)
            SimpleDateFormat("MMM d, yyyy", Locale.US).format(parsed)
        }.getOrDefault(iso.take(10))
    }

    private fun saveCache(
        context: Context,
        input: String,
        channelId: String,
        channelTitle: String,
        items: List<MessageItem>
    ) {
        val arr = JSONArray()
        items.forEach { m ->
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("speaker", m.speaker)
                    put("date", m.date)
                    put("duration", m.duration)
                    put("description", m.description)
                    put("videoUrl", m.videoUrl.orEmpty())
                    put("publishedAtMs", m.publishedAtMs)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CHANNEL_INPUT, input)
            .putString(KEY_CHANNEL_ID, channelId)
            .putString(KEY_CHANNEL_TITLE, channelTitle)
            .putString(KEY_CACHED_VIDEOS, arr.toString())
            .apply()
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("User-Agent", "Mozilla/5.0 FellowshipAndroid/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) error("HTTP $code")
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
