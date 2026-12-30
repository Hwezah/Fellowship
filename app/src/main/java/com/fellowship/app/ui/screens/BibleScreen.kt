package com.fellowship.app.ui.screens

import androidx.activity.compose.BackHandler
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.model.BibleApi
import com.fellowship.app.model.BibleBook
import com.fellowship.app.model.EnglishBibleTranslation
import com.fellowship.app.ui.components.DancingDots
import kotlinx.coroutines.launch
import com.fellowship.app.model.BibleData
import com.fellowship.app.model.BibleStore
import com.fellowship.app.model.BibleVerse
import com.fellowship.app.model.HighlightColor
import com.fellowship.app.ui.components.BarChoices
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Field
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.SearchPill
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.theme.BibleLangMode
import com.fellowship.app.ui.theme.Ink
import com.fellowship.app.ui.theme.Type
import com.fellowship.app.ui.theme.grain

private enum class BibleViewMode { READER, BROWSE }
private enum class BrowseTab(val label: String) { BOOKS("Books"), SAVED("Saved"), SEARCH("Search") }
private enum class SavedFilter(val label: String) { BOOKMARKS("Bookmarks"), HIGHLIGHTS("Highlights"), NOTES("Notes") }

@Composable
fun BibleScreen(
    defaultLang: BibleLangMode
) {
    val context = LocalContext.current
    val store = remember(context) { BibleStore(context) }

    LaunchedEffect(Unit) {
        BibleData.loadFromAssetsIfPresent(context)
    }

    var viewMode by remember { mutableStateOf(BibleViewMode.READER) }
    var browseTab by remember { mutableStateOf(BrowseTab.BOOKS) }
    var savedFilter by remember { mutableStateOf(SavedFilter.BOOKMARKS) }
    var langMode by remember(defaultLang) { mutableStateOf(defaultLang) }

    var activeBookId by remember { mutableStateOf(store.lastBookId) }
    var activeChapter by remember { mutableStateOf(store.lastChapter) }
    var fontSizeSp by remember { mutableStateOf(store.fontSizeSp) }
    var bookmarks by remember { mutableStateOf(store.getBookmarks()) }
    var highlights by remember { mutableStateOf(store.getHighlights()) }
    var notes by remember { mutableStateOf(store.getNotes()) }
    var recentChapters by remember { mutableStateOf(store.getRecentChapters()) }

    var query by remember { mutableStateOf("") }
    var testamentFilter by remember { mutableStateOf(0) } // 0 = All, 1 = Old, 2 = New

    var showPickerSheet by remember { mutableStateOf(false) }
    var pickerBook by remember { mutableStateOf<BibleBook?>(null) }
    var showTextSettings by remember { mutableStateOf(false) }
    var showVersionSheet by remember { mutableStateOf(false) }
    var activeVerseForSheet by remember { mutableStateOf<BibleVerse?>(null) }

    val activeBook = remember(activeBookId) { BibleData.bookById(activeBookId) ?: BibleData.books.first() }
    val readerListState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    var englishTranslation by remember { mutableStateOf(BibleApi.getSavedEnglishTranslation(context)) }
    var chapterVerses by remember(activeBook.id, activeChapter) { mutableStateOf(BibleData.chapterVerses(activeBook.id, activeChapter)) }
    var isLoadingChapter by remember { mutableStateOf(false) }
    var chapterError by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }
    var bookDownloadProgress by remember { mutableStateOf<Pair<Int, Int>?>(null) }
    var cachedCount by remember { mutableIntStateOf(BibleApi.cachedChapterCount(context)) }
    var targetScrollVerse by remember { mutableStateOf<Int?>(null) }

    val hasBibleBackStep = activeVerseForSheet != null || showVersionSheet || showTextSettings || showPickerSheet || viewMode == BibleViewMode.BROWSE
    BackHandler(enabled = hasBibleBackStep) {
        when {
            activeVerseForSheet != null -> activeVerseForSheet = null
            showVersionSheet -> showVersionSheet = false
            showTextSettings -> showTextSettings = false
            showPickerSheet -> if (pickerBook != null) pickerBook = null else showPickerSheet = false
            viewMode == BibleViewMode.BROWSE -> when {
                query.isNotEmpty() -> query = ""
                browseTab != BrowseTab.BOOKS -> browseTab = BrowseTab.BOOKS
                else -> viewMode = BibleViewMode.READER
            }
        }
    }

    fun openChapter(bookId: String, chapter: Int) {
        val book = BibleData.bookById(bookId) ?: return
        val safeCh = chapter.coerceIn(1, book.chapters)
        activeBookId = book.id
        activeChapter = safeCh
        recentChapters = store.recordRecent(book.id, safeCh)
        viewMode = BibleViewMode.READER
        showPickerSheet = false
        pickerBook = null
    }

    fun stepChapter(delta: Int) {
        val idx = BibleData.books.indexOfFirst { it.id == activeBook.id }.coerceAtLeast(0)
        val nextCh = activeChapter + delta
        when {
            nextCh in 1..activeBook.chapters -> openChapter(activeBook.id, nextCh)
            delta > 0 && idx < BibleData.books.lastIndex -> {
                val nextBook = BibleData.books[idx + 1]
                openChapter(nextBook.id, 1)
            }
            delta < 0 && idx > 0 -> {
                val prevBook = BibleData.books[idx - 1]
                openChapter(prevBook.id, prevBook.chapters)
            }
        }
    }

    LaunchedEffect(activeBook.id, activeChapter, englishTranslation, langMode, retryTick) {
        isLoadingChapter = true
        chapterError = null
        val includeLg = langMode == BibleLangMode.BOTH || langMode == BibleLangMode.LUGANDA
        val res = BibleApi.loadChapter(
            context = context,
            book = activeBook,
            chapter = activeChapter,
            englishTranslation = englishTranslation,
            includeLuganda = includeLg
        )
        isLoadingChapter = false
        res.onSuccess { verses ->
            chapterVerses = verses
            cachedCount = BibleApi.cachedChapterCount(context)
        }.onFailure { err ->
            val fallback = BibleData.chapterVerses(activeBook.id, activeChapter)
            if (fallback.isNotEmpty()) {
                chapterVerses = fallback
            } else {
                chapterError = err.message ?: "Offline — connect to load this chapter."
            }
        }
    }

    LaunchedEffect(activeBookId, activeChapter, viewMode, chapterVerses.size, targetScrollVerse) {
        if (viewMode == BibleViewMode.READER) {
            val tv = targetScrollVerse
            if (tv != null && chapterVerses.isNotEmpty()) {
                val idx = chapterVerses.indexOfFirst { it.verse == tv }
                if (idx >= 0) {
                    readerListState.scrollToItem(idx + 1)
                    targetScrollVerse = null
                }
            } else if (tv == null) {
                readerListState.scrollToItem(0)
            }
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (viewMode == BibleViewMode.READER) {


            Column(modifier = Modifier.fillMaxSize()) {
                // Clean WatchHub-style reader top bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.CenterStart
                    ) {
                        // Book & Chapter reference selector pill (takes all remaining space before ellipsizing)
                        Tap(
                            onClick = {
                                pickerBook = activeBook
                                showPickerSheet = true
                            },
                            shape = RoundedCornerShape(50)
                        ) {
                            Row(
                                modifier = Modifier
                                    .height(48.dp)
                                    .background(Ink.surface2).grain()
                                    .padding(start = 14.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = "${if (langMode == BibleLangMode.LUGANDA) activeBook.luganda else activeBook.english} $activeChapter",
                                    style = Type.label.copy(color = Ink.text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Lc(icon = L.drawable.lucide_ic_chevron_down, tint = Ink.text, size = 22.dp)
                            }
                        }
                    }

                    // Language cycle pill (right next to search)
                    Tap(
                        onClick = {
                            val entries = BibleLangMode.entries
                            langMode = entries[(entries.indexOf(langMode) + 1) % entries.size]
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Box(
                            modifier = Modifier
                                .height(48.dp)
                                .background(Ink.surface).grain()
                                .padding(horizontal = 12.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = when (langMode) {
                                    BibleLangMode.ENGLISH -> "ENG"
                                    BibleLangMode.LUGANDA -> "LUG"
                                    BibleLangMode.BOTH -> "ENG | LUG"
                                },
                                style = Type.label.copy(color = Ink.text, fontSize = 13.5.sp, fontWeight = FontWeight.Bold),
                                maxLines = 1
                            )
                        }
                    }

                    // Browse / Search button
                    Tap(
                        onClick = {
                            browseTab = BrowseTab.BOOKS
                            viewMode = BibleViewMode.BROWSE
                        },
                        shape = CircleShape
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .background(Ink.surface).grain(),
                            contentAlignment = Alignment.Center
                        ) {
                            Lc(icon = L.drawable.lucide_ic_search, tint = Ink.text, size = 24.dp)
                        }
                    }
                }

                // Scripture body
                LazyColumn(
                    state = readerListState,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp),
                    contentPadding = PaddingValues(top = 6.dp, bottom = 100.dp)
                ) {
                    item {
                        Text(
                            text = (if (langMode == BibleLangMode.LUGANDA) activeBook.category.lugandaLabel else activeBook.category.label).uppercase(),
                            style = Type.overline.copy(color = Ink.accent, fontSize = 11.sp)
                        )
                        Spacer(Modifier.height(4.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = if (langMode == BibleLangMode.LUGANDA) activeBook.luganda else activeBook.english,
                                style = Type.hero,
                                modifier = Modifier.weight(1f)
                            )
                            val dotGap by animateDpAsState(
                                targetValue = if (showVersionSheet) 8.dp else 4.dp,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMediumLow
                                ),
                                label = "bibleDotsGap"
                            )
                            Tap(
                                onClick = { showVersionSheet = true },
                                shape = CircleShape,
                                modifier = Modifier.size(44.dp)
                            ) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(dotGap, Alignment.CenterVertically)
                                ) {
                                    repeat(3) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.5.dp)
                                                .clip(CircleShape)
                                                .background(if (showVersionSheet) Ink.accent else Ink.text)
                                        )
                                    }
                                }
                            }
                        }
                        if (langMode == BibleLangMode.BOTH) {
                            Text(
                                text = "${activeBook.luganda} · Chapter $activeChapter · ${englishTranslation.shortLabel}",
                                style = Type.meta.copy(color = Ink.muted)
                            )
                        } else {
                            Text(
                                text = if (langMode == BibleLangMode.LUGANDA) {
                                    "Essuula $activeChapter ku ${activeBook.chapters}"
                                } else {
                                    "Chapter $activeChapter of ${activeBook.chapters} · ${englishTranslation.shortLabel}"
                                },
                                style = Type.meta.copy(color = Ink.muted)
                            )
                        }
                        Spacer(Modifier.height(18.dp))
                    }

                    if (chapterVerses.isNotEmpty()) {
                        items(chapterVerses, key = { it.key }) { verse ->
                            ReaderVerseRow(
                                verse = verse,
                                langMode = langMode,
                                fontSizeSp = fontSizeSp,
                                isBookmarked = verse.key in bookmarks,
                                highlight = HighlightColor.fromId(highlights[verse.key]),
                                note = notes[verse.key],
                                onTap = { activeVerseForSheet = verse }
                            )
                        }
                    } else if (isLoadingChapter) {
                        item {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 64.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    DancingDots(color = Ink.text)
                                    Text(
                                        text = "Loading ${activeBook.english} $activeChapter...",
                                        style = Type.meta.copy(color = Ink.muted)
                                    )
                                }
                            }
                        }
                    } else {
                        item {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(Ink.surface).grain()
                                    .padding(20.dp),
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Couldn't load ${activeBook.english} $activeChapter",
                                    style = Type.title.copy(fontSize = 17.sp)
                                )
                                Text(
                                    text = chapterError ?: "Connect to the internet once to load this chapter — it will stay cached offline automatically.",
                                    style = Type.body.copy(color = Ink.muted)
                                )
                                Tap(
                                    onClick = { retryTick++ },
                                    shape = RoundedCornerShape(50)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .background(Ink.monoSelectedBg)
                                            .padding(horizontal = 16.dp, vertical = 9.dp)
                                    ) {
                                        Text(
                                            text = "Retry",
                                            style = Type.meta.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Prev / Next chapter navigation footer
                    item {
                        Spacer(Modifier.height(22.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Tap(onClick = { stepChapter(-1) }, shape = RoundedCornerShape(50)) {
                                Row(
                                    modifier = Modifier
                                        .height(44.dp)
                                        .background(Ink.surface).grain()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 21.dp)
                                    Text(
                                        text = if (activeChapter > 1) "Ch ${activeChapter - 1}" else "Prev book",
                                        style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold)
                                    )
                                }
                            }

                            Tap(
                                onClick = {
                                    pickerBook = activeBook
                                    showPickerSheet = true
                                },
                                shape = RoundedCornerShape(50)
                            ) {
                                Text(
                                    text = "${activeBook.abbr} $activeChapter / ${activeBook.chapters}",
                                    style = Type.meta.copy(color = Ink.muted),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                )
                            }

                            Tap(onClick = { stepChapter(1) }, shape = RoundedCornerShape(50)) {
                                Row(
                                    modifier = Modifier
                                        .height(44.dp)
                                        .background(Ink.surface).grain()
                                        .padding(horizontal = 14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (activeChapter < activeBook.chapters) "Ch ${activeChapter + 1}" else "Next book",
                                        style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold)
                                    )
                                    Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.text, size = 21.dp)
                                }
                            }
                        }
                        Spacer(Modifier.height(14.dp))
                    }
                }
            }
        } else {
            // BROWSE / BOOKS / SAVED / SEARCH VIEW
            val searchResults = remember(query, langMode) { BibleData.search(query, langMode) }
            val filteredBooks = remember(testamentFilter, query) {
                val q = query.trim().lowercase()
                BibleData.books.filter { b ->
                    val matchTest = when (testamentFilter) {
                        1 -> b.oldTestament
                        2 -> !b.oldTestament
                        else -> true
                    }
                    val matchQ = q.isEmpty() ||
                        b.english.lowercase().contains(q) ||
                        b.luganda.lowercase().contains(q) ||
                        b.abbr.lowercase().contains(q)
                    matchTest && matchQ
                }
            }
            val groupedBooks = remember(filteredBooks) {
                filteredBooks.groupBy { it.category }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                contentPadding = PaddingValues(bottom = 110.dp)
            ) {
                item {
                    Spacer(Modifier.height(14.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Tap(
                                onClick = {
                                    when {
                                        query.isNotEmpty() -> query = ""
                                        browseTab != BrowseTab.BOOKS -> browseTab = BrowseTab.BOOKS
                                        else -> viewMode = BibleViewMode.READER
                                    }
                                },
                                modifier = Modifier.size(44.dp),
                                shape = CircleShape
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 30.dp)
                                }
                            }
                            Text(text = "Bible", style = Type.hero)
                        }
                        Tap(onClick = { showVersionSheet = true }, shape = RoundedCornerShape(50)) {
                            Row(
                                modifier = Modifier
                                    .height(40.dp)
                                    .background(Ink.surface2).grain()
                                    .padding(start = 16.dp, end = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp, Alignment.CenterHorizontally)
                            ) {
                                Text(
                                    text = englishTranslation.shortLabel,
                                    style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold)
                                )
                                Lc(icon = L.drawable.lucide_ic_chevron_down, tint = Ink.text, size = 18.dp)
                            }
                        }
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "English & Luganda (Bayibuli Entukuvu)",
                        style = Type.meta,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Spacer(Modifier.height(14.dp))

                    SearchPill(
                        value = query,
                        onValue = {
                            query = it
                            if (it.isNotBlank() && browseTab == BrowseTab.BOOKS) {
                                browseTab = BrowseTab.SEARCH
                            }
                        },
                        placeholder = "Jump to John 3:16 or search scripture",
                        onSubmit = {
                            val parsed = BibleApi.parseReference(query)
                            if (parsed != null) {
                                targetScrollVerse = parsed.third
                                openChapter(parsed.first.id, parsed.second)
                            }
                        }
                    )

                    Spacer(Modifier.height(12.dp))

                    BarChoices(
                        options = BrowseTab.entries.map { it.label },
                        selectedIndex = BrowseTab.entries.indexOf(browseTab),
                        onPick = { browseTab = BrowseTab.entries[it] }
                    )

                    Spacer(Modifier.height(14.dp))
                }

                when (browseTab) {
                    BrowseTab.BOOKS -> {
                        // Continue reading card
                        item {
                            Tap(
                                onClick = { openChapter(activeBook.id, activeChapter) },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(Ink.surface2).grain()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "CONTINUE READING",
                                            style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp)
                                        )
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = "${activeBook.english} $activeChapter",
                                            style = Type.title.copy(fontSize = 18.sp)
                                        )
                                        Text(text = activeBook.luganda, style = Type.meta)
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(38.dp)
                                            .clip(CircleShape)
                                            .background(Ink.monoSelectedBg),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.monoSelectedFg, size = 23.dp)
                                    }
                                }
                            }
                            Spacer(Modifier.height(14.dp))
                        }

                        // Recent chapters horizontal chips
                        if (recentChapters.isNotEmpty()) {
                            item {
                                Text(
                                    text = "RECENT",
                                    style = Type.overline.copy(fontSize = 10.sp),
                                    modifier = Modifier.padding(bottom = 8.dp)
                                )
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState())
                                        .padding(bottom = 16.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    recentChapters.forEach { (bookId, ch) ->
                                        val b = BibleData.bookById(bookId) ?: return@forEach
                                        Tap(onClick = { openChapter(b.id, ch) }, shape = RoundedCornerShape(50)) {
                                            Box(
                                                modifier = Modifier
                                                    .background(Ink.surface).grain()
                                                    .padding(horizontal = 14.dp, vertical = 8.dp)
                                            ) {
                                                Text(
                                                    text = "${b.abbr} $ch",
                                                    style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        // Testament filter pills
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                listOf("All (66)", "Old (39)", "New (27)").forEachIndexed { idx, label ->
                                    val on = testamentFilter == idx
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(50))
                                            .background(if (on) Ink.monoSelectedBg else Ink.surface)
                                            .clickable { testamentFilter = idx }
                                            .padding(horizontal = 10.dp, vertical = 10.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = label,
                                            style = Type.meta.copy(
                                                color = if (on) Ink.monoSelectedFg else Ink.muted,
                                                fontWeight = FontWeight.SemiBold
                                            ),
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }

                        // Grouped books by category
                        groupedBooks.forEach { (category, booksInCat) ->
                            item(key = "cat_${category.name}") {
                                Text(
                                    text = (if (langMode == BibleLangMode.LUGANDA) category.lugandaLabel else category.label).uppercase(),
                                    style = Type.overline.copy(color = Ink.faint, fontSize = 11.sp),
                                    modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)
                                )
                            }
                            items(booksInCat, key = { it.id }) { book ->
                                val hasSample = remember(book.id) { BibleData.availableChaptersForBook(book.id).isNotEmpty() }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(bottom = 8.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Ink.surface).grain()
                                        .clickable {
                                            pickerBook = book
                                            showPickerSheet = true
                                        }
                                        .padding(horizontal = 14.dp, vertical = 13.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(width = 42.dp, height = 34.dp)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(Ink.surface2).grain(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = book.abbr,
                                            style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
                                        )
                                    }
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Text(text = book.english, style = Type.title.copy(fontSize = 15.sp))
                                            if (hasSample) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(6.dp)
                                                        .clip(CircleShape)
                                                        .background(Ink.accent)
                                                )
                                            }
                                        }
                                        Text(text = book.luganda, style = Type.meta)
                                    }
                                    Text(text = "${book.chapters} ch", style = Type.meta.copy(color = Ink.faint))
                                    Spacer(Modifier.width(6.dp))
                                    Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.muted, size = 21.dp)
                                }
                            }
                        }
                    }

                    BrowseTab.SAVED -> {
                        item {
                            Row(
                                modifier = Modifier.padding(bottom = 14.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                SavedFilter.entries.forEach { f ->
                                    val on = savedFilter == f
                                    val count = when (f) {
                                        SavedFilter.BOOKMARKS -> bookmarks.size
                                        SavedFilter.HIGHLIGHTS -> highlights.size
                                        SavedFilter.NOTES -> notes.size
                                    }
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .background(if (on) Ink.monoSelectedBg else Ink.surface)
                                            .clickable { savedFilter = f }
                                            .padding(horizontal = 13.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = "${f.label} ($count)",
                                            style = Type.meta.copy(
                                                color = if (on) Ink.monoSelectedFg else Ink.muted,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                        )
                                    }
                                }
                            }
                        }

                        val savedKeys = when (savedFilter) {
                            SavedFilter.BOOKMARKS -> bookmarks.toList()
                            SavedFilter.HIGHLIGHTS -> highlights.keys.toList()
                            SavedFilter.NOTES -> notes.keys.toList()
                        }
                        val savedVerses = savedKeys.mapNotNull { BibleData.verseByKey(it) }

                        if (savedVerses.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Ink.surface).grain()
                                        .padding(20.dp)
                                ) {
                                    Text(
                                        text = "No ${savedFilter.label.lowercase()} yet. Tap any verse while reading to bookmark, highlight, or add a personal note.",
                                        style = Type.body.copy(color = Ink.muted)
                                    )
                                }
                            }
                        } else {
                            items(savedVerses, key = { "saved_${it.key}" }) { v ->
                                SearchVerseCard(
                                    verse = v,
                                    langMode = langMode,
                                    highlight = HighlightColor.fromId(highlights[v.key]),
                                    note = notes[v.key],
                                    onClick = { openChapter(v.bookId, v.chapter) }
                                )
                            }
                        }
                    }

                    BrowseTab.SEARCH -> {
                        val parsedRef = BibleApi.parseReference(query)
                        if (parsedRef != null) {
                            item(key = "ref_jump") {
                                val (refBook, refCh, refV) = parsedRef
                                val label = if (refV != null) "${refBook.english} $refCh:$refV" else "${refBook.english} $refCh"
                                Tap(
                                    onClick = {
                                        targetScrollVerse = refV
                                        openChapter(refBook.id, refCh)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp)
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .background(Ink.monoSelectedBg)
                                            .padding(horizontal = 16.dp, vertical = 14.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("OPEN SCRIPTURE", style = Type.overline.copy(color = Ink.monoSelectedFg.copy(alpha = 0.7f), fontSize = 10.sp))
                                            Text(label, style = Type.title.copy(color = Ink.monoSelectedFg, fontSize = 16.sp))
                                        }
                                        Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.monoSelectedFg, size = 23.dp)
                                    }
                                }
                            }
                        }
                        item {
                            Text(
                                text = if (query.isBlank()) "KEY PASSAGES" else "${searchResults.size} MATCH${if (searchResults.size == 1) "" else "ES"}",
                                style = Type.overline,
                                modifier = Modifier.padding(bottom = 10.dp)
                            )
                        }
                        if (searchResults.isEmpty()) {
                            item {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(Ink.surface).grain()
                                        .padding(20.dp)
                                ) {
                                    Text(
                                        text = "No scripture matches for \"$query\". Try searching a book name like Psalms, John, or a word like faith or mukama.",
                                        style = Type.body.copy(color = Ink.muted)
                                    )
                                }
                            }
                        } else {
                            items(searchResults, key = { "sr_${it.key}" }) { v ->
                                SearchVerseCard(
                                    verse = v,
                                    langMode = langMode,
                                    highlight = HighlightColor.fromId(highlights[v.key]),
                                    note = notes[v.key],
                                    onClick = { openChapter(v.bookId, v.chapter) }
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Book & Chapter Picker BottomSheet
    if (showPickerSheet) {
        BookChapterPickerSheet(
            initialBook = pickerBook,
            activeBookId = activeBook.id,
            activeChapter = activeChapter,
            onDismiss = {
                showPickerSheet = false
                pickerBook = null
            },
            onSelectChapter = { bookId, ch -> openChapter(bookId, ch) },
            onOpenTextSettings = {
                showPickerSheet = false
                showTextSettings = true
            }
        )
    }

    // English Bible Version Picker Sheet (100% width)
    if (showVersionSheet) {
        BottomSheet(
            title = "English Bible",
            subtitle = "Choose your preferred translation",
            onDismiss = { showVersionSheet = false },
            contentPadding = 16.dp
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                EnglishBibleTranslation.entries.forEach { tr ->
                    val active = tr == englishTranslation
                    Tap(
                        onClick = {
                            englishTranslation = tr
                            BibleApi.saveEnglishTranslation(context, tr)
                            showVersionSheet = false
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(if (active) Ink.accent.copy(alpha = 0.08f) else Color.Transparent)
                                .padding(horizontal = 12.dp, vertical = 14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            Box(
                                modifier = Modifier.size(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                if (active) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(Ink.accent.copy(alpha = 0.16f)),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Lc(
                                            icon = L.drawable.lucide_ic_check,
                                            tint = Ink.accent,
                                            size = 15.dp
                                        )
                                    }
                                }
                            }
                            Text(
                                text = tr.label,
                                style = Type.body.copy(
                                    color = if (active) Ink.accent else Ink.text,
                                    fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                    fontSize = 15.5.sp
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = tr.shortLabel,
                                style = Type.meta.copy(
                                    color = if (active) Ink.accent else Ink.faint,
                                    fontWeight = FontWeight.SemiBold,
                                    fontSize = 12.sp
                                )
                            )
                        }
                    }
                }
            }
        }
    }

    // Aa Text Size Sheet
    if (showTextSettings) {
        BottomSheet(
            title = "Reading Display",
            onDismiss = { showTextSettings = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Text(
                    text = "Text Size · ${fontSizeSp.toInt()}sp",
                    style = Type.overline
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Tap(
                        onClick = {
                            fontSizeSp = (fontSizeSp - 1f).coerceAtLeast(13f)
                            store.fontSizeSp = fontSizeSp
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(Ink.surface2).grain(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("A−", style = Type.title.copy(fontSize = 16.sp))
                        }
                    }
                    Tap(
                        onClick = {
                            fontSizeSp = 16f
                            store.fontSizeSp = fontSizeSp
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(Ink.surface).grain(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("Reset", style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
                        }
                    }
                    Tap(
                        onClick = {
                            fontSizeSp = (fontSizeSp + 1f).coerceAtMost(24f)
                            store.fontSizeSp = fontSizeSp
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .background(Ink.surface2).grain(),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("A+", style = Type.title.copy(fontSize = 19.sp))
                        }
                    }
                }

                Text("Language", style = Type.overline)
                BarChoices(
                    options = BibleLangMode.entries.map { it.label },
                    selectedIndex = BibleLangMode.entries.indexOf(langMode),
                    onPick = { langMode = BibleLangMode.entries[it] }
                )

                Text(
                    "English Translation · ${englishTranslation.label}",
                    style = Type.overline
                )
                val enEntries = EnglishBibleTranslation.entries
                val enRow1 = enEntries.take(3)
                val enRow2 = enEntries.drop(3)
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    BarChoices(
                        options = enRow1.map { it.shortLabel },
                        selectedIndex = enRow1.indexOf(englishTranslation),
                        onPick = {
                            val picked = enRow1[it]
                            englishTranslation = picked
                            BibleApi.saveEnglishTranslation(context, picked)
                        }
                    )
                    if (enRow2.isNotEmpty()) {
                        BarChoices(
                            options = enRow2.map { it.shortLabel },
                            selectedIndex = enRow2.indexOf(englishTranslation),
                            onPick = {
                                val picked = enRow2[it]
                                englishTranslation = picked
                                BibleApi.saveEnglishTranslation(context, picked)
                            }
                        )
                    }
                }

                val dlProg = bookDownloadProgress
                Tap(
                    onClick = {
                        if (dlProg == null) {
                            scope.launch {
                                val includeLg = langMode == BibleLangMode.BOTH || langMode == BibleLangMode.LUGANDA
                                bookDownloadProgress = 0 to activeBook.chapters
                                val saved = BibleApi.downloadBookOffline(
                                    context = context,
                                    book = activeBook,
                                    englishTranslation = englishTranslation,
                                    includeLuganda = includeLg
                                ) { done, total ->
                                    bookDownloadProgress = done to total
                                }
                                bookDownloadProgress = null
                                cachedCount = BibleApi.cachedChapterCount(context)
                                Toast.makeText(context, "Saved $saved chapters of ${activeBook.english} offline", Toast.LENGTH_SHORT).show()
                            }
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(46.dp)
                            .background(Ink.surface2).grain()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = if (dlProg != null) "Downloading ${activeBook.english} (${dlProg.first}/${dlProg.second})..."
                            else "Save ${activeBook.english} offline · $cachedCount cached",
                            style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.surface).grain()
                        .padding(14.dp)
                ) {
                    Text(
                        text = "The Lord is my shepherd; I shall not want.",
                        style = Type.body.copy(
                            color = Ink.text,
                            fontSize = fontSizeSp.sp,
                            lineHeight = (fontSizeSp * 1.48f).sp
                        )
                    )
                }
            }
        }
    }

    // Verse Actions Sheet (Highlight, Bookmark, Copy, Share, Note)
    val sheetVerse = activeVerseForSheet
    if (sheetVerse != null) {
        var noteDraft by remember(sheetVerse.key) { mutableStateOf(notes[sheetVerse.key] ?: "") }
        val isBookmarked = sheetVerse.key in bookmarks
        val activeHighlightId = highlights[sheetVerse.key]

        BottomSheet(
            title = sheetVerse.reference(langMode),
            onDismiss = { activeVerseForSheet = null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Text(
                    text = if (langMode == BibleLangMode.LUGANDA) sheetVerse.luganda else sheetVerse.english,
                    style = Type.body.copy(color = Ink.muted, fontSize = 14.sp),
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )

                // Highlight swatches
                Text("HIGHLIGHT", style = Type.overline.copy(fontSize = 10.sp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HighlightColor.entries.forEach { hc ->
                        val selected = activeHighlightId == hc.id
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color(hc.colorHex).copy(alpha = if (selected) 1f else 0.72f))
                                .clickable {
                                    highlights = store.setHighlight(sheetVerse.key, if (selected) null else hc.id)
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            if (selected) {
                                Lc(icon = L.drawable.lucide_ic_check, tint = Color.Black, size = 22.dp)
                            }
                        }
                    }
                    if (activeHighlightId != null) {
                        Tap(
                            onClick = { highlights = store.setHighlight(sheetVerse.key, null) },
                            shape = RoundedCornerShape(50)
                        ) {
                            Box(
                                modifier = Modifier
                                    .height(38.dp)
                                    .background(Ink.surface2).grain()
                                    .padding(horizontal = 12.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text("Clear", style = Type.meta.copy(color = Ink.text))
                            }
                        }
                    }
                }

                // Bookmark / Copy / Share row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    VerseActionButton(
                        icon = L.drawable.lucide_ic_bookmark,
                        label = if (isBookmarked) "Saved" else "Bookmark",
                        active = isBookmarked,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            bookmarks = store.toggleBookmark(sheetVerse.key)
                        }
                    )
                    VerseActionButton(
                        icon = L.drawable.lucide_ic_copy,
                        label = "Copy",
                        active = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                            cb.setPrimaryClip(ClipData.newPlainText("Scripture", sheetVerse.formattedShareText(langMode)))
                            Toast.makeText(context, "Verse copied", Toast.LENGTH_SHORT).show()
                        }
                    )
                    VerseActionButton(
                        icon = L.drawable.lucide_ic_share_2,
                        label = "Share",
                        active = false,
                        modifier = Modifier.weight(1f),
                        onClick = {
                            val intent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, sheetVerse.formattedShareText(langMode))
                            }
                            context.startActivity(Intent.createChooser(intent, "Share scripture"))
                        }
                    )
                }

                // Personal note
                Text("PERSONAL NOTE", style = Type.overline.copy(fontSize = 10.sp))
                Field(
                    value = noteDraft,
                    onValue = { noteDraft = it },
                    placeholder = "Write a thought or prayer on this verse...",
                    leading = L.drawable.lucide_ic_pencil,
                    onSubmit = {
                        notes = store.setNote(sheetVerse.key, noteDraft)
                        Toast.makeText(context, "Note saved", Toast.LENGTH_SHORT).show()
                    }
                )
                Tap(
                    onClick = {
                        notes = store.setNote(sheetVerse.key, noteDraft)
                        Toast.makeText(context, if (noteDraft.isBlank()) "Note cleared" else "Note saved", Toast.LENGTH_SHORT).show()
                        activeVerseForSheet = null
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(Ink.monoSelectedBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Save Note",
                            style = Type.label.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ReaderVerseRow(
    verse: BibleVerse,
    langMode: BibleLangMode,
    fontSizeSp: Float,
    isBookmarked: Boolean,
    highlight: HighlightColor?,
    note: String?,
    onTap: () -> Unit
) {
    val bg = when {
        highlight != null -> Color(highlight.colorHex).copy(alpha = 0.16f)
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 3.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(bg)
            .clickable { onTap() }
            .padding(horizontal = if (highlight != null) 10.dp else 2.dp, vertical = 7.dp)
    ) {
        if (langMode == BibleLangMode.BOTH || langMode == BibleLangMode.ENGLISH) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "${verse.verse}",
                    style = Type.meta.copy(
                        color = Ink.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    modifier = Modifier.padding(top = 1.dp, end = 9.dp)
                )
                Text(
                    text = verse.english,
                    style = Type.body.copy(
                        color = Ink.text,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.48f).sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                if (isBookmarked) {
                    Lc(
                        icon = L.drawable.lucide_ic_bookmark,
                        tint = Ink.accent,
                        size = 14.dp,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
            }
        }

        if (langMode == BibleLangMode.BOTH) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = verse.luganda,
                style = Type.body.copy(
                    color = Ink.muted,
                    fontSize = (fontSizeSp - 1f).coerceAtLeast(13f).sp,
                    lineHeight = (fontSizeSp * 1.42f).sp
                ),
                modifier = Modifier.padding(start = 25.dp)
            )
        } else if (langMode == BibleLangMode.LUGANDA) {
            Row(verticalAlignment = Alignment.Top) {
                Text(
                    text = "${verse.verse}",
                    style = Type.meta.copy(
                        color = Ink.accent,
                        fontWeight = FontWeight.Bold,
                        fontSize = 17.sp
                    ),
                    modifier = Modifier.padding(top = 1.dp, end = 9.dp)
                )
                Text(
                    text = verse.luganda,
                    style = Type.body.copy(
                        color = Ink.text,
                        fontSize = fontSizeSp.sp,
                        lineHeight = (fontSizeSp * 1.48f).sp
                    ),
                    modifier = Modifier.weight(1f)
                )
                if (isBookmarked) {
                    Lc(
                        icon = L.drawable.lucide_ic_bookmark,
                        tint = Ink.accent,
                        size = 14.dp,
                        modifier = Modifier.padding(start = 6.dp, top = 4.dp)
                    )
                }
            }
        }

        if (!note.isNullOrBlank()) {
            Spacer(Modifier.height(6.dp))
            Row(
                modifier = Modifier
                    .padding(start = 18.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(Ink.surface).grain()
                    .padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Lc(icon = L.drawable.lucide_ic_pencil, tint = Ink.accent, size = 16.dp)
                Text(
                    text = note,
                    style = Type.meta.copy(color = Ink.text, fontStyle = FontStyle.Italic),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun SearchVerseCard(
    verse: BibleVerse,
    langMode: BibleLangMode,
    highlight: HighlightColor?,
    note: String?,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 10.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(
                if (highlight != null) Color(highlight.colorHex).copy(alpha = 0.14f) else Ink.surface
            )
            .clickable { onClick() }
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = verse.reference(langMode),
                style = Type.overline.copy(color = Ink.accent, fontSize = 11.sp)
            )
            Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.muted, size = 20.dp)
        }
        if (langMode == BibleLangMode.BOTH || langMode == BibleLangMode.ENGLISH) {
            Spacer(Modifier.height(7.dp))
            Text(text = verse.english, style = Type.body.copy(color = Ink.text, fontSize = 15.sp, lineHeight = 22.sp))
        }
        if (langMode == BibleLangMode.BOTH) {
            HorizontalDivider(
                color = Ink.text.copy(alpha = 0.08f),
                thickness = 0.5.dp,
                modifier = Modifier.padding(vertical = 8.dp)
            )
        }
        if (langMode == BibleLangMode.BOTH || langMode == BibleLangMode.LUGANDA) {
            if (langMode == BibleLangMode.LUGANDA) Spacer(Modifier.height(7.dp))
            Text(text = verse.luganda, style = Type.body.copy(color = Ink.muted, fontSize = 14.sp, lineHeight = 21.sp))
        }
        if (!note.isNullOrBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Note: $note",
                style = Type.meta.copy(color = Ink.text, fontStyle = FontStyle.Italic),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun VerseActionButton(
    icon: Int,
    label: String,
    active: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = RoundedCornerShape(50)
    val outlineColor = if (active) Ink.accent else Ink.text.copy(alpha = 0.30f)
    val contentColor = if (active) Ink.accent else Ink.text
    Tap(onClick = onClick, shape = shape, modifier = modifier) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, outlineColor, shape)
                .padding(vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Lc(
                icon = icon,
                tint = contentColor,
                size = 18.dp
            )
            Text(
                text = label,
                style = Type.meta.copy(
                    color = contentColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            )
        }
    }
}

@Composable
private fun BookChapterPickerSheet(
    initialBook: BibleBook?,
    activeBookId: String,
    activeChapter: Int,
    onDismiss: () -> Unit,
    onSelectChapter: (String, Int) -> Unit,
    onOpenTextSettings: () -> Unit
) {
    var selectedBook by remember { mutableStateOf(initialBook) }
    var search by remember { mutableStateOf("") }
    var testament by remember { mutableStateOf(if (initialBook?.oldTestament == false) 1 else 0) } // 0 = Old, 1 = New

    val title = selectedBook?.english ?: "Select Book"
    val subtitle = selectedBook?.luganda

    BottomSheet(
        title = title,
        subtitle = subtitle,
        centerTitle = selectedBook != null,
        leading = if (selectedBook != null) {
            {
                Tap(onClick = { selectedBook = null }, shape = CircleShape) {
                    Box(
                        modifier = Modifier
                            .size(42.dp)
                            .background(Ink.surface2).grain(),
                        contentAlignment = Alignment.Center
                    ) {
                        Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 28.dp)
                    }
                }
            }
        } else null,
        trailing = {
            Tap(onClick = onOpenTextSettings, shape = CircleShape) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .background(Ink.surface2).grain(),
                    contentAlignment = Alignment.Center
                ) {
                    Text("Aa", style = Type.meta.copy(color = Ink.text, fontSize = 16.sp, fontWeight = FontWeight.Bold))
                }
            }
        },
        onDismiss = onDismiss
    ) {
        val currentBook = selectedBook
        if (currentBook != null) {
            val bundledChapters = remember(currentBook.id) { BibleData.availableChaptersForBook(currentBook.id) }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "${currentBook.chapters} chapters",
                        style = Type.meta.copy(fontSize = 14.5.sp, color = Ink.muted)
                    )
                    Tap(onClick = { selectedBook = null }, shape = RoundedCornerShape(50)) {
                        Row(
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Ink.text, size = 23.dp)
                            Text(
                                text = "Browse All 66 Books",
                                style = Type.meta.copy(color = Ink.text, fontSize = 14.5.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                val rows = (1..currentBook.chapters).chunked(5)
                rows.forEach { row ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        row.forEach { ch ->
                            val isCurrent = currentBook.id == activeBookId && ch == activeChapter
                            val hasContent = ch in bundledChapters
                            Tap(
                                onClick = { onSelectChapter(currentBook.id, ch) },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(44.dp)
                                        .background(if (isCurrent) Ink.monoSelectedBg else Ink.surface),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = "$ch",
                                        style = Type.label.copy(
                                            color = if (isCurrent) Ink.monoSelectedFg else Ink.text,
                                            fontWeight = if (isCurrent || hasContent) FontWeight.Bold else FontWeight.Normal
                                        )
                                    )
                                    if (hasContent && !isCurrent) {
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.BottomCenter)
                                                .padding(bottom = 5.dp)
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(Ink.accent)
                                        )
                                    }
                                }
                            }
                        }
                        repeat(5 - row.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                }
            }
        } else {
            val q = search.trim().lowercase()
            val books = BibleData.books.filter { b ->
                val matchT = if (q.isNotEmpty()) true else (if (testament == 0) b.oldTestament else !b.oldTestament)
                val matchQ = q.isEmpty() ||
                    b.english.lowercase().contains(q) ||
                    b.luganda.lowercase().contains(q) ||
                    b.abbr.lowercase().contains(q)
                matchT && matchQ
            }
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SearchPill(
                    value = search,
                    onValue = { search = it },
                    placeholder = "Filter books..."
                )
                if (q.isEmpty()) {
                    BarChoices(
                        options = listOf("Old Testament (39)", "New Testament (27)"),
                        selectedIndex = testament,
                        onPick = { testament = it }
                    )
                }
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                val rows = books.chunked(2)
                rows.forEach { pair ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        pair.forEach { b ->
                            val isCurrent = b.id == activeBookId
                            Tap(
                                onClick = { selectedBook = b },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .background(if (isCurrent) Ink.monoSelectedBg else Ink.surface)
                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                ) {
                                    Text(
                                        text = b.english,
                                        style = Type.label.copy(
                                            color = if (isCurrent) Ink.monoSelectedFg else Ink.text,
                                            fontWeight = FontWeight.SemiBold
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${b.luganda} · ${b.chapters} ch",
                                        style = Type.meta.copy(
                                            color = if (isCurrent) Ink.monoSelectedFg.copy(alpha = 0.72f) else Ink.muted,
                                            fontSize = 11.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                        if (pair.size == 1) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
                }
            }
        }
    }
}
