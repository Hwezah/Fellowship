package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.downloads.ActiveDownload
import com.fellowship.app.downloads.DownloadHelper
import com.fellowship.app.downloads.FinishedDownload
import com.fellowship.app.downloads.formatBytes
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.ProgressRing
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.*
import kotlinx.coroutines.delay

@Composable
fun LibraryScreen(
    messages: List<MessageItem>,
    downloadedIds: Set<String>,
    joinedCards: Boolean,
    onOpenMessage: (MessageItem) -> Unit,
    onDownloadOrShare: (MessageItem) -> Unit
) {
    val context = LocalContext.current
    var filter by remember { mutableStateOf("All") }
    val activeDownloads by DownloadHelper.active.collectAsState()
    val finishedDownloads by DownloadHelper.finished.collectAsState()
    var activeOptions by remember { mutableStateOf<ActiveDownload?>(null) }
    var finishedOptions by remember { mutableStateOf<FinishedDownload?>(null) }

    LaunchedEffect(Unit) {
        while (true) {
            DownloadHelper.refresh(context)
            delay(1500L)
        }
    }

    val shown = remember(messages, downloadedIds, filter) {
        if (filter == "Saved") messages.filter { downloadedIds.contains(it.id) } else messages
    }

    Box(Modifier.fillMaxSize()) {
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
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    listOf(
                        "All" to "All messages",
                        "Saved" to "Saved (${downloadedIds.size})",
                        "Downloads" to "Downloads${if (activeDownloads.isNotEmpty()) " (${activeDownloads.size})" else ""}"
                    ).forEach { (key, label) ->
                        val on = filter == key
                        Tap(onClick = { filter = key }, shape = RoundedCornerShape(50)) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .background(if (on) Ink.monoSelectedBg else Ink.text.copy(alpha = if (Ink.isDark) 0.08f else 0.06f))
                                    .padding(horizontal = 16.dp, vertical = 9.dp)
                            ) {
                                Text(
                                    text = label,
                                    style = Type.meta.copy(
                                        color = if (on) Ink.monoSelectedFg else Ink.text,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(18.dp))
            }

            if (filter == "Downloads") {
                if (activeDownloads.isNotEmpty()) {
                    item {
                        Text("DOWNLOADING", style = Type.overline, modifier = Modifier.padding(bottom = 8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(bottom = 12.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DownloadBulkBtn("Pause All", R.drawable.ic_pause_bars) { DownloadHelper.pauseAll() }
                            DownloadBulkBtn("Resume All", L.drawable.lucide_ic_play) { DownloadHelper.resumeAll() }
                            DownloadBulkBtn("Clear All", L.drawable.lucide_ic_trash_2) { DownloadHelper.clearActive(context) }
                        }
                    }
                    items(activeDownloads, key = { it.id }) { row ->
                        val pct = (row.progress * 100f).toInt().coerceIn(0, 100)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Ink.surface)
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProgressRing(progress = row.progress, size = 28.dp, strokeWidth = 3.dp, color = Ink.download)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(row.title, style = Type.label.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(
                                    row.error ?: "${if (row.paused) "Paused" else "Downloading"} · $pct% · ${row.format.ext.uppercase()}" +
                                        if (row.totalBytes > 0L) " · ${formatBytes(row.downloadedBytes)} / ${formatBytes(row.totalBytes)}" else "",
                                    style = Type.meta.copy(color = if (row.error != null) Ink.warn else Ink.faint, fontSize = 12.sp),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(4.dp))
                            Tap(onClick = { DownloadHelper.togglePause(row.id) }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(if (row.paused) L.drawable.lucide_ic_play else R.drawable.ic_pause_bars, tint = Ink.text, size = 18.dp)
                                }
                            }
                            Tap(onClick = { activeOptions = row }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(L.drawable.lucide_ic_ellipsis_vertical, tint = Ink.muted, size = 18.dp)
                                }
                            }
                            Tap(onClick = { DownloadHelper.cancel(context, row.id) }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(L.drawable.lucide_ic_x, tint = Ink.muted, size = 18.dp)
                                }
                            }
                        }
                    }
                }

                if (finishedDownloads.isNotEmpty()) {
                    item {
                        Spacer(Modifier.height(10.dp))
                        Text("FINISHED", style = Type.overline, modifier = Modifier.padding(bottom = 10.dp))
                    }
                    items(finishedDownloads, key = { it.file.absolutePath }) { f ->
                        val icon = when (f.ext.lowercase()) {
                            "mp4", "mkv", "webm" -> L.drawable.lucide_ic_film
                            "mp3", "m4a" -> L.drawable.lucide_ic_music
                            "txt" -> L.drawable.lucide_ic_file_text
                            else -> R.drawable.ic_arrow_up_right
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 10.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(Ink.surface)
                                .clickable { DownloadHelper.openFinished(context, f) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier.size(36.dp).clip(RoundedCornerShape(8.dp)).background(Ink.text.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Lc(icon, tint = Ink.download, size = 18.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(f.name, style = Type.label.copy(fontWeight = FontWeight.SemiBold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text("${f.ext} · ${formatBytes(f.sizeBytes)}", style = Type.meta.copy(color = Ink.faint, fontSize = 12.sp))
                            }
                            Tap(onClick = { finishedOptions = f }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(L.drawable.lucide_ic_ellipsis_vertical, tint = Ink.muted, size = 18.dp)
                                }
                            }
                        }
                    }
                }

                if (activeDownloads.isEmpty() && finishedDownloads.isEmpty()) {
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
                                text = "No downloads yet. Tap the green download icon on any message to save video, audio, or notes here.",
                                style = Type.body
                            )
                        }
                    }
                }
            } else if (shown.isEmpty()) {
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
                            .padding(horizontal = 14.dp, vertical = if (joinedCards) 18.dp else 12.dp)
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

        activeOptions?.let { row ->
            BottomSheet(title = row.title, onDismiss = { activeOptions = null }) {
                SheetAction(
                    label = if (row.paused) "Resume download" else "Pause download",
                    icon = if (row.paused) L.drawable.lucide_ic_play else R.drawable.ic_pause_bars,
                    onClick = { DownloadHelper.togglePause(row.id); activeOptions = null }
                )
                SheetAction(
                    label = "Cancel & remove",
                    icon = L.drawable.lucide_ic_trash_2,
                    tint = Ink.danger,
                    onClick = { DownloadHelper.cancel(context, row.id); activeOptions = null }
                )
            }
        }

        finishedOptions?.let { f ->
            BottomSheet(title = f.name, onDismiss = { finishedOptions = null }) {
                SheetAction(
                    label = "Open file",
                    icon = L.drawable.lucide_ic_play,
                    tint = Ink.download,
                    onClick = { DownloadHelper.openFinished(context, f); finishedOptions = null }
                )
                SheetAction(
                    label = "Share",
                    icon = L.drawable.lucide_ic_share_2,
                    onClick = { DownloadHelper.shareFinished(context, f); finishedOptions = null }
                )
                SheetAction(
                    label = "Delete file",
                    icon = L.drawable.lucide_ic_trash_2,
                    tint = Ink.danger,
                    onClick = { DownloadHelper.deleteFinished(context, f.file); finishedOptions = null }
                )
            }
        }
    }
}

@Composable
private fun DownloadBulkBtn(label: String, icon: Int, onClick: () -> Unit) {
    Tap(onClick = onClick, shape = RoundedCornerShape(8.dp)) {
        Row(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Ink.text.copy(alpha = if (Ink.isDark) 0.08f else 0.06f))
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Lc(icon, tint = Ink.text, size = 14.dp)
            Spacer(Modifier.width(6.dp))
            Text(label, style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.Medium, fontSize = 12.sp))
        }
    }
}
