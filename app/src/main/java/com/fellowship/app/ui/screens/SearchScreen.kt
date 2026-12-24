package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fellowship.app.model.BibleData
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.SearchPill
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.*

@Composable
fun SearchScreen(
    messages: List<MessageItem>,
    bibleLang: BibleLangMode,
    onOpenMessage: (MessageItem) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim().lowercase()

    val matchedMessages = remember(q, messages) {
        if (q.isEmpty()) messages
        else messages.filter {
            it.title.lowercase().contains(q) ||
                it.speaker.lowercase().contains(q) ||
                it.description.lowercase().contains(q)
        }
    }
    val matchedVerses = remember(q, bibleLang) {
        if (q.isEmpty()) emptyList()
        else BibleData.search(q, bibleLang)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text(text = "Search", style = Type.hero)
            Spacer(Modifier.height(14.dp))
            SearchPill(
                value = query,
                onValue = { query = it },
                placeholder = "Search messages, English or Luganda"
            )
            Spacer(Modifier.height(20.dp))
        }

        if (matchedMessages.isNotEmpty()) {
            item {
                Text("MESSAGES", style = Type.overline, modifier = Modifier.padding(bottom = 10.dp))
            }
            items(matchedMessages, key = { it.id }) { item ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ink.surface).grain()
                        .clickable { onOpenMessage(item) }
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(Modifier.width(106.dp)) {
                        VideoThumbnailCard(
                            thumbnailRes = item.thumbnailRes,
                            playButtonSize = 30.dp,
                            cornerRadius = 8.dp,
                            onClick = { onOpenMessage(item) }
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(item.title, style = Type.title.copy(fontSize = 15.sp), maxLines = 2, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.height(4.dp))
                        Text("${item.speaker} · ${item.date}", style = Type.meta.copy(fontSize = 12.sp))
                    }
                }
            }
        }

        if (matchedVerses.isNotEmpty()) {
            item {
                Spacer(Modifier.height(12.dp))
                Text("SCRIPTURE", style = Type.overline, modifier = Modifier.padding(bottom = 10.dp))
            }
            items(matchedVerses) { v ->
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ink.surface).grain()
                        .padding(14.dp)
                ) {
                    Text("${v.bookEnglish} / ${v.bookLuganda} ${v.chapter}:${v.verse}", style = Type.overline.copy(color = Ink.accent))
                    Spacer(Modifier.height(6.dp))
                    Text(v.english, style = Type.body.copy(color = Ink.text, fontSize = 14.sp))
                    Spacer(Modifier.height(4.dp))
                    Text(v.luganda, style = Type.meta)
                }
            }
        }

        item { Spacer(Modifier.height(26.dp)) }
    }
}
