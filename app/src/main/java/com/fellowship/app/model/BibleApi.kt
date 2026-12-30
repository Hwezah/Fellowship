package com.fellowship.app.model

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

enum class EnglishBibleTranslation(val id: String, val label: String, val shortLabel: String) {
    BSB("BSB", "Berean Standard Bible", "BSB"),
    KJV("eng_kjv", "King James Version", "KJV"),
    WEB("eng_web", "World English Bible", "WEB"),
    ASV("eng_asv", "American Standard Version", "ASV"),
    BBE("eng_bbe", "Bible in Basic English", "BBE"),
    YLT("eng_ylt", "Young's Literal Translation", "YLT");
}

object BibleApi {
    private const val HELLOAO_BASE = "https://bible.helloao.org/api"
    private const val BIBLE_API_FALLBACK = "https://bible-api.com/data"
    private const val PREFS_NAME = "fellowship_bible_api_prefs"
    private const val KEY_LUGANDA_ID = "luganda_translation_id"
    private const val KEY_ENGLISH_TRANSLATION = "english_translation_id"

    fun getSavedEnglishTranslation(context: Context): EnglishBibleTranslation {
        val saved = context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_ENGLISH_TRANSLATION, EnglishBibleTranslation.BSB.name)
        return EnglishBibleTranslation.entries.firstOrNull { it.name == saved }
            ?: EnglishBibleTranslation.BSB
    }

    fun saveEnglishTranslation(context: Context, translation: EnglishBibleTranslation) {
        context.applicationContext
            .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_ENGLISH_TRANSLATION, translation.name)
            .apply()
    }

    private val usfmMap = mapOf(
        "gen" to "GEN", "exo" to "EXO", "lev" to "LEV", "num" to "NUM", "deu" to "DEU",
        "jos" to "JOS", "jdg" to "JDG", "rut" to "RUT", "1sa" to "1SA", "2sa" to "2SA",
        "1ki" to "1KI", "2ki" to "2KI", "1ch" to "1CH", "2ch" to "2CH", "ezr" to "EZR",
        "neh" to "NEH", "est" to "EST", "job" to "JOB", "psa" to "PSA", "pro" to "PRO",
        "ecc" to "ECC", "sng" to "SNG", "isa" to "ISA", "jer" to "JER", "lam" to "LAM",
        "ezk" to "EZK", "dan" to "DAN", "hos" to "HOS", "jol" to "JOL", "amo" to "AMO",
        "oba" to "OBA", "jon" to "JON", "mic" to "MIC", "nah" to "NAH", "hab" to "HAB",
        "zep" to "ZEP", "hag" to "HAG", "zec" to "ZEC", "mal" to "MAL",
        "mat" to "MAT", "mrk" to "MRK", "luk" to "LUK", "jhn" to "JHN", "act" to "ACT",
        "rom" to "ROM", "1co" to "1CO", "2co" to "2CO", "gal" to "GAL", "eph" to "EPH",
        "php" to "PHP", "col" to "COL", "1th" to "1TH", "2th" to "2TH", "1ti" to "1TI",
        "2ti" to "2TI", "tit" to "TIT", "phm" to "PHM", "heb" to "HEB", "jas" to "JAS",
        "1pe" to "1PE", "2pe" to "2PE", "1jn" to "1JN", "2jn" to "2JN", "3jn" to "3JN",
        "jud" to "JUD", "rev" to "REV"
    )

    private fun cacheDir(context: Context): File =
        File(context.applicationContext.filesDir, "bible_cache").apply { mkdirs() }

    private fun chapterCacheFile(context: Context, translationId: String, bookId: String, chapter: Int): File =
        File(cacheDir(context), "${translationId}_${bookId}_${chapter}.json")

    fun cachedChapterCount(context: Context): Int =
        cacheDir(context).listFiles()?.count { it.extension == "json" } ?: 0

    fun isChapterCached(context: Context, translationId: String, bookId: String, chapter: Int): Boolean =
        chapterCacheFile(context, translationId, bookId, chapter).exists()

    fun getUsfm(bookId: String): String = usfmMap[bookId.lowercase()] ?: bookId.uppercase()

    /**
     * Fetches a full chapter in English (BSB/KJV) and optionally Luganda (auto-discovered via AO Lab catalog).
     * Caches every chapter permanently on disk so repeated reads work 100% offline.
     */
    suspend fun loadChapter(
        context: Context,
        book: BibleBook,
        chapter: Int,
        englishTranslation: EnglishBibleTranslation = EnglishBibleTranslation.BSB,
        includeLuganda: Boolean = true
    ): Result<List<BibleVerse>> = withContext(Dispatchers.IO) {
        runCatching {
            val enMap = fetchTranslationChapter(context, englishTranslation.id, book.id, chapter)
                .ifEmpty {
                    // Fallback to bible-api.com if HelloAO English translation fails
                    val fallbackSlug = when (englishTranslation) {
                        EnglishBibleTranslation.KJV -> "kjv"
                        EnglishBibleTranslation.ASV -> "asv"
                        EnglishBibleTranslation.BBE -> "bbe"
                        EnglishBibleTranslation.YLT -> "ylt"
                        else -> "web"
                    }
                    fetchBibleApiFallback(context, fallbackSlug, book.id, chapter)
                }

            val lgMap = if (includeLuganda) {
                val lgId = resolveLugandaTranslationId(context)
                if (lgId != null) {
                    runCatching { fetchTranslationChapter(context, lgId, book.id, chapter) }.getOrDefault(emptyMap())
                } else {
                    emptyMap()
                }
            } else {
                emptyMap()
            }

            // Merge verse numbers from online fetch and any built-in bilingual fallback
            val builtInMap = BibleData.chapterVerses(book.id, chapter).associateBy { it.verse }
            val verseNums = (enMap.keys + lgMap.keys + builtInMap.keys).sorted()
            if (verseNums.isEmpty()) {
                error("Could not load ${book.english} $chapter. Check your internet connection.")
            }

            verseNums.map { num ->
                val enText = enMap[num]?.takeIf { it.isNotBlank() }
                    ?: builtInMap[num]?.english.orEmpty()
                val lgText = lgMap[num]?.takeIf { it.isNotBlank() }
                    ?: builtInMap[num]?.luganda.orEmpty()
                BibleVerse(
                    bookId = book.id,
                    bookEnglish = book.english,
                    bookLuganda = book.luganda,
                    chapter = chapter,
                    verse = num,
                    english = enText,
                    luganda = lgText
                )
            }
        }
    }

    /**
     * Parses free-text references like "John 3:16", "Rom 8", "Psa 23:4", "1 Cor 13".
     */
    fun parseReference(input: String): Triple<BibleBook, Int, Int?>? {
        val cleaned = input.trim().lowercase().replace(Regex("\\s+"), " ")
        if (cleaned.isEmpty()) return null
        val match = Regex("^([1-3]?\\s*[a-z]+)\\s+(\\d+)(?::(\\d+))?$").find(cleaned) ?: return null
        val bookQuery = match.groupValues[1].replace(" ", "")
        val chapter = match.groupValues[2].toIntOrNull() ?: return null
        val verse = match.groupValues[3].toIntOrNull()

        val book = BibleData.books.firstOrNull { b ->
            val enCompact = b.english.lowercase().replace(" ", "")
            val lgCompact = b.luganda.lowercase().replace(" ", "")
            b.id == bookQuery ||
                b.abbr.lowercase() == bookQuery ||
                enCompact == bookQuery ||
                enCompact.startsWith(bookQuery) ||
                lgCompact == bookQuery ||
                lgCompact.startsWith(bookQuery)
        } ?: return null

        val safeCh = chapter.coerceIn(1, book.chapters)
        return Triple(book, safeCh, verse)
    }

    /**
     * Downloads every chapter of a book into offline disk cache for reading without data.
     */
    suspend fun downloadBookOffline(
        context: Context,
        book: BibleBook,
        englishTranslation: EnglishBibleTranslation,
        includeLuganda: Boolean,
        onProgress: (done: Int, total: Int) -> Unit
    ): Int = withContext(Dispatchers.IO) {
        var saved = 0
        for (ch in 1..book.chapters) {
            val res = loadChapter(context, book, ch, englishTranslation, includeLuganda)
            if (res.isSuccess) saved++
            onProgress(ch, book.chapters)
        }
        saved
    }

    fun clearCache(context: Context): Int {
        val files = cacheDir(context).listFiles().orEmpty()
        var deleted = 0
        files.forEach { if (it.delete()) deleted++ }
        return deleted
    }

    private fun resolveLugandaTranslationId(context: Context): String? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val cached = prefs.getString(KEY_LUGANDA_ID, null)
        if (!cached.isNullOrBlank()) return cached

        return runCatching {
            val body = httpGet("$HELLOAO_BASE/available_translations.json")
            val arr = JSONObject(body).optJSONArray("translations") ?: JSONArray()
            var match: String? = null
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val lang = obj.optString("language", "").lowercase()
                val name = obj.optString("name", "").lowercase()
                val engName = obj.optString("englishName", "").lowercase()
                val id = obj.optString("id", "")
                if (id.isNotBlank() && (
                        lang == "lug" ||
                            name.contains("luganda") ||
                            name.contains("bayibuli") ||
                            engName.contains("luganda") ||
                            engName.contains("ganda")
                        )
                ) {
                    match = id
                    break
                }
            }
            if (!match.isNullOrBlank()) {
                prefs.edit().putString(KEY_LUGANDA_ID, match).apply()
            }
            match
        }.getOrNull()
    }

    private fun fetchTranslationChapter(
        context: Context,
        translationId: String,
        bookId: String,
        chapter: Int
    ): Map<Int, String> {
        val file = chapterCacheFile(context, translationId, bookId, chapter)
        val raw = if (file.exists()) {
            runCatching { file.readText() }.getOrNull()
        } else null

        val jsonText = if (!raw.isNullOrBlank()) {
            raw
        } else {
            val usfm = getUsfm(bookId)
            val url = "$HELLOAO_BASE/$translationId/$usfm/$chapter.simple.json"
            val downloaded = runCatching { httpGet(url) }.getOrNull() ?: return emptyMap()
            runCatching { file.writeText(downloaded) }
            downloaded
        }

        return parseHelloAoSimpleChapter(jsonText)
    }

    private fun parseHelloAoSimpleChapter(jsonText: String): Map<Int, String> {
        val out = LinkedHashMap<Int, String>()
        runCatching {
            val root = JSONObject(jsonText)
            val chapterObj = root.optJSONObject("chapter") ?: return@runCatching
            val content = chapterObj.optJSONArray("content") ?: return@runCatching
            for (i in 0 until content.length()) {
                val entry = content.optJSONObject(i) ?: continue
                if (entry.optString("type") == "verse") {
                    val num = entry.optInt("number", -1)
                    val text = entry.optString("text", "")
                        .replace(Regex("\\s+"), " ")
                        .trim()
                    if (num > 0 && text.isNotEmpty()) {
                        out[num] = text
                    }
                }
            }
        }
        return out
    }

    private fun fetchBibleApiFallback(
        context: Context,
        translation: String,
        bookId: String,
        chapter: Int
    ): Map<Int, String> {
        val cacheKey = "bibleapi_$translation"
        val file = chapterCacheFile(context, cacheKey, bookId, chapter)
        val jsonText = if (file.exists()) {
            runCatching { file.readText() }.getOrNull()
        } else {
            val usfm = getUsfm(bookId)
            val url = "$BIBLE_API_FALLBACK/$translation/$usfm/$chapter"
            val downloaded = runCatching { httpGet(url) }.getOrNull() ?: return emptyMap()
            runCatching { file.writeText(downloaded) }
            downloaded
        } ?: return emptyMap()

        val out = LinkedHashMap<Int, String>()
        runCatching {
            val verses = JSONObject(jsonText).optJSONArray("verses") ?: return@runCatching
            for (i in 0 until verses.length()) {
                val v = verses.optJSONObject(i) ?: continue
                val num = v.optInt("verse", -1)
                val text = v.optString("text", "")
                    .replace(Regex("\\s+"), " ")
                    .trim()
                if (num > 0 && text.isNotEmpty()) {
                    out[num] = text
                }
            }
        }
        return out
    }

    private fun httpGet(urlStr: String): String {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            setRequestProperty("Accept", "application/json")
            setRequestProperty("User-Agent", "FellowshipAndroid/1.0")
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                error("HTTP $code for $urlStr")
            }
            return conn.inputStream.bufferedReader().use { it.readText() }
        } finally {
            conn.disconnect()
        }
    }
}
