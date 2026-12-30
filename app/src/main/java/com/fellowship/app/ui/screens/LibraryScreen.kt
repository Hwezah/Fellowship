package com.fellowship.app.ui.screens

import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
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
import com.fellowship.app.model.AdminLock
import com.fellowship.app.model.AudienceGroups
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.BarChoices
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.CloudPhotoImage
import com.fellowship.app.ui.components.InlineMessagePlayer
import com.fellowship.app.ui.components.InlineMessageSlot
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
    largeCards: Boolean = true,
    onOpenMessage: (MessageItem) -> Unit,
    onDownloadOrShare: (MessageItem) -> Unit
) {
    val context = LocalContext.current
    var tabIndex by remember { mutableIntStateOf(0) } // 0 = All, 1 = Saved, 2 = Downloads
    var groupFilter by remember { mutableStateOf("All") } // All, Men, Women, Marrieds, Youth, Children, Series
    val activeDownloads by DownloadHelper.active.collectAsState()
    val finishedDownloads by DownloadHelper.finished.collectAsState()
    var activeOptions by remember { mutableStateOf<ActiveDownload?>(null) }
    var finishedOptions by remember { mutableStateOf<FinishedDownload?>(null) }
    var infoMessage by remember { mutableStateOf<MessageItem?>(null) }

    val activeInlineIds = remember { mutableStateMapOf<String, Boolean>() }
    var fullscreenItem by remember { mutableStateOf<MessageItem?>(null) }

    LaunchedEffect(largeCards) {
        if (!largeCards) {
            activeInlineIds.clear()
            fullscreenItem = null
            InlineMessageSlot.stopAll()
        }
    }

    LaunchedEffect(Unit) {
        while (true) {
            DownloadHelper.refresh(context)
            delay(1500L)
        }
    }

    val shown = remember(messages, downloadedIds, tabIndex, groupFilter) {
        val baseList = if (tabIndex == 1) messages.filter { downloadedIds.contains(it.id) } else messages
        when (groupFilter) {
            "All" -> baseList
            "Series" -> baseList.filter { it.isSeries }
            else -> baseList.filter { it.audience.equals(groupFilter, ignoreCase = true) }
        }
    }

    Box(Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(bottom = 110.dp)
        ) {
            item {
                Spacer(Modifier.height(14.dp))
                Text(text = "Library", style = Type.hero)
                Spacer(Modifier.height(3.dp))
                Text(
                    text = "${messages.size} messages · ${downloadedIds.size} saved offline",
                    style = Type.meta,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(Modifier.height(14.dp))
                BarChoices(
                    options = listOf(
                        "All messages",
                        "Saved (${downloadedIds.size})",
                        "Downloads${if (activeDownloads.isNotEmpty()) " (${activeDownloads.size})" else ""}"
                    ),
                    selectedIndex = tabIndex,
                    onPick = { tabIndex = it }
                )
                if (tabIndex != 2) {
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        (AudienceGroups.all + "Series").forEach { chip ->
                            val active = groupFilter == chip
                            Tap(
                                onClick = { groupFilter = chip },
                                shape = RoundedCornerShape(50)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .background(if (active) Ink.monoSelectedBg else Ink.text.copy(alpha = 0.08f))
                                        .padding(horizontal = 14.dp, vertical = 7.dp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = chip,
                                        style = Type.meta.copy(
                                            color = if (active) Ink.monoSelectedFg else Ink.text,
                                            fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                            fontSize = 13.sp
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }

            if (tabIndex == 2) {
                if (activeDownloads.isNotEmpty()) {
                    item {
                        Text("DOWNLOADING", style = Type.overline, modifier = Modifier.padding(bottom = 8.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(bottom = 12.dp),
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
                                .background(Ink.surface).grain()
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ProgressRing(progress = row.progress, size = 28.dp, strokeWidth = 3.dp, color = Ink.download)
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    row.title,
                                    style = Type.label.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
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
                                    Lc(if (row.paused) L.drawable.lucide_ic_play else R.drawable.ic_pause_bars, tint = Ink.text, size = 22.dp)
                                }
                            }
                            Tap(onClick = { activeOptions = row }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(L.drawable.lucide_ic_ellipsis_vertical, tint = Ink.muted, size = 22.dp)
                                }
                            }
                            Tap(onClick = { DownloadHelper.cancel(context, row.id) }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(L.drawable.lucide_ic_x, tint = Ink.muted, size = 22.dp)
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
                                .background(Ink.surface).grain()
                                .clickable { DownloadHelper.openFinished(context, f) }
                                .padding(horizontal = 12.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .size(36.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Ink.text.copy(alpha = 0.08f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Lc(icon, tint = Ink.text, size = 22.dp)
                            }
                            Spacer(Modifier.width(12.dp))
                            Column(Modifier.weight(1f)) {
                                Text(
                                    f.name,
                                    style = Type.label.copy(fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    "${f.ext} · ${formatBytes(f.sizeBytes)}",
                                    style = Type.meta.copy(color = Ink.faint, fontSize = 12.sp)
                                )
                            }
                            Tap(onClick = { finishedOptions = f }, shape = CircleShape, modifier = Modifier.size(34.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(L.drawable.lucide_ic_ellipsis_vertical, tint = Ink.muted, size = 22.dp)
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
                                .background(Ink.surface).grain()
                                .padding(22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "Nothing downloaded yet. Tap the download icon on any message to save video, audio, or notes here.",
                                style = Type.body.copy(color = Ink.muted)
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
                            .background(Ink.surface).grain()
                            .padding(22.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "No saved messages yet. Tap the download icon on any message to save it offline.",
                            style = Type.body.copy(color = Ink.muted)
                        )
                    }
                }
            } else if (largeCards) {
                // DEFAULT: WatchHub large 16:9 card layout with inline playback & full-screen expansion
                itemsIndexed(shown, key = { _, it -> it.id }) { index, item ->
                    val saved = downloadedIds.contains(item.id)
                    val shortDate = compactDate(item.date)
                    val isInlinePlaying = activeInlineIds[item.id] == true && fullscreenItem == null

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 26.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            if (isInlinePlaying) {
                                InlineMessagePlayer(
                                    item = item,
                                    modifier = Modifier.fillMaxSize(),
                                    onExpand = { fullscreenItem = item }
                                )
                            } else if (item.duration.equals("Photo", ignoreCase = true)) {
                                CloudPhotoImage(
                                    urlOrPath = item.videoUrl,
                                    contentDescription = item.title,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { onOpenMessage(item) }
                                )
                            } else {
                                VideoThumbnailCard(
                                    thumbnailRes = item.thumbnailRes,
                                    playButtonSize = 58.dp,
                                    cornerRadius = 10.dp,
                                    onClick = {
                                        activeInlineIds.clear()
                                        activeInlineIds[item.id] = true
                                    }
                                )
                            }
                        }

                        Spacer(Modifier.height(12.dp))

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenMessage(item) },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.title}",
                                    style = Type.title.copy(
                                        fontSize = 16.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 21.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = buildString { append("$shortDate  |  ${item.duration}"); if (item.audience != "All") append("  ·  ${item.audience}"); if (item.isSeries) append(if (item.seriesName.isNotBlank()) "  ·  Series: ${item.seriesName}" else "  ·  Series") },
                                    style = Type.meta.copy(
                                        color = Ink.muted,
                                        fontSize = 13.sp
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Tap(
                                onClick = { infoMessage = item },
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(
                                        icon = L.drawable.lucide_ic_info,
                                        tint = Ink.text,
                                        size = 21.dp
                                    )
                                }
                            }
                            Spacer(Modifier.width(2.dp))
                            Tap(
                                onClick = { onDownloadOrShare(item) },
                                shape = CircleShape,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(
                                        icon = L.drawable.lucide_ic_ellipsis_vertical,
                                        tint = if (saved) Ink.download else Ink.text,
                                        size = 22.dp
                                    )
                                }
                            }
                        }

                        if (item.description.isNotBlank()) {
                            Spacer(Modifier.height(7.dp))
                            Text(
                                text = item.description,
                                style = Type.body.copy(
                                    color = Ink.muted,
                                    fontSize = 13.sp,
                                    lineHeight = 19.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.clickable { onOpenMessage(item) }
                            )
                        }
                    }
                }
            } else {
                // COMPACT: WatchHub flat episode rows directly on pure AMOLED black (no inline playback)
                itemsIndexed(shown, key = { _, it -> it.id }) { index, item ->
                    val saved = downloadedIds.contains(item.id)
                    val shortDate = compactDate(item.date)

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onOpenMessage(item) }
                            .padding(bottom = 22.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(150.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))) {
                                if (item.duration.equals("Photo", ignoreCase = true)) {
                                    CloudPhotoImage(
                                        urlOrPath = item.videoUrl,
                                        contentDescription = item.title,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onOpenMessage(item) }
                                    )
                                } else {
                                    VideoThumbnailCard(
                                        thumbnailRes = item.thumbnailRes,
                                        playButtonSize = 36.dp,
                                        cornerRadius = 10.dp,
                                        onClick = { onOpenMessage(item) }
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.title}",
                                    style = Type.title.copy(
                                        fontSize = 15.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        lineHeight = 20.sp
                                    ),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = buildString { append("$shortDate  |  ${item.duration}"); if (item.audience != "All") append("  ·  ${item.audience}"); if (item.isSeries) append(if (item.seriesName.isNotBlank()) "  ·  Series: ${item.seriesName}" else "  ·  Series") },
                                        style = Type.meta.copy(
                                            color = Ink.muted,
                                            fontSize = 12.sp
                                        ),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Tap(
                                        onClick = { infoMessage = item },
                                        shape = CircleShape,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Lc(
                                                icon = L.drawable.lucide_ic_info,
                                                tint = Ink.text,
                                                size = 19.dp
                                            )
                                        }
                                    }
                                    Spacer(Modifier.width(2.dp))
                                    Tap(
                                        onClick = { onDownloadOrShare(item) },
                                        shape = CircleShape,
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                            Lc(
                                                icon = L.drawable.lucide_ic_ellipsis_vertical,
                                                tint = if (saved) Ink.download else Ink.text,
                                                size = 20.dp
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        if (item.description.isNotBlank()) {
                            Spacer(Modifier.height(9.dp))
                            Text(
                                text = item.description,
                                style = Type.body.copy(
                                    color = Ink.muted,
                                    fontSize = 13.sp,
                                    lineHeight = 18.sp
                                ),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(20.dp)) }
        }

        infoMessage?.let { msg ->
            BottomSheet(title = msg.title, onDismiss = { infoMessage = null }) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "${msg.speaker} · ${msg.date} · ${msg.duration}" + (if (msg.audience != "All") " · ${msg.audience}" else "") + (if (msg.isSeries) (if (msg.seriesName.isNotBlank()) " · Series: ${msg.seriesName}" else " · Series") else ""),
                        style = Type.meta.copy(color = Ink.muted)
                    )
                    Text(
                        text = msg.description,
                        style = Type.body.copy(color = Ink.text, lineHeight = 22.sp)
                    )
                    Spacer(Modifier.height(4.dp))
                    SheetAction(
                        horizontalPadding = 0.dp,
                        label = "Play message",
                        icon = L.drawable.lucide_ic_play,
                        onClick = {
                            infoMessage = null
                            if (largeCards) {
                                activeInlineIds.clear()
                                activeInlineIds[msg.id] = true
                            } else {
                                onOpenMessage(msg)
                            }
                        }
                    )
                    SheetAction(
                        horizontalPadding = 0.dp,
                        label = "Expand full screen",
                        icon = L.drawable.lucide_ic_maximize,
                        onClick = {
                            infoMessage = null
                            fullscreenItem = msg
                        }
                    )
                    SheetAction(
                        horizontalPadding = 0.dp,
                        label = "Download offline",
                        icon = R.drawable.ic_download,
                        onClick = {
                            infoMessage = null
                            onDownloadOrShare(msg)
                        }
                    )
                }
            }
        }

        activeOptions?.let { row ->
            BottomSheet(title = row.title, onDismiss = { activeOptions = null }, contentPadding = 0.dp) {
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
            val isMedia = f.ext.lowercase() in setOf("mp4", "mkv", "webm", "mp3", "m4a")
            BottomSheet(title = f.name, onDismiss = { finishedOptions = null }, contentPadding = 0.dp) {
                if (isMedia) {
                    SheetAction(
                        label = "Play in Jehovah Ezer",
                        hint = "Internal player",
                        icon = L.drawable.lucide_ic_play,
                        onClick = {
                            fullscreenItem = MessageItem(
                                id = "local_${f.file.absolutePath.hashCode()}",
                                title = f.name,
                                speaker = "Downloaded offline",
                                date = "Downloads/Fellowship",
                                duration = f.ext,
                                thumbnailRes = com.fellowship.app.R.drawable.demo_thumb_1,
                                description = "Playing from local storage (${f.file.name}).",
                                videoUrl = f.file.toURI().toString()
                            )
                            finishedOptions = null
                        }
                    )
                }
                SheetAction(
                    label = if (isMedia) "Open with external player" else "Open file",
                    hint = if (isMedia) "Choose VLC, Samsung Video, etc." else null,
                    icon = L.drawable.lucide_ic_maximize,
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
                    onClick = { AdminLock.requireAdmin("Enter admin PIN to delete this file") { DownloadHelper.deleteFinished(context, f.file); finishedOptions = null } }
                )
            }
        }

        // Full-blown expanded fullscreen player overlay
        fullscreenItem?.let { fsItem ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                InlineMessagePlayer(
                    item = fsItem,
                    modifier = Modifier.fillMaxSize(),
                    fullscreen = true,
                    onExpand = { fullscreenItem = null }
                )
            }
        }
    }
}

private fun compactDate(raw: String): String =
    raw.replace("January", "Jan")
        .replace("February", "Feb")
        .replace("March", "Mar")
        .replace("April", "Apr")
        .replace("August", "Aug")
        .replace("September", "Sep")
        .replace("October", "Oct")
        .replace("November", "Nov")
        .replace("December", "Dec")

@Composable
private fun DownloadBulkBtn(label: String, icon: Int, onClick: () -> Unit) {
    Tap(onClick = onClick, shape = RoundedCornerShape(50)) {
        Row(
            modifier = Modifier
                .background(Ink.text.copy(alpha = if (Ink.isDark) 0.08f else 0.06f))
                .padding(horizontal = 12.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Lc(icon, tint = Ink.text, size = 18.dp)
            Text(label, style = Type.meta.copy(color = Ink.text, fontSize = 12.sp, fontWeight = FontWeight.Medium))
        }
    }
}
