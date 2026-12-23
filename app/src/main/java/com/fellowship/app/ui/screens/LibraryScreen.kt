package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.*

@Composable
fun LibraryScreen(
    messages: List<MessageItem>,
    downloadedIds: Set<String>,
    joinedCards: Boolean,
    onOpenMessage: (MessageItem) -> Unit,
    onDownloadOrShare: (MessageItem) -> Unit
) {
    var filter by remember { mutableStateOf("All") }
    val shown = remember(messages, downloadedIds, filter) {
        if (filter == "Saved") messages.filter { downloadedIds.contains(it.id) } else messages
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp)
    ) {
        item {
            Spacer(Modifier.height(14.dp))
            Text(text = "Library", style = Type.hero)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "${messages.size} messages · ${downloadedIds.size} saved offline",
                style = Type.meta
            )
            Spacer(Modifier.height(14.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("All", "Saved").forEach { tab ->
                    val on = filter == tab
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (on) Ink.monoSelectedBg else Ink.surface2)
                            .clickable { filter = tab }
                            .padding(horizontal = 16.dp, vertical = 9.dp)
                    ) {
                        Text(
                            text = if (tab == "Saved") "Saved (${downloadedIds.size})" else "All messages",
                            style = Type.meta.copy(
                                color = if (on) Ink.monoSelectedFg else Ink.text,
                                fontWeight = FontWeight.SemiBold
                            )
                        )
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
        }

        if (shown.isEmpty()) {
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ink.surface)
                        .padding(22.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No saved messages yet. Tap the green download icon on any message to save it here.",
                        style = Type.body
                    )
                }
            }
        } else {
            itemsIndexed(shown, key = { _, it -> it.id }) { index, item ->
                val saved = downloadedIds.contains(item.id)
                val shape = if (joinedCards) {
                    when {
                        shown.size == 1 -> RoundedCornerShape(18.dp)
                        index == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                        index == shown.lastIndex -> RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                        else -> RoundedCornerShape(0.dp)
                    }
                } else RoundedCornerShape(14.dp)

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = if (joinedCards) 0.dp else 12.dp)
                        .clip(shape)
                        .background(Ink.surface)
                        .clickable { onOpenMessage(item) }
                        .padding(horizontal = 14.dp, vertical = if (joinedCards) 20.dp else 12.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(modifier = Modifier.width(128.dp)) {
                            VideoThumbnailCard(
                                thumbnailRes = item.thumbnailRes,
                                playButtonSize = 34.dp,
                                cornerRadius = 10.dp,
                                onClick = { onOpenMessage(item) }
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = Type.title.copy(fontSize = 15.sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(Modifier.height(6.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = "${item.date} | ${item.duration}",
                                    style = Type.meta.copy(fontSize = 12.sp),
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Tap(onClick = { onDownloadOrShare(item) }, modifier = Modifier.size(30.dp)) {
                                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Lc(
                                            icon = if (saved) L.drawable.lucide_ic_check else R.drawable.ic_download_tray,
                                            tint = Ink.download,
                                            size = 20.dp
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                if (joinedCards && index < shown.lastIndex) {
                    HorizontalDivider(color = Ink.text.copy(alpha = 0.08f), thickness = 0.5.dp)
                }
            }
        }

        item { Spacer(Modifier.height(26.dp)) }
    }
}
