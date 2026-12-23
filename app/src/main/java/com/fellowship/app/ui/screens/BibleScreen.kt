package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.model.BibleBook
import com.fellowship.app.model.BibleData
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.SearchPill
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.theme.*

@Composable
fun BibleScreen(
    defaultLang: BibleLangMode
) {
    var query by remember { mutableStateOf("") }
    var langMode by remember(defaultLang) { mutableStateOf(defaultLang) }
    var showBooks by remember { mutableStateOf(true) }
    var testamentFilter by remember { mutableStateOf("All") }
    var selectedBook by remember { mutableStateOf<BibleBook?>(null) }

    val searchResults = remember(query, langMode) { BibleData.search(query, langMode) }
    val filteredBooks = remember(testamentFilter, query) {
        BibleData.books.filter { b ->
            val matchTestament = when (testamentFilter) {
                "Old" -> b.oldTestament
                "New" -> !b.oldTestament
                else -> true
            }
            val q = query.trim().lowercase()
            val matchQ = q.isEmpty() || b.english.lowercase().contains(q) || b.luganda.lowercase().contains(q)
            matchTestament && matchQ
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = selectedBook?.english ?: "Bible", style = Type.hero)
                if (selectedBook != null) {
                    Tap(onClick = { selectedBook = null }, shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier
                                .background(Ink.surface2)
                                .padding(horizontal = 12.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 16.dp)
                            Spacer(Modifier.width(4.dp))
                            Text("Books", style = Type.meta.copy(color = Ink.text))
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
            Text(
                text = if (selectedBook != null) "${selectedBook!!.luganda} · ${selectedBook!!.chapters} chapters"
                else "English & Luganda (Bayibuli Entukuvu)",
                style = Type.meta
            )

            Spacer(Modifier.height(16.dp))

            SearchPill(
                value = query,
                onValue = { query = it },
                placeholder = "Search English or Luganda scripture"
            )

            Spacer(Modifier.height(14.dp))

            // Mono language filter pills
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                BibleLangMode.entries.forEach { mode ->
                    val on = langMode == mode
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Ink.monoSelectedBg else Ink.surface2)
                            .clickable { langMode = mode }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = mode.label,
                            style = Type.meta.copy(
                                color = if (on) Ink.monoSelectedFg else Ink.text,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }

                Spacer(Modifier.width(4.dp))

                listOf("Books", "Verses").forEach { tab ->
                    val on = (tab == "Books") == showBooks
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Ink.accent else Ink.surface)
                            .clickable { showBooks = tab == "Books" }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = tab,
                            style = Type.meta.copy(
                                color = if (on) Ink.onAccent else Ink.muted,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }

        val activeBook = selectedBook
        if (activeBook != null) {
            val bookVerses = BibleData.sampleVerses.filter { it.bookId == activeBook.id }
            item {
                Text(
                    text = "CHAPTERS",
                    style = Type.overline,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(bottom = 18.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    (1..minOf(activeBook.chapters, 30)).forEach { ch ->
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .background(Ink.surface),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("$ch", style = Type.label)
                        }
                    }
                }
            }
            if (bookVerses.isNotEmpty()) {
                items(bookVerses) { v ->
                    VerseCard(v, langMode)
                }
            } else {
                item {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.surface)
                            .padding(18.dp)
                    ) {
                        Text(
                            text = "Book ready for offline JSON text (${activeBook.english} / ${activeBook.luganda}). Drop the full English KJV & Luganda Bayibuli Entukuvu files into assets/bible/ to populate all ${activeBook.chapters} chapters.",
                            style = Type.body
                        )
                    }
                }
            }
        } else if (showBooks && query.isBlank()) {
            item {
                Row(
                    modifier = Modifier.padding(bottom = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Old", "New").forEach { t ->
                        val on = testamentFilter == t
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .background(if (on) Ink.monoSelectedBg else Ink.surface)
                                .clickable { testamentFilter = t }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = if (t == "All") "All (66)" else "$t Testament",
                                style = Type.meta.copy(color = if (on) Ink.monoSelectedFg else Ink.muted)
                            )
                        }
                    }
                }
            }
            items(filteredBooks, key = { it.id }) { book ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.surface)
                        .clickable { selectedBook = book }
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(text = book.english, style = Type.title.copy(fontSize = 16.sp))
                        Text(text = book.luganda, style = Type.meta)
                    }
                    Text(text = "${book.chapters} ch", style = Type.meta.copy(color = Ink.faint))
                    Spacer(Modifier.width(6.dp))
                    Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.faint, size = 18.dp)
                }
                Spacer(Modifier.height(8.dp))
            }
        } else {
            item {
                Text(
                    text = if (query.isBlank()) "FEATURED SCRIPTURE" else "${searchResults.size} MATCH${if (searchResults.size == 1) "" else "ES"}",
                    style = Type.overline,
                    modifier = Modifier.padding(bottom = 10.dp)
                )
            }
            items(searchResults) { v ->
                VerseCard(v, langMode)
            }
        }

        item { Spacer(Modifier.height(26.dp)) }
    }
}

@Composable
private fun VerseCard(v: com.fellowship.app.model.BibleVerse, langMode: BibleLangMode) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 12.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.surface)
            .padding(16.dp)
    ) {
        Text(
            text = "${v.bookEnglish} / ${v.bookLuganda} ${v.chapter}:${v.verse}",
            style = Type.overline.copy(color = Ink.accent, fontSize = 11.sp)
        )
        if (langMode == BibleLangMode.BOTH || langMode == BibleLangMode.ENGLISH) {
            Spacer(Modifier.height(8.dp))
            Text(text = v.english, style = Type.body.copy(color = Ink.text, fontSize = 15.sp, lineHeight = 22.sp))
        }
        if (langMode == BibleLangMode.BOTH) {
            HorizontalDivider(color = Ink.text.copy(alpha = 0.08f), thickness = 0.5.dp, modifier = Modifier.padding(vertical = 10.dp))
        }
        if (langMode == BibleLangMode.BOTH || langMode == BibleLangMode.LUGANDA) {
            if (langMode == BibleLangMode.LUGANDA) Spacer(Modifier.height(8.dp))
            Text(text = v.luganda, style = Type.body.copy(color = Ink.muted, fontSize = 15.sp, lineHeight = 22.sp))
        }
    }
}
