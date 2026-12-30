package com.fellowship.app.model

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.HttpURLConnection
import java.net.URL

enum class AiProvider(val label: String, val defaultModel: String, val keyHint: String) {
    OFF("Off", "", ""),
    GEMINI("Gemini", "gemini-flash-latest", "AIza..."),
    CLAUDE("Claude", "claude-3-5-sonnet-latest", "sk-ant-..."),
    CHATGPT("ChatGPT", "gpt-4o-mini", "sk-...")
}

data class AiDevotionDraft(
    val title: String,
    val scriptureRef: String,
    val body: String
)

/**
 * Bring-Your-Own-Key (BYOK) AI helper for turning long messages/transcripts
 * into short, encouraging devotions directly from the admin's phone.
 */
object AiAssistant {
    private const val PREFS = "fellowship_ai_prefs"
    private const val KEY_PROVIDER = "provider"
    private const val KEY_MODEL = "model_"
    private const val KEY_API = "api_key_"

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun getProvider(context: Context): AiProvider {
        val raw = prefs(context).getString(KEY_PROVIDER, AiProvider.OFF.name) ?: AiProvider.OFF.name
        return runCatching { AiProvider.valueOf(raw) }.getOrDefault(AiProvider.OFF)
    }

    fun setProvider(context: Context, provider: AiProvider) {
        prefs(context).edit().putString(KEY_PROVIDER, provider.name).apply()
    }

    fun getApiKey(context: Context, provider: AiProvider = getProvider(context)): String =
        prefs(context).getString(KEY_API + provider.name, "").orEmpty()

    fun saveApiKey(context: Context, provider: AiProvider, key: String) {
        prefs(context).edit().putString(KEY_API + provider.name, key.trim()).apply()
    }

    fun removeApiKey(context: Context, provider: AiProvider) {
        prefs(context).edit().remove(KEY_API + provider.name).apply()
    }

    fun getModelOverride(context: Context, provider: AiProvider = getProvider(context)): String =
        prefs(context).getString(KEY_MODEL + provider.name, "").orEmpty()

    fun saveModelOverride(context: Context, provider: AiProvider, model: String) {
        prefs(context).edit().putString(KEY_MODEL + provider.name, model.trim()).apply()
    }

    fun effectiveModel(context: Context, provider: AiProvider = getProvider(context)): String =
        getModelOverride(context, provider).ifBlank { provider.defaultModel }

    fun isConfigured(context: Context): Boolean {
        val p = getProvider(context)
        return p != AiProvider.OFF && getApiKey(context, p).isNotBlank()
    }

    suspend fun testKey(context: Context): Result<String> = withContext(Dispatchers.IO) {
        val provider = getProvider(context)
        val key = getApiKey(context, provider)
        if (provider == AiProvider.OFF) return@withContext Result.failure(IllegalStateException("Choose an AI service first"))
        if (key.isBlank()) return@withContext Result.failure(IllegalStateException("Enter and save an API key first"))
        val model = effectiveModel(context, provider)
        callProvider(provider, key, model, "Reply with the single word: OK")
            .map { "Key works (${provider.label} · $model)" }
    }

    suspend fun truncateToDevotion(
        context: Context,
        sourceText: String,
        titleHint: String = ""
    ): Result<AiDevotionDraft> = withContext(Dispatchers.IO) {
        val provider = getProvider(context)
        val key = getApiKey(context, provider)
        if (provider == AiProvider.OFF || key.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add an AI key in Settings → AI & Transcription first")
            )
        }
        if (sourceText.trim().length < 20) {
            return@withContext Result.failure(
                IllegalStateException("Paste a longer message or transcript first")
            )
        }

        val model = effectiveModel(context, provider)
        val prompt = buildString {
            appendLine("Turn the following sermon or message transcript into a short, warm, church-ready daily devotion.")
            appendLine("Respond ONLY with strict JSON (no markdown fences) using these exact keys:")
            appendLine("""{"title": "Short title (max 7 words)", "scripture": "Main Bible reference (e.g. Psalm 121:1-2)", "body": "2 to 4 concise encouraging sentences ending with a brief prayer or action step."}""")
            if (titleHint.isNotBlank()) appendLine("Message title hint: $titleHint")
            appendLine()
            appendLine("Transcript / message:")
            appendLine(sourceText.trim().take(12000))
        }

        callProvider(provider, key, model, prompt).mapCatching { raw ->
            val cleaned = raw.trim()
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val start = cleaned.indexOf('{')
            val end = cleaned.lastIndexOf('}')
            val jsonStr = if (start >= 0 && end > start) cleaned.substring(start, end + 1) else cleaned
            val obj = JSONObject(jsonStr)
            AiDevotionDraft(
                title = obj.optString("title", titleHint.ifBlank { "Daily Encouragement" }).trim(),
                scriptureRef = obj.optString("scripture", "").trim(),
                body = obj.optString("body", "").trim()
            )
        }
    }

    private fun callProvider(
        provider: AiProvider,
        apiKey: String,
        model: String,
        prompt: String
    ): Result<String> = runCatching {
        when (provider) {
            AiProvider.GEMINI -> callGemini(apiKey, model, prompt)
            AiProvider.CLAUDE -> callClaude(apiKey, model, prompt)
            AiProvider.CHATGPT -> callOpenAi(apiKey, model, prompt)
            AiProvider.OFF -> error("AI service is off")
        }
    }

    private fun callGemini(apiKey: String, model: String, prompt: String): String {
        val url = "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
        val body = JSONObject().apply {
            put("contents", JSONArray().put(
                JSONObject().put("parts", JSONArray().put(
                    JSONObject().put("text", prompt)
                ))
            ))
        }.toString()
        val resp = postJson(url, body, emptyMap())
        val obj = JSONObject(resp)
        return obj.getJSONArray("candidates")
            .getJSONObject(0)
            .getJSONObject("content")
            .getJSONArray("parts")
            .getJSONObject(0)
            .getString("text")
    }

    private fun callClaude(apiKey: String, model: String, prompt: String): String {
        val url = "https://api.anthropic.com/v1/messages"
        val body = JSONObject().apply {
            put("model", model)
            put("max_tokens", 512)
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            ))
        }.toString()
        val resp = postJson(
            url,
            body,
            mapOf("x-api-key" to apiKey, "anthropic-version" to "2023-06-01")
        )
        val obj = JSONObject(resp)
        return obj.getJSONArray("content").getJSONObject(0).getString("text")
    }

    private fun callOpenAi(apiKey: String, model: String, prompt: String): String {
        val url = "https://api.openai.com/v1/chat/completions"
        val body = JSONObject().apply {
            put("model", model)
            put("messages", JSONArray().put(
                JSONObject().put("role", "user").put("content", prompt)
            ))
        }.toString()
        val resp = postJson(
            url,
            body,
            mapOf("Authorization" to "Bearer $apiKey")
        )
        val obj = JSONObject(resp)
        return obj.getJSONArray("choices")
            .getJSONObject(0)
            .getJSONObject("message")
            .getString("content")
    }

    private fun postJson(urlStr: String, body: String, headers: Map<String, String>): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "POST"
            connectTimeout = 15000
            readTimeout = 30000
            doOutput = true
            setRequestProperty("Content-Type", "application/json")
            headers.forEach { (k, v) -> setRequestProperty(k, v) }
        }
        return try {
            conn.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val text = stream?.let { BufferedReader(InputStreamReader(it)).use { r -> r.readText() } }.orEmpty()
            if (code !in 200..299) {
                error("HTTP $code: ${text.take(220)}")
            }
            text
        } finally {
            conn.disconnect()
        }
    }
}
