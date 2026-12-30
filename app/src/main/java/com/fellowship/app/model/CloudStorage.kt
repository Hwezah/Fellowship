package com.fellowship.app.model

import android.content.Context
import android.webkit.MimeTypeMap
import com.fellowship.app.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.DataOutputStream
import java.io.File
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

data class CloudUsage(
    val usedBytes: Long = 0L,
    val maxBytes: Long = 10_200_547_328L, // 9.5 GB free-tier safety cap
    val remainingBytes: Long = 10_200_547_328L,
    val percentUsed: Double = 0.0,
    val fileCount: Int = 0,
    val nearCap: Boolean = false,
    val atCap: Boolean = false
) {
    val usedLabel: String get() = formatBytes(usedBytes)
    val maxLabel: String get() = formatBytes(maxBytes)

    companion object {
        fun formatBytes(bytes: Long): String {
            val b = bytes.coerceAtLeast(0L).toDouble()
            return when {
                b >= 1024.0 * 1024 * 1024 -> String.format(java.util.Locale.US, "%.2f GB", b / (1024.0 * 1024 * 1024))
                b >= 1024.0 * 1024 -> String.format(java.util.Locale.US, "%.1f MB", b / (1024.0 * 1024))
                b >= 1024.0 -> String.format(java.util.Locale.US, "%.0f KB", b / 1024.0)
                else -> "${bytes.coerceAtLeast(0L)} B"
            }
        }
    }
}

sealed class CloudUploadResult {
    data class Success(val item: MessageItem, val usage: CloudUsage) : CloudUploadResult()
    data class Failure(val message: String, val isCapReached: Boolean = false) : CloudUploadResult()
}

/**
 * Connects Jehovah Ezer Android to the Cloudflare R2 + D1 + Worker backend.
 * Zero extra dependencies (uses HttpURLConnection + org.json on Dispatchers.IO).
 * Enforces the server-side 9.5 GB free-tier safety cap so cards are never billed unexpectedly.
 */
object CloudStorage {
    private const val PREFS = "fellowship_cloud"
    private const val KEY_URL = "worker_url"
    private const val KEY_TOKEN = "upload_token"
    private const val KEY_CACHE = "cached_messages_json"
    private const val KEY_USAGE = "cached_usage_json"
    private const val KEY_OVERRIDES = "cached_meta_overrides_json"
    const val DEFAULT_WORKER_URL = "https://jehovah-ezer-cloud.jehovahezer2026.workers.dev"

    fun getWorkerUrl(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_URL, DEFAULT_WORKER_URL)
            ?.trim()
            ?.trimEnd('/')
            ?.ifBlank { DEFAULT_WORKER_URL }
            ?: DEFAULT_WORKER_URL

    fun getUploadToken(context: Context): String =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_TOKEN, "")
            ?.trim()
            .orEmpty()

    fun isConfigured(context: Context): Boolean = getWorkerUrl(context).startsWith("https://")

    fun canUpload(context: Context): Boolean = isConfigured(context) && getUploadToken(context).isNotEmpty()

    fun saveConfig(context: Context, workerUrl: String, uploadToken: String) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_URL, workerUrl.trim().trimEnd('/'))
            .putString(KEY_TOKEN, uploadToken.trim())
            .apply()
    }

    fun loadCachedMessages(context: Context): List<MessageItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_CACHE, null) ?: return emptyList()
        return runCatching { parseMessages(JSONArray(raw)) }.getOrDefault(emptyList())
    }

    fun loadCachedUsage(context: Context): CloudUsage {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_USAGE, null) ?: return CloudUsage()
        return runCatching { parseUsage(JSONObject(raw)) }.getOrDefault(CloudUsage())
    }

    suspend fun fetchHealth(context: Context): Result<CloudUsage> = withContext(Dispatchers.IO) {
        val base = getWorkerUrl(context)
        if (!base.startsWith("https://")) {
            return@withContext Result.failure(IllegalStateException("Cloudflare Worker URL not set"))
        }
        runCatching {
            val conn = (URL("$base/health").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 10_000
            }
            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()
            if (code !in 200..299) error("Health check failed ($code)")
            val usage = parseUsage(JSONObject(body))
            saveUsage(context, usage)
            usage
        }
    }

    suspend fun syncMessages(context: Context): Result<List<MessageItem>> = withContext(Dispatchers.IO) {
        val base = getWorkerUrl(context)
        if (!base.startsWith("https://")) {
            return@withContext Result.success(emptyList())
        }
        runCatching {
            val conn = (URL("$base/messages").openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 10_000
                readTimeout = 15_000
            }
            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()
            if (code !in 200..299) error("Sync failed ($code)")
            val root = JSONObject(body)
            val arr = root.optJSONArray("items") ?: JSONArray()
            val items = applyOverrides(context, parseMessages(arr))
            root.optJSONObject("usage")?.let { saveUsage(context, parseUsage(it)) }
            saveMessagesCache(context, items)
            items
        }
    }

    suspend fun uploadFile(
        context: Context,
        file: File,
        item: MessageItem,
        kind: String
    ): CloudUploadResult = withContext(Dispatchers.IO) {
        val base = getWorkerUrl(context)
        val token = getUploadToken(context)
        if (!base.startsWith("https://")) {
            return@withContext CloudUploadResult.Failure("Cloudflare Worker URL not set in Settings")
        }
        if (token.isEmpty()) {
            return@withContext CloudUploadResult.Failure("Admin Upload Token not set in Settings")
        }
        if (!file.exists() || file.length() <= 0L) {
            return@withContext CloudUploadResult.Failure("Local file is missing or empty")
        }

        val boundary = "----JehovahEzer${System.currentTimeMillis()}"
        val lineEnd = "\r\n"
        val twoHyphens = "--"

        try {
            val conn = (URL("$base/upload").openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                doInput = true
                useCaches = false
                setChunkedStreamingMode(64 * 1024)
                connectTimeout = 15_000
                readTimeout = 120_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
            }

            DataOutputStream(conn.outputStream).use { out ->
                fun writeField(name: String, value: String) {
                    out.writeBytes("$twoHyphens$boundary$lineEnd")
                    out.writeBytes("Content-Disposition: form-data; name=\"$name\"$lineEnd$lineEnd")
                    out.write(value.toByteArray(Charsets.UTF_8))
                    out.writeBytes(lineEnd)
                }

                writeField("id", item.id)
                writeField("title", item.title)
                writeField("speaker", item.speaker)
                writeField("date", item.date)
                writeField("duration", item.duration)
                writeField("description", item.description)
                writeField("kind", kind)
                writeField("audience", item.audience)
                writeField("isSeries", if (item.isSeries) "true" else "false")
                writeField("seriesName", item.seriesName)

                val ext = file.extension.lowercase()
                val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "application/octet-stream"
                out.writeBytes("$twoHyphens$boundary$lineEnd")
                out.writeBytes("Content-Disposition: form-data; name=\"file\"; filename=\"${file.name}\"$lineEnd")
                out.writeBytes("Content-Type: $mime$lineEnd$lineEnd")
                file.inputStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                    }
                }
                out.writeBytes(lineEnd)
                out.writeBytes("$twoHyphens$boundary$twoHyphens$lineEnd")
                out.flush()
            }

            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()

            val root = runCatching { JSONObject(body) }.getOrNull()
            if (code in 200..299 && root != null) {
                val uploadedItem = parseMessage(root.getJSONObject("item"))
                val usage = root.optJSONObject("usage")?.let(::parseUsage) ?: CloudUsage()
                saveUsage(context, usage)
                val cached = loadCachedMessages(context)
                val next = listOf(uploadedItem) + cached.filterNot { it.id == uploadedItem.id }
                saveMessagesCache(context, next)
                CloudUploadResult.Success(uploadedItem, usage)
            } else {
                val errMsg = root?.optString("error")?.ifBlank { null } ?: "Upload failed (HTTP $code)"
                val capReached = code == 413 && root?.optString("code") == "CAP_REACHED"
                root?.optJSONObject("usage")?.let { saveUsage(context, parseUsage(it)) }
                CloudUploadResult.Failure(errMsg, isCapReached = capReached)
            }
        } catch (e: Exception) {
            CloudUploadResult.Failure(e.message ?: "Network error during upload")
        }
    }

    private fun applyOverrides(context: Context, items: List<MessageItem>): List<MessageItem> {
        val raw = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_OVERRIDES, null) ?: return items
        return runCatching {
            val map = JSONObject(raw)
            items.map { item ->
                val o = map.optJSONObject(item.id) ?: return@map item
                item.copy(
                    title = o.optString("title", item.title),
                    description = o.optString("description", item.description),
                    speaker = o.optString("speaker", item.speaker)
                )
            }
        }.getOrDefault(items)
    }

    private fun saveOverride(context: Context, id: String, title: String, description: String, speaker: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val map = runCatching { JSONObject(prefs.getString(KEY_OVERRIDES, "{}") ?: "{}") }.getOrDefault(JSONObject())
        map.put(id, JSONObject().apply {
            put("title", title)
            put("description", description)
            put("speaker", speaker)
        })
        prefs.edit().putString(KEY_OVERRIDES, map.toString()).apply()
    }

    private fun clearOverride(context: Context, id: String) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_OVERRIDES, null) ?: return
        runCatching {
            val map = JSONObject(raw)
            if (map.has(id)) {
                map.remove(id)
                prefs.edit().putString(KEY_OVERRIDES, map.toString()).apply()
            }
        }
    }

    /** Updates cached cloud message immediately and persists an override across app restarts. */
    fun updateCachedMessageMeta(
        context: Context,
        id: String,
        title: String,
        description: String,
        speaker: String
    ): List<MessageItem> {
        saveOverride(context, id, title, description, speaker)
        val updated = loadCachedMessages(context).map { m ->
            if (m.id == id) m.copy(title = title, description = description, speaker = speaker) else m
        }
        saveMessagesCache(context, updated)
        return updated
    }

    /** Syncs edited metadata over the air to Cloudflare D1 via PATCH /messages/:id. */
    suspend fun updateMessageMetaRemote(
        context: Context,
        id: String,
        title: String,
        description: String,
        speaker: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        val base = getWorkerUrl(context)
        val token = getUploadToken(context)
        if (!base.startsWith("https://") || token.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Saved locally — set Admin Upload Token in Settings to sync over the air"))
        }
        runCatching {
            val payload = JSONObject().apply {
                put("title", title)
                put("description", description)
                put("speaker", speaker)
            }.toString()
            val conn = (URL("$base/messages/$id").openConnection() as HttpURLConnection).apply {
                requestMethod = "PATCH"
                doOutput = true
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
                setRequestProperty("Content-Type", "application/json")
            }
            conn.outputStream.use { it.write(payload.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val err = if (code !in 200..299) readStream(conn.errorStream) else ""
            conn.disconnect()
            if (code !in 200..299) error("Cloud sync failed ($code)${if (err.isNotBlank()) ": $err" else ""}")
            clearOverride(context, id)
        }
    }

    suspend fun deleteMessage(context: Context, id: String): Result<CloudUsage> = withContext(Dispatchers.IO) {
        val base = getWorkerUrl(context)
        val token = getUploadToken(context)
        if (!base.startsWith("https://") || token.isEmpty()) {
            return@withContext Result.failure(IllegalStateException("Cloudflare credentials not set"))
        }
        runCatching {
            val conn = (URL("$base/messages/$id").openConnection() as HttpURLConnection).apply {
                requestMethod = "DELETE"
                connectTimeout = 10_000
                readTimeout = 15_000
                setRequestProperty("Authorization", "Bearer $token")
            }
            val code = conn.responseCode
            val body = readStream(if (code in 200..299) conn.inputStream else conn.errorStream)
            conn.disconnect()
            if (code !in 200..299) error("Delete failed ($code)")
            val root = JSONObject(body)
            val usage = root.optJSONObject("usage")?.let(::parseUsage) ?: CloudUsage()
            saveUsage(context, usage)
            clearOverride(context, id)
            val remaining = loadCachedMessages(context).filterNot { it.id == id }
            saveMessagesCache(context, remaining)
            usage
        }
    }

    private fun saveUsage(context: Context, usage: CloudUsage) {
        val obj = JSONObject().apply {
            put("usedBytes", usage.usedBytes)
            put("maxBytes", usage.maxBytes)
            put("remainingBytes", usage.remainingBytes)
            put("percentUsed", usage.percentUsed)
            put("fileCount", usage.fileCount)
            put("nearCap", usage.nearCap)
            put("atCap", usage.atCap)
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_USAGE, obj.toString())
            .apply()
    }

    private fun saveMessagesCache(context: Context, items: List<MessageItem>) {
        val arr = JSONArray()
        items.forEach { m ->
            val kind = when (m.duration) {
                "Photo", "Document", "Video", "Audio" -> m.duration
                else -> "Video"
            }
            arr.put(
                JSONObject().apply {
                    put("id", m.id)
                    put("title", m.title)
                    put("speaker", m.speaker)
                    put("date", m.date)
                    put("duration", m.duration)
                    put("description", m.description)
                    put("kind", kind)
                    put("mediaUrl", m.videoUrl.orEmpty())
                    put("audience", m.audience)
                    put("isSeries", m.isSeries)
                    put("seriesName", m.seriesName)
                }
            )
        }
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_CACHE, arr.toString())
            .apply()
    }

    private fun parseUsage(o: JSONObject): CloudUsage {
        val max = o.optLong("maxBytes", 10_200_547_328L).coerceAtLeast(1L)
        val used = o.optLong("usedBytes", 0L).coerceAtLeast(0L)
        val pct = o.optDouble("percentUsed", (used.toDouble() / max.toDouble()) * 100.0)
        return CloudUsage(
            usedBytes = used,
            maxBytes = max,
            remainingBytes = o.optLong("remainingBytes", (max - used).coerceAtLeast(0L)),
            percentUsed = pct,
            fileCount = o.optInt("fileCount", 0),
            nearCap = o.optBoolean("nearCap", pct >= 80.0),
            atCap = o.optBoolean("atCap", used >= max)
        )
    }

    private fun parseMessages(arr: JSONArray): List<MessageItem> {
        val out = ArrayList<MessageItem>(arr.length())
        for (i in 0 until arr.length()) {
            out.add(parseMessage(arr.getJSONObject(i)))
        }
        return out
    }

    private fun parseMessage(o: JSONObject): MessageItem {
        val kind = o.optString("kind", "Video")
        val thumb = when (kind) {
            "Photo" -> R.drawable.demo_thumb_3
            "Document" -> R.drawable.demo_thumb_4
            "Audio" -> R.drawable.demo_thumb_2
            else -> R.drawable.demo_thumb_1
        }
        return MessageItem(
            id = o.optString("id"),
            title = o.optString("title", "Untitled"),
            speaker = o.optString("speaker", "Jehovah Ezer"),
            date = o.optString("date", ""),
            duration = o.optString("duration", kind),
            thumbnailRes = thumb,
            description = o.optString("description", ""),
            videoUrl = o.optString("mediaUrl", "").ifBlank { null },
            isLocalDemo = false,
            audience = o.optString("audience", "All"),
            isSeries = o.optBoolean("isSeries", false),
            seriesName = o.optString("seriesName", ""),
            publishedAtMs = o.optLong("createdAt", 0L)
        )
    }

    private fun readStream(stream: java.io.InputStream?): String {
        if (stream == null) return ""
        return BufferedReader(InputStreamReader(stream, Charsets.UTF_8)).use { it.readText() }
    }
}
