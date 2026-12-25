package com.fellowship.app.model

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.os.Environment
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.core.content.FileProvider
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

data class PrepHighlight(
    val id: String = UUID.randomUUID().toString(),
    val text: String,
    val colorIndex: Int = 0 // 0=Yellow, 1=Green, 2=Blue, 3=Red
)

data class PrepNote(
    val id: String = UUID.randomUUID().toString(),
    val title: String = "",
    val scripture: String = "",
    val body: String = "",
    val category: String = "Sermon",
    val highlights: List<PrepHighlight> = emptyList(),
    val updatedAt: Long = System.currentTimeMillis(),
    val sourceFileName: String? = null
)

enum class PrepExportFormat(val label: String, val ext: String, val mime: String, val hint: String) {
    PDF("PDF Manuscript (.pdf)", "pdf", "application/pdf", "Formatted sermon sheet ready to print or share"),
    MARKDOWN("Markdown (.md)", "md", "text/markdown", "Structured headings, quotes, and highlights"),
    TEXT("Plain Text (.txt)", "txt", "text/plain", "Clean unformatted outline for any app"),
    HTML("Printable Handout (.html)", "html", "text/html", "Styled web handout with colored highlights")
}

object PrepHighlightColors {
    val hexes = listOf(0xFFF6D55C.toInt(), 0xFF56C596.toInt(), 0xFF5DADE2.toInt(), 0xFFE57373.toInt())
    val names = listOf("Gold", "Green", "Blue", "Red")
}

object PrepStore {
    private const val PREFS = "fellowship_prep_notes"
    private const val KEY_NOTES = "notes_json"
    private const val KEY_SEEDED = "seeded_v1"

    val categories = listOf("Sermon", "Study", "Outline", "Illustration", "Prayer")

    fun load(context: Context): List<PrepNote> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_NOTES, null)
        if (raw.isNullOrBlank()) {
            if (!prefs.getBoolean(KEY_SEEDED, false)) {
                val starter = listOf(
                    PrepNote(
                        title = "Sunday Sermon Prep",
                        scripture = "Psalm 121:1-2",
                        category = "Sermon",
                        body = "# Opening\nWelcome the church family and introduce today's theme: Our Helper.\n\n# Main Points\n• God watches over us even in quiet seasons\n• Lifting our eyes shifts fear into faith\n• Practical prayer for the week ahead\n\n# Closing Call\nInvite everyone to reflect and share one testimony.",
                        highlights = listOf(
                            PrepHighlight(text = "My help comes from the LORD, the Maker of heaven and earth.", colorIndex = 0)
                        )
                    )
                )
                save(context, starter)
                prefs.edit().putBoolean(KEY_SEEDED, true).apply()
                return starter
            }
            return emptyList()
        }
        return runCatching {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { i ->
                val o = arr.optJSONObject(i) ?: return@mapNotNull null
                val hArr = o.optJSONArray("highlights") ?: JSONArray()
                val hs = (0 until hArr.length()).mapNotNull { j ->
                    val ho = hArr.optJSONObject(j) ?: return@mapNotNull null
                    val txt = ho.optString("text", "")
                    if (txt.isBlank()) null else PrepHighlight(
                        id = ho.optString("id", UUID.randomUUID().toString()),
                        text = txt,
                        colorIndex = ho.optInt("colorIndex", 0).coerceIn(0, 3)
                    )
                }
                PrepNote(
                    id = o.optString("id", UUID.randomUUID().toString()),
                    title = o.optString("title", ""),
                    scripture = o.optString("scripture", ""),
                    body = o.optString("body", ""),
                    category = o.optString("category", "Sermon"),
                    highlights = hs,
                    updatedAt = o.optLong("updatedAt", System.currentTimeMillis()),
                    sourceFileName = o.optString("sourceFileName", "").ifBlank { null }
                )
            }.sortedByDescending { it.updatedAt }
        }.getOrDefault(emptyList())
    }

    fun save(context: Context, notes: List<PrepNote>) {
        val arr = JSONArray()
        notes.sortedByDescending { it.updatedAt }.forEach { n ->
            val hArr = JSONArray()
            n.highlights.forEach { h ->
                hArr.put(JSONObject().apply {
                    put("id", h.id)
                    put("text", h.text)
                    put("colorIndex", h.colorIndex)
                })
            }
            arr.put(JSONObject().apply {
                put("id", n.id)
                put("title", n.title)
                put("scripture", n.scripture)
                put("body", n.body)
                put("category", n.category)
                put("highlights", hArr)
                put("updatedAt", n.updatedAt)
                if (!n.sourceFileName.isNullOrBlank()) put("sourceFileName", n.sourceFileName)
            })
        }
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_NOTES, arr.toString())
            .apply()
    }

    fun estimateMinutes(text: String): Int {
        val words = text.trim().split(Regex("\\s+")).count { it.isNotBlank() }
        if (words == 0) return 0
        return ((words + 129) / 130).coerceAtLeast(1)
    }

    fun wordCount(text: String): Int =
        text.trim().split(Regex("\\s+")).count { it.isNotBlank() }

    fun formatDate(millis: Long): String =
        SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(Date(millis))

    fun safeFileName(title: String, ext: String): String {
        val clean = title.trim().ifBlank { "sermon-prep" }
            .replace(Regex("[^a-zA-Z0-9._ -]"), "")
            .trim()
            .replace(Regex("\\s+"), "_")
            .take(48)
            .ifBlank { "sermon-prep" }
        return "$clean.$ext"
    }

    fun exportDir(context: Context): File =
        File(context.cacheDir, "prep_exports").apply { mkdirs() }

    fun exportNote(context: Context, note: PrepNote, format: PrepExportFormat): File {
        val file = File(exportDir(context), safeFileName(note.title, format.ext))
        when (format) {
            PrepExportFormat.TEXT -> file.writeText(buildPlainText(note))
            PrepExportFormat.MARKDOWN -> file.writeText(buildMarkdown(note))
            PrepExportFormat.HTML -> file.writeText(buildHtml(note))
            PrepExportFormat.PDF -> writePdf(file, note)
        }
        return file
    }

    fun saveToDownloads(context: Context, note: PrepNote, format: PrepExportFormat): File {
        val exported = exportNote(context, note, format)
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "Jehovah Ezer Prep"
        ).apply { mkdirs() }
        val dest = File(dir, exported.name)
        exported.copyTo(dest, overwrite = true)
        return dest
    }

    fun buildPlainText(note: PrepNote): String = buildString {
        appendLine(note.title.ifBlank { "Untitled Sermon Prep" })
        if (note.scripture.isNotBlank()) appendLine("Scripture: ${note.scripture}")
        appendLine("Category: ${note.category}  |  Updated: ${formatDate(note.updatedAt)}")
        appendLine()
        appendLine(note.body.trim())
        if (note.highlights.isNotEmpty()) {
            appendLine()
            appendLine("HIGHLIGHTS")
            note.highlights.forEach { h ->
                val colorName = PrepHighlightColors.names.getOrElse(h.colorIndex) { "Gold" }
                appendLine("- [$colorName] \"${h.text}\"")
            }
        }
    }

    fun buildMarkdown(note: PrepNote): String = buildString {
        appendLine("# ${note.title.ifBlank { "Untitled Sermon Prep" }}")
        if (note.scripture.isNotBlank()) appendLine("> **Scripture:** ${note.scripture}")
        appendLine()
        appendLine("*${note.category} · ${wordCount(note.body)} words (~${estimateMinutes(note.body)} min) · ${formatDate(note.updatedAt)}*")
        appendLine()
        appendLine(note.body.trim())
        if (note.highlights.isNotEmpty()) {
            appendLine()
            appendLine("## Highlights")
            note.highlights.forEach { h ->
                val colorName = PrepHighlightColors.names.getOrElse(h.colorIndex) { "Gold" }
                appendLine("- **[$colorName]** \"${h.text}\"")
            }
        }
    }

    fun buildHtml(note: PrepNote): String {
        fun esc(s: String) = s
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")

        val bodyHtml = esc(note.body.trim()).lines().joinToString("\n") { line ->
            when {
                line.startsWith("# ") -> "<h2>${line.removePrefix("# ")}</h2>"
                line.startsWith("## ") -> "<h3>${line.removePrefix("## ")}</h3>"
                line.startsWith("• ") || line.startsWith("- ") -> "<p class=\"bullet\">• ${line.drop(2)}</p>"
                line.startsWith("> ") -> "<blockquote>${line.removePrefix("> ")}</blockquote>"
                line.isBlank() -> "<div class=\"gap\"></div>"
                else -> "<p>$line</p>"
            }
        }
        val hlColors = listOf("#fff3b0", "#c7f9cc", "#cdeaff", "#ffd6d6")
        val hlHtml = if (note.highlights.isEmpty()) "" else buildString {
            append("<h2>Highlights</h2>")
            note.highlights.forEach { h ->
                val bg = hlColors.getOrElse(h.colorIndex) { hlColors[0] }
                append("<p><mark style=\"background:$bg;padding:2px 6px;border-radius:4px;\">${esc(h.text)}</mark></p>")
            }
        }
        return """
            <!doctype html>
            <html><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
            <title>${esc(note.title.ifBlank { "Sermon Prep" })}</title>
            <style>
              body { font-family: -apple-system, BlinkMacSystemFont, sans-serif; max-width: 720px; margin: 32px auto; padding: 0 20px; color: #161616; line-height: 1.6; }
              h1 { margin-bottom: 4px; font-size: 28px; }
              .meta { color: #666; font-size: 13px; margin-bottom: 20px; }
              .scripture { color: #781317; font-weight: 700; font-size: 15px; margin-bottom: 4px; }
              h2 { margin-top: 24px; font-size: 19px; border-bottom: 1px solid #e6e6e6; padding-bottom: 4px; }
              blockquote { border-left: 3px solid #781317; padding: 6px 12px; margin: 12px 0; background: #faf7f7; }
              .bullet { margin: 4px 0 4px 12px; }
              .gap { height: 10px; }
            </style></head><body>
            <h1>${esc(note.title.ifBlank { "Untitled Sermon Prep" })}</h1>
            ${if (note.scripture.isNotBlank()) "<div class=\"scripture\">${esc(note.scripture)}</div>" else ""}
            <div class="meta">${esc(note.category)} · ${wordCount(note.body)} words (~${estimateMinutes(note.body)} min) · ${esc(formatDate(note.updatedAt))}</div>
            $bodyHtml
            $hlHtml
            </body></html>
        """.trimIndent()
    }

    private fun writePdf(file: File, note: PrepNote) {
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 48f
        val contentWidth = (pageWidth - margin * 2).toInt()

        val doc = PdfDocument()
        var pageNum = 1
        var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
        var page = doc.startPage(pageInfo)
        var canvas = page.canvas
        var y = margin

        fun newPage() {
            doc.finishPage(page)
            pageNum++
            pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create()
            page = doc.startPage(pageInfo)
            canvas = page.canvas
            y = margin
        }

        val titlePaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111111.toInt()
            textSize = 22f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val scriptPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF781317.toInt()
            textSize = 12f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }
        val metaPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF666666.toInt()
            textSize = 10f
        }
        val bodyPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF222222.toInt()
            textSize = 11.5f
        }
        val headingPaint = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0xFF111111.toInt()
            textSize = 13.5f
            typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        }

        fun drawTextBlock(text: String, paint: TextPaint, extraSpace: Float = 6f, bgColor: Int? = null) {
            val layout = StaticLayout.Builder.obtain(text, 0, text.length, paint, contentWidth)
                .setAlignment(Layout.Alignment.ALIGN_NORMAL)
                .setLineSpacing(3f, 1.15f)
                .build()
            if (y + layout.height > pageHeight - margin) newPage()
            if (bgColor != null) {
                val bgPaint = Paint().apply { color = bgColor }
                canvas.drawRoundRect(
                    RectF(margin - 6f, y - 4f, margin + contentWidth + 6f, y + layout.height + 4f),
                    6f, 6f, bgPaint
                )
            }
            canvas.save()
            canvas.translate(margin, y)
            layout.draw(canvas)
            canvas.restore()
            y += layout.height + extraSpace
        }

        drawTextBlock(note.title.ifBlank { "Untitled Sermon Prep" }, titlePaint, 4f)
        if (note.scripture.isNotBlank()) drawTextBlock(note.scripture, scriptPaint, 4f)
        drawTextBlock(
            "${note.category}  |  ${wordCount(note.body)} words (~${estimateMinutes(note.body)} min)  |  ${formatDate(note.updatedAt)}",
            metaPaint,
            12f
        )

        val linePaint = Paint().apply { color = 0xFFDDDDDD.toInt(); strokeWidth = 1f }
        canvas.drawLine(margin, y, pageWidth - margin, y, linePaint)
        y += 16f

        note.body.lines().forEach { line ->
            when {
                line.isBlank() -> y += 8f
                line.startsWith("# ") -> drawTextBlock(line.removePrefix("# "), headingPaint, 6f)
                line.startsWith("## ") -> drawTextBlock(line.removePrefix("## "), headingPaint, 4f)
                else -> drawTextBlock(line, bodyPaint, 5f)
            }
        }

        if (note.highlights.isNotEmpty()) {
            y += 14f
            drawTextBlock("Highlights", headingPaint, 8f)
            val hlBg = listOf(0xFFFFF3B0.toInt(), 0xFFC7F9CC.toInt(), 0xFFCDEAFF.toInt(), 0xFFFFD6D6.toInt())
            note.highlights.forEach { h ->
                val bg = hlBg.getOrElse(h.colorIndex) { hlBg[0] }
                drawTextBlock("\"${h.text}\"", bodyPaint, 10f, bgColor = bg)
            }
        }

        doc.finishPage(page)
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
    }

    fun writeAnnotatedPdf(
        context: Context,
        sourceName: String,
        pages: List<Pair<Bitmap, List<PdfStroke>>>,
        marginNotes: Map<Int, String>
    ): File {
        val file = File(exportDir(context), safeFileName(sourceName.removeSuffix(".pdf") + "_annotated", "pdf"))
        val doc = PdfDocument()
        pages.forEachIndexed { idx, (bmp, strokes) ->
            val pageInfo = PdfDocument.PageInfo.Builder(bmp.width, bmp.height, idx + 1).create()
            val page = doc.startPage(pageInfo)
            val canvas = page.canvas
            canvas.drawBitmap(bmp, 0f, 0f, null)

            strokes.forEach { st ->
                if (st.points.size >= 2) {
                    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = st.colorArgb
                        strokeWidth = st.strokeWidthFraction * bmp.width
                        style = Paint.Style.STROKE
                        strokeCap = Paint.Cap.ROUND
                        strokeJoin = Paint.Join.ROUND
                    }
                    val path = android.graphics.Path()
                    path.moveTo(st.points[0].first * bmp.width, st.points[0].second * bmp.height)
                    for (k in 1 until st.points.size) {
                        path.lineTo(st.points[k].first * bmp.width, st.points[k].second * bmp.height)
                    }
                    canvas.drawPath(path, p)
                }
            }

            val note = marginNotes[idx]?.trim().orEmpty()
            if (note.isNotEmpty()) {
                val pad = (bmp.width * 0.03f).coerceAtLeast(12f)
                val tp = TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = 0xFF1A1A1A.toInt()
                    textSize = (bmp.width * 0.024f).coerceIn(12f, 22f)
                }
                val layout = StaticLayout.Builder.obtain("Note: $note", 0, note.length + 6, tp, (bmp.width - pad * 2).toInt())
                    .build()
                val top = (bmp.height - layout.height - pad * 1.4f).coerceAtLeast(pad)
                val bg = Paint().apply { color = 0xE6FFF3B0.toInt() }
                canvas.drawRoundRect(RectF(pad * 0.6f, top - pad * 0.4f, bmp.width - pad * 0.6f, bmp.height - pad * 0.4f), 8f, 8f, bg)
                canvas.save()
                canvas.translate(pad, top)
                layout.draw(canvas)
                canvas.restore()
            }
            doc.finishPage(page)
        }
        file.outputStream().use { doc.writeTo(it) }
        doc.close()
        return file
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri: Uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    fun shareText(context: Context, note: PrepNote) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, note.title.ifBlank { "Sermon Prep" })
            putExtra(Intent.EXTRA_TEXT, buildPlainText(note))
        }
        context.startActivity(Intent.createChooser(intent, "Share Sermon Notes"))
    }
}

data class PdfStroke(
    val colorArgb: Int,
    val strokeWidthFraction: Float = 0.032f,
    val points: List<Pair<Float, Float>>
)
