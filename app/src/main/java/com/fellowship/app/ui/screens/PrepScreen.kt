package com.fellowship.app.ui.screens

import android.graphics.Bitmap
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.model.PdfStroke
import com.fellowship.app.model.PrepExportFormat
import com.fellowship.app.model.PrepHighlight
import com.fellowship.app.model.PrepHighlightColors
import com.fellowship.app.model.PrepNote
import com.fellowship.app.model.PrepStore
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.SearchPill
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private class ActivePdfSession(
    val name: String,
    val bitmaps: List<Bitmap>
)

@Composable
fun PrepScreen(
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var notes by remember { mutableStateOf(PrepStore.load(context)) }
    var activeNoteId by remember { mutableStateOf<String?>(null) }
    var pdfSession by remember { mutableStateOf<ActivePdfSession?>(null) }
    var search by remember { mutableStateOf("") }
    var activeCategory by remember { mutableStateOf("All") }
    var showExportSheetFor by remember { mutableStateOf<PrepNote?>(null) }
    var showHighlightSheetFor by remember { mutableStateOf<PrepNote?>(null) }
    var pendingHighlightText by remember { mutableStateOf("") }

    fun persist(updated: List<PrepNote>) {
        val sorted = updated.sortedByDescending { it.updatedAt }
        notes = sorted
        PrepStore.save(context, sorted)
    }

    fun upsertNote(note: PrepNote) {
        val exists = notes.any { it.id == note.id }
        val next = if (exists) notes.map { if (it.id == note.id) note else it } else listOf(note) + notes
        persist(next)
    }

    fun queryDisplayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) return c.getString(0) ?: "document"
        }
        return uri.lastPathSegment?.substringAfterLast('/') ?: "document"
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        val fileName = queryDisplayName(uri)
        val mime = context.contentResolver.getType(uri).orEmpty()
        if (mime == "application/pdf" || fileName.lowercase().endsWith(".pdf")) {
            scope.launch {
                val loaded = withContext(Dispatchers.IO) {
                    runCatching {
                        val tmp = File(context.cacheDir, "prep_open_${System.currentTimeMillis()}.pdf")
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            tmp.outputStream().use { out -> input.copyTo(out) }
                        }
                        val pfd = android.os.ParcelFileDescriptor.open(tmp, android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                        val renderer = PdfRenderer(pfd)
                        val pages = (0 until renderer.pageCount.coerceAtMost(40)).map { i ->
                            val pg = renderer.openPage(i)
                            val scale = (1080f / pg.width.coerceAtLeast(1)).coerceIn(1f, 2f)
                            val bmp = Bitmap.createBitmap(
                                (pg.width * scale).toInt().coerceAtLeast(1),
                                (pg.height * scale).toInt().coerceAtLeast(1),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(android.graphics.Color.WHITE)
                            pg.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pg.close()
                            bmp
                        }
                        renderer.close()
                        pfd.close()
                        tmp.delete()
                        ActivePdfSession(fileName, pages)
                    }.getOrNull()
                }
                if (loaded != null && loaded.bitmaps.isNotEmpty()) {
                    pdfSession = loaded
                } else {
                    Toast.makeText(context, "Could not open PDF", Toast.LENGTH_SHORT).show()
                }
            }
        } else {
            scope.launch {
                val text = withContext(Dispatchers.IO) {
                    runCatching {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                    }.getOrNull()
                }
                if (!text.isNullOrBlank()) {
                    val imported = PrepNote(
                        title = fileName.substringBeforeLast('.').replace('_', ' '),
                        body = text,
                        category = "Sermon",
                        sourceFileName = fileName
                    )
                    upsertNote(imported)
                    activeNoteId = imported.id
                    Toast.makeText(context, "Imported $fileName", Toast.LENGTH_SHORT).show()
                } else {
                    Toast.makeText(context, "Could not read file text", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val currentPdf = pdfSession
    val activeNote = notes.firstOrNull { it.id == activeNoteId }

    BackHandler(enabled = currentPdf != null || activeNote != null) {
        when {
            currentPdf != null -> pdfSession = null
            activeNote != null -> activeNoteId = null
        }
    }

    Box(modifier = modifier.fillMaxSize().background(Ink.bg)) {
        when {
            currentPdf != null -> {
                PdfAnnotatorView(
                    session = currentPdf,
                    onBack = { pdfSession = null },
                    onSaveAndShare = { strokesMap, marginNotes ->
                        scope.launch {
                            val outFile = withContext(Dispatchers.IO) {
                                val pairs = currentPdf.bitmaps.mapIndexed { idx, bmp ->
                                    bmp to (strokesMap[idx] ?: emptyList())
                                }
                                PrepStore.writeAnnotatedPdf(context, currentPdf.name, pairs, marginNotes)
                            }
                            PrepStore.shareFile(context, outFile, "application/pdf", "Share Annotated PDF")
                        }
                    }
                )
            }

            activeNote != null -> {
                PrepNoteEditorView(
                    note = activeNote,
                    onBack = { activeNoteId = null },
                    onChange = { updated -> upsertNote(updated.copy(updatedAt = System.currentTimeMillis())) },
                    onDelete = {
                        persist(notes.filterNot { it.id == activeNote.id })
                        activeNoteId = null
                    },
                    onOpenExport = { showExportSheetFor = it },
                    onOpenAddHighlight = { note, prefill ->
                        pendingHighlightText = prefill
                        showHighlightSheetFor = note
                    }
                )
            }

            else -> {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = 16.dp)
                ) {
                    // Header
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Tap(onClick = onBack, shape = CircleShape) {
                            Box(
                                modifier = Modifier.size(42.dp).background(Ink.surface2).grain(),
                                contentAlignment = Alignment.Center
                            ) {
                                Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 24.dp)
                            }
                        }
                        Text(
                            text = "Prep",
                            style = Type.title.copy(fontSize = 24.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        Tap(
                            onClick = {
                                importLauncher.launch(arrayOf("application/pdf", "text/plain", "text/markdown", "text/html", "text/*"))
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .background(Ink.surface2).grain()
                                    .padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Lc(icon = L.drawable.lucide_ic_upload, tint = Ink.text, size = 16.dp)
                                Text("Import / PDF", style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp))
                            }
                        }
                        Tap(
                            onClick = {
                                val created = PrepNote(
                                    title = "",
                                    scripture = "",
                                    body = "",
                                    category = if (activeCategory == "All") "Sermon" else activeCategory
                                )
                                upsertNote(created)
                                activeNoteId = created.id
                            },
                            shape = CircleShape
                        ) {
                            Box(
                                modifier = Modifier.size(42.dp).background(Ink.accent),
                                contentAlignment = Alignment.Center
                            ) {
                                Lc(icon = L.drawable.lucide_ic_plus, tint = Ink.onAccent, size = 22.dp)
                            }
                        }
                    }

                    SearchPill(
                        value = search,
                        onValue = { search = it },
                        placeholder = "Search sermons, scriptures, notes..."
                    )

                    Spacer(Modifier.height(10.dp))

                    // Category pills
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (listOf("All") + PrepStore.categories).forEach { cat ->
                            val selected = cat == activeCategory
                            Tap(onClick = { activeCategory = cat }, shape = RoundedCornerShape(50)) {
                                Box(
                                    modifier = Modifier
                                        .height(34.dp)
                                        .background(if (selected) Ink.monoSelectedBg else Ink.surface2)
                                        .padding(horizontal = 14.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = cat,
                                        style = Type.meta.copy(
                                            color = if (selected) Ink.monoSelectedFg else Ink.text,
                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 12.5.sp
                                        )
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(12.dp))

                    val q = search.trim().lowercase()
                    val filtered = notes.filter { n ->
                        val catOk = activeCategory == "All" || n.category == activeCategory
                        val qOk = q.isEmpty() ||
                            n.title.lowercase().contains(q) ||
                            n.scripture.lowercase().contains(q) ||
                            n.body.lowercase().contains(q) ||
                            n.highlights.any { it.text.lowercase().contains(q) }
                        catOk && qOk
                    }

                    if (filtered.isEmpty()) {
                        Box(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            contentAlignment = Alignment.Center
                        ) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Lc(icon = L.drawable.lucide_ic_file_text, tint = Ink.faint, size = 34.dp)
                                Spacer(Modifier.height(8.dp))
                                Text("No sermon prep notes yet", style = Type.label.copy(color = Ink.muted))
                                Spacer(Modifier.height(4.dp))
                                Text("Tap + to start or Import / PDF to annotate", style = Type.meta.copy(color = Ink.faint))
                            }
                        }
                    } else {
                        LazyColumn(
                            modifier = Modifier.fillMaxWidth().weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            contentPadding = PaddingValues(bottom = 28.dp)
                        ) {
                            items(filtered, key = { it.id }) { note ->
                                val mins = PrepStore.estimateMinutes(note.body)
                                val wc = PrepStore.wordCount(note.body)
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Ink.surface).grain()
                                        .clickable { activeNoteId = note.id }
                                        .padding(14.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = note.title.ifBlank { "Untitled Sermon Prep" },
                                            style = Type.label.copy(fontSize = 15.5.sp, fontWeight = FontWeight.Bold),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Tap(onClick = { showExportSheetFor = note }, shape = CircleShape) {
                                            Lc(
                                                icon = L.drawable.lucide_ic_share_2,
                                                modifier = Modifier.padding(6.dp),
                                                tint = Ink.muted,
                                                size = 18.dp
                                            )
                                        }
                                    }
                                    if (note.scripture.isNotBlank()) {
                                        Text(
                                            text = note.scripture,
                                            style = Type.meta.copy(color = Ink.accent, fontWeight = FontWeight.SemiBold, fontSize = 12.5.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (note.body.isNotBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = note.body.replace("\n", " "),
                                            style = Type.meta.copy(color = Ink.muted, fontSize = 13.sp),
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Text(
                                            text = "${note.category} · ${wc}w (~${mins}m) · ${PrepStore.formatDate(note.updatedAt)}",
                                            style = Type.meta.copy(color = Ink.faint, fontSize = 11.5.sp),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        if (note.highlights.isNotEmpty()) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(8.dp)
                                                        .clip(CircleShape)
                                                        .background(Color(PrepHighlightColors.hexes[note.highlights.first().colorIndex.coerceIn(0, 3)]))
                                                )
                                                Text(
                                                    text = "${note.highlights.size}",
                                                    style = Type.meta.copy(color = Ink.text, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Convert & Share Sheet
        showExportSheetFor?.let { target ->
            BottomSheet(
                title = "Convert & Share",
                subtitle = target.title.ifBlank { "Untitled Sermon Prep" },
                onDismiss = { showExportSheetFor = null },
                contentPadding = 0.dp
            ) {
                SheetAction(
                    label = "Share as text message",
                    hint = "Send outline via WhatsApp, Email, or SMS",
                    icon = L.drawable.lucide_ic_share_2,
                    tint = Ink.accent,
                    onClick = {
                        showExportSheetFor = null
                        PrepStore.shareText(context, target)
                    }
                )
                PrepExportFormat.entries.forEach { fmt ->
                    SheetAction(
                        label = "Convert & share as ${fmt.label}",
                        hint = fmt.hint,
                        icon = L.drawable.lucide_ic_file_text,
                        onClick = {
                            showExportSheetFor = null
                            scope.launch {
                                val file = withContext(Dispatchers.IO) {
                                    PrepStore.exportNote(context, target, fmt)
                                }
                                PrepStore.shareFile(context, file, fmt.mime, "Share ${fmt.ext.uppercase()}")
                            }
                        }
                    )
                }
                SheetAction(
                    label = "Save PDF to Downloads",
                    hint = "Saves to Downloads/Jehovah Ezer Prep/",
                    icon = L.drawable.lucide_ic_bookmark,
                    onClick = {
                        showExportSheetFor = null
                        scope.launch {
                            val saved = withContext(Dispatchers.IO) {
                                runCatching { PrepStore.saveToDownloads(context, target, PrepExportFormat.PDF) }.getOrNull()
                            }
                            Toast.makeText(
                                context,
                                if (saved != null) "Saved ${saved.name}" else "Could not save PDF",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                )
            }
        }

        // Add Highlight Sheet
        showHighlightSheetFor?.let { target ->
            var pickedColor by remember { mutableIntStateOf(0) }
            var hText by remember(pendingHighlightText) { mutableStateOf(pendingHighlightText) }
            BottomSheet(
                title = "Add Highlight",
                onDismiss = { showHighlightSheetFor = null }
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        PrepHighlightColors.hexes.forEachIndexed { idx, hex ->
                            val selected = idx == pickedColor
                            Tap(onClick = { pickedColor = idx }, shape = CircleShape) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(Color(hex))
                                        .border(
                                            width = if (selected) 2.5.dp else 0.dp,
                                            color = if (selected) Ink.text else Color.Transparent,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) Lc(icon = L.drawable.lucide_ic_check, tint = Color(0xFF141414), size = 16.dp)
                                }
                            }
                        }
                    }
                    BasicTextField(
                        value = hText,
                        onValueChange = { hText = it },
                        textStyle = Type.body.copy(color = Ink.text),
                        cursorBrush = SolidColor(Ink.accent),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 84.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Ink.surface2)
                            .padding(12.dp),
                        decorationBox = { inner ->
                            Box {
                                if (hText.isEmpty()) Text("Paste verse, key quote, or takeaway...", style = Type.meta.copy(color = Ink.faint))
                                inner()
                            }
                        }
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Ink.monoSelectedBg)
                            .clickable {
                                val cleaned = hText.trim()
                                if (cleaned.isNotEmpty()) {
                                    val next = target.copy(
                                        highlights = target.highlights + PrepHighlight(text = cleaned, colorIndex = pickedColor),
                                        updatedAt = System.currentTimeMillis()
                                    )
                                    upsertNote(next)
                                }
                                showHighlightSheetFor = null
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Text("Save Highlight", style = Type.label.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.Bold))
                    }
                    Spacer(Modifier.height(6.dp))
                }
            }
        }
    }
}

@Composable
private fun PrepNoteEditorView(
    note: PrepNote,
    onBack: () -> Unit,
    onChange: (PrepNote) -> Unit,
    onDelete: () -> Unit,
    onOpenExport: (PrepNote) -> Unit,
    onOpenAddHighlight: (PrepNote, String) -> Unit
) {
    var bodyField by remember(note.id) { mutableStateOf(TextFieldValue(note.body)) }
    val scroll = rememberScrollState()

    fun insertPrefix(snippet: String) {
        val selStart = bodyField.selection.start.coerceIn(0, bodyField.text.length)
        val selEnd = bodyField.selection.end.coerceIn(selStart, bodyField.text.length)
        val nextText = bodyField.text.substring(0, selStart) + snippet + bodyField.text.substring(selEnd)
        val newCursor = (selStart + snippet.length).coerceAtMost(nextText.length)
        bodyField = TextFieldValue(nextText, selection = androidx.compose.ui.text.TextRange(newCursor))
        onChange(note.copy(body = nextText))
    }

    val selectedText = remember(bodyField) {
        val s = bodyField.selection.start
        val e = bodyField.selection.end
        if (s in 0 until e && e <= bodyField.text.length) bodyField.text.substring(s, e).trim() else ""
    }

    val wc = PrepStore.wordCount(bodyField.text)
    val mins = PrepStore.estimateMinutes(bodyField.text)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 16.dp)
    ) {
        // Editor top bar
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Tap(onClick = onBack, shape = CircleShape) {
                Box(
                    modifier = Modifier.size(40.dp).background(Ink.surface2).grain(),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 22.dp)
                }
            }
            Text(
                text = "$wc words · ~${mins} min preach",
                style = Type.meta.copy(color = Ink.muted, fontSize = 12.5.sp),
                modifier = Modifier.weight(1f)
            )
            Tap(onClick = { onOpenExport(note.copy(body = bodyField.text)) }, shape = CircleShape) {
                Box(
                    modifier = Modifier.size(40.dp).background(Ink.surface2).grain(),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(icon = L.drawable.lucide_ic_share_2, tint = Ink.text, size = 18.dp)
                }
            }
            Tap(onClick = onDelete, shape = CircleShape) {
                Box(
                    modifier = Modifier.size(40.dp).background(Ink.surface2).grain(),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(icon = L.drawable.lucide_ic_trash_2, tint = Ink.muted, size = 18.dp)
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .verticalScroll(scroll),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Category chips
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                PrepStore.categories.forEach { cat ->
                    val on = cat == note.category
                    Tap(onClick = { onChange(note.copy(category = cat, body = bodyField.text)) }, shape = RoundedCornerShape(50)) {
                        Box(
                            modifier = Modifier
                                .height(30.dp)
                                .background(if (on) Ink.monoSelectedBg else Ink.surface2)
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = cat,
                                style = Type.meta.copy(
                                    color = if (on) Ink.monoSelectedFg else Ink.muted,
                                    fontSize = 12.sp,
                                    fontWeight = if (on) FontWeight.Bold else FontWeight.Medium
                                )
                            )
                        }
                    }
                }
            }

            // Title input
            BasicTextField(
                value = note.title,
                onValueChange = { onChange(note.copy(title = it, body = bodyField.text)) },
                textStyle = Type.title.copy(color = Ink.text, fontSize = 22.sp, fontWeight = FontWeight.Bold),
                cursorBrush = SolidColor(Ink.accent),
                modifier = Modifier.fillMaxWidth().padding(top = 4.dp),
                decorationBox = { inner ->
                    Box {
                        if (note.title.isEmpty()) Text("Sermon title...", style = Type.title.copy(color = Ink.faint, fontSize = 22.sp))
                        inner()
                    }
                }
            )

            // Scripture input
            BasicTextField(
                value = note.scripture,
                onValueChange = { onChange(note.copy(scripture = it, body = bodyField.text)) },
                textStyle = Type.label.copy(color = Ink.accent, fontSize = 14.sp, fontWeight = FontWeight.SemiBold),
                cursorBrush = SolidColor(Ink.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ink.surface2)
                    .padding(horizontal = 12.dp, vertical = 9.dp),
                decorationBox = { inner ->
                    Box {
                        if (note.scripture.isEmpty()) Text("Scripture reference (e.g. Romans 8:28)", style = Type.meta.copy(color = Ink.faint))
                        inner()
                    }
                }
            )

            // Formatting & Highlight Toolbar
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Tap(
                    onClick = { onOpenAddHighlight(note.copy(body = bodyField.text), selectedText) },
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier
                            .height(32.dp)
                            .background(Color(PrepHighlightColors.hexes[0]).copy(alpha = 0.22f))
                            .padding(horizontal = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Lc(icon = L.drawable.lucide_ic_pencil, tint = Color(PrepHighlightColors.hexes[0]), size = 14.dp)
                        Text(
                            if (selectedText.isNotEmpty()) "Highlight selection" else "+ Highlight",
                            style = Type.meta.copy(color = Ink.text, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
                listOf(
                    "Heading" to "\n# ",
                    "Bullet" to "\n• ",
                    "Quote" to "\n> ",
                    "Point 1" to "\n1. ",
                    "Divider" to "\n────────\n"
                ).forEach { (label, snippet) ->
                    Tap(onClick = { insertPrefix(snippet) }, shape = RoundedCornerShape(50)) {
                        Box(
                            modifier = Modifier
                                .height(32.dp)
                                .background(Ink.surface2)
                                .padding(horizontal = 10.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(label, style = Type.meta.copy(color = Ink.text, fontSize = 12.sp))
                        }
                    }
                }
            }

            // Saved Highlights strip
            if (note.highlights.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("HIGHLIGHTS", style = Type.meta.copy(color = Ink.faint, fontSize = 11.sp, fontWeight = FontWeight.Bold))
                    note.highlights.forEach { h ->
                        val c = Color(PrepHighlightColors.hexes.getOrElse(h.colorIndex) { PrepHighlightColors.hexes[0] })
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(c.copy(alpha = 0.16f))
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(Modifier.width(3.dp).height(20.dp).background(c))
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = h.text,
                                style = Type.meta.copy(color = Ink.text, fontSize = 13.sp),
                                modifier = Modifier.weight(1f)
                            )
                            Tap(
                                onClick = {
                                    onChange(note.copy(body = bodyField.text, highlights = note.highlights.filterNot { it.id == h.id }))
                                },
                                shape = CircleShape
                            ) {
                                Lc(icon = L.drawable.lucide_ic_x, modifier = Modifier.padding(4.dp), tint = Ink.muted, size = 14.dp)
                            }
                        }
                    }
                }
            }

            // Main body editor
            BasicTextField(
                value = bodyField,
                onValueChange = {
                    bodyField = it
                    onChange(note.copy(body = it.text))
                },
                textStyle = Type.body.copy(color = Ink.text, fontSize = 15.5.sp, lineHeight = 24.sp),
                cursorBrush = SolidColor(Ink.accent),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 320.dp)
                    .padding(bottom = 24.dp),
                decorationBox = { inner ->
                    Box {
                        if (bodyField.text.isEmpty()) {
                            Text(
                                "Start writing your sermon outline, illustrations, and prayers...",
                                style = Type.body.copy(color = Ink.faint, fontSize = 15.5.sp)
                            )
                        }
                        inner()
                    }
                }
            )
        }
    }
}

@Composable
private fun PdfAnnotatorView(
    session: ActivePdfSession,
    onBack: () -> Unit,
    onSaveAndShare: (Map<Int, List<PdfStroke>>, Map<Int, String>) -> Unit
) {
    var pageIndex by remember { mutableIntStateOf(0) }
    var strokesByPage by remember { mutableStateOf<Map<Int, List<PdfStroke>>>(emptyMap()) }
    var marginNotes by remember { mutableStateOf<Map<Int, String>>(emptyMap()) }
    var activePoints by remember { mutableStateOf<List<Pair<Float, Float>>>(emptyList()) }
    var colorIndex by remember { mutableIntStateOf(0) }
    var canvasSize by remember { mutableStateOf(IntSize(1, 1)) }
    val strokeColors = listOf(0x66F6D55C, 0x6656C596, 0x665DADE2, 0x66E57373)
    val pageBmp = session.bitmaps[pageIndex]
    val pageStrokes = strokesByPage[pageIndex].orEmpty()

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Tap(onClick = onBack, shape = CircleShape) {
                Box(modifier = Modifier.size(40.dp).background(Ink.surface2).grain(), contentAlignment = Alignment.Center) {
                    Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 22.dp)
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(session.name, style = Type.label.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text("Page ${pageIndex + 1} of ${session.bitmaps.size} · Drag to highlight", style = Type.meta.copy(color = Ink.faint, fontSize = 11.5.sp))
            }
            Tap(onClick = { onSaveAndShare(strokesByPage, marginNotes) }, shape = RoundedCornerShape(50)) {
                Row(
                    modifier = Modifier.height(38.dp).background(Ink.accent).padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Lc(icon = L.drawable.lucide_ic_share_2, tint = Ink.onAccent, size = 16.dp)
                    Text("Save PDF", style = Type.meta.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold, fontSize = 12.sp))
                }
            }
        }

        // Highlighter colors + Undo + Clear
        Row(
            modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PrepHighlightColors.hexes.forEachIndexed { idx, hex ->
                val sel = idx == colorIndex
                Tap(onClick = { colorIndex = idx }, shape = CircleShape) {
                    Box(
                        modifier = Modifier
                            .size(28.dp)
                            .clip(CircleShape)
                            .background(Color(hex))
                            .border(if (sel) 2.dp else 0.dp, if (sel) Ink.text else Color.Transparent, CircleShape)
                    )
                }
            }
            Spacer(Modifier.weight(1f))
            Tap(
                onClick = {
                    if (pageStrokes.isNotEmpty()) {
                        strokesByPage = strokesByPage + (pageIndex to pageStrokes.dropLast(1))
                    }
                },
                shape = RoundedCornerShape(50)
            ) {
                Box(modifier = Modifier.height(30.dp).background(Ink.surface2).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text("Undo", style = Type.meta.copy(color = Ink.text, fontSize = 12.sp))
                }
            }
            Tap(
                onClick = { strokesByPage = strokesByPage + (pageIndex to emptyList()) },
                shape = RoundedCornerShape(50)
            ) {
                Box(modifier = Modifier.height(30.dp).background(Ink.surface2).padding(horizontal = 10.dp), contentAlignment = Alignment.Center) {
                    Text("Clear", style = Type.meta.copy(color = Ink.muted, fontSize = 12.sp))
                }
            }
        }

        // Interactive PDF page canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .aspectRatio(pageBmp.width.toFloat() / pageBmp.height.toFloat().coerceAtLeast(1f))
                    .fillMaxSize()
                    .onSizeChanged { canvasSize = it }
                    .pointerInput(pageIndex, colorIndex) {
                        detectDragGestures(
                            onDragStart = { off ->
                                val fx = (off.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val fy = (off.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                activePoints = listOf(fx to fy)
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                val fx = (change.position.x / canvasSize.width.coerceAtLeast(1)).coerceIn(0f, 1f)
                                val fy = (change.position.y / canvasSize.height.coerceAtLeast(1)).coerceIn(0f, 1f)
                                activePoints = activePoints + (fx to fy)
                            },
                            onDragEnd = {
                                if (activePoints.size >= 2) {
                                    val newStroke = PdfStroke(
                                        colorArgb = strokeColors[colorIndex].toInt(),
                                        points = activePoints
                                    )
                                    strokesByPage = strokesByPage + (pageIndex to (strokesByPage[pageIndex].orEmpty() + newStroke))
                                }
                                activePoints = emptyList()
                            },
                            onDragCancel = { activePoints = emptyList() }
                        )
                    }
            ) {
                Image(
                    bitmap = pageBmp.asImageBitmap(),
                    contentDescription = "PDF Page ${pageIndex + 1}",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.FillBounds
                )
                Canvas(modifier = Modifier.fillMaxSize()) {
                    fun drawStroke(st: PdfStroke) {
                        if (st.points.size < 2) return
                        val p = Path()
                        p.moveTo(st.points[0].first * size.width, st.points[0].second * size.height)
                        for (i in 1 until st.points.size) {
                            p.lineTo(st.points[i].first * size.width, st.points[i].second * size.height)
                        }
                        drawPath(
                            path = p,
                            color = Color(st.colorArgb),
                            style = Stroke(width = st.strokeWidthFraction * size.width, cap = StrokeCap.Round, join = StrokeJoin.Round)
                        )
                    }
                    pageStrokes.forEach { drawStroke(it) }
                    if (activePoints.size >= 2) {
                        drawStroke(PdfStroke(colorArgb = strokeColors[colorIndex].toInt(), points = activePoints))
                    }
                }
            }
        }

        Spacer(Modifier.height(8.dp))

        // Per-page margin note
        BasicTextField(
            value = marginNotes[pageIndex].orEmpty(),
            onValueChange = { marginNotes = marginNotes + (pageIndex to it) },
            textStyle = Type.meta.copy(color = Ink.text, fontSize = 13.sp),
            cursorBrush = SolidColor(Ink.accent),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Ink.surface2)
                .padding(horizontal = 12.dp, vertical = 10.dp),
            decorationBox = { inner ->
                Box {
                    if (marginNotes[pageIndex].isNullOrEmpty()) {
                        Text("Add preacher note for page ${pageIndex + 1} (stamped onto saved PDF)...", style = Type.meta.copy(color = Ink.faint))
                    }
                    inner()
                }
            }
        )

        // Page navigation
        Row(
            modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Tap(onClick = { if (pageIndex > 0) pageIndex-- }, shape = RoundedCornerShape(50)) {
                Row(
                    modifier = Modifier.height(38.dp).background(Ink.surface2).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Lc(icon = L.drawable.lucide_ic_chevron_left, tint = if (pageIndex > 0) Ink.text else Ink.faint, size = 18.dp)
                    Text("Prev", style = Type.meta.copy(color = if (pageIndex > 0) Ink.text else Ink.faint))
                }
            }
            Text("${pageIndex + 1} / ${session.bitmaps.size}", style = Type.meta.copy(color = Ink.muted, fontWeight = FontWeight.SemiBold))
            Tap(onClick = { if (pageIndex < session.bitmaps.lastIndex) pageIndex++ }, shape = RoundedCornerShape(50)) {
                Row(
                    modifier = Modifier.height(38.dp).background(Ink.surface2).padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Next", style = Type.meta.copy(color = if (pageIndex < session.bitmaps.lastIndex) Ink.text else Ink.faint))
                    Lc(icon = L.drawable.lucide_ic_chevron_right, tint = if (pageIndex < session.bitmaps.lastIndex) Ink.text else Ink.faint, size = 18.dp)
                }
            }
        }
    }
}
