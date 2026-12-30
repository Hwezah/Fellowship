package com.fellowship.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.CloudPhotoCollage
import com.fellowship.app.ui.components.CloudPhotoImage
import com.fellowship.app.ui.components.CloudVideoThumbnail
import com.fellowship.app.ui.components.InlineMessagePlayer
import com.fellowship.app.ui.components.InlineMessageSlot
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.*

@Composable
fun MessagesScreen(
    messages: List<MessageItem>,
    activeMessage: MessageItem?,
    downloadedIds: Set<String>,
    joinedCards: Boolean,
    largeCards: Boolean = true,
    onSelectMessage: (MessageItem) -> Unit,
    onPlayMessage: (MessageItem) -> Unit,
    onDownloadMessage: (MessageItem) -> Unit
) {
    var expanded by remember(activeMessage?.id) { mutableStateOf(true) }
    val activeInlineIds = remember { mutableStateMapOf<String, Boolean>() }
    var fullscreenItem by remember { mutableStateOf<MessageItem?>(null) }

    LaunchedEffect(largeCards) {
        if (!largeCards) {
            InlineMessageSlot.stopAll()
            activeInlineIds.clear()
        }
    }

    DisposableEffect(Unit) {
        onDispose { InlineMessageSlot.stopAll() }
    }

    if (activeMessage == null || messages.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 24.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Lc(icon = L.drawable.lucide_ic_upload, tint = Ink.faint, size = 36.dp)
                Spacer(Modifier.height(12.dp))
                Text(
                    text = "No messages uploaded yet",
                    style = Type.title.copy(fontSize = 18.sp, fontWeight = FontWeight.SemiBold)
                )
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "Upload real sermons, photos, audio, or notes with the + button, or sync from Cloudflare R2 in Settings.",
                    style = Type.meta.copy(color = Ink.muted)
                )
            }
        }
        return
    }

    val otherMessages = remember(messages, activeMessage.id) { messages.filterNot { it.id == activeMessage.id } }

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky main frame (YouTube portrait style — stays pinned while content scrolls below)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                if (largeCards && activeInlineIds[activeMessage.id] == true && fullscreenItem == null) {
                    InlineMessagePlayer(
                        item = activeMessage,
                        modifier = Modifier.fillMaxSize(),
                        onExpand = { fullscreenItem = activeMessage }
                    )
                } else if (activeMessage.isPhotoPost) {
                    val leadPhoto = activeMessage.allPhotos.firstOrNull() ?: activeMessage.videoUrl
                    CloudPhotoImage(
                        urlOrPath = leadPhoto,
                        contentDescription = activeMessage.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    CloudVideoThumbnail(
                        videoUrl = activeMessage.videoUrl,
                        fallbackThumbnailRes = activeMessage.thumbnailRes,
                        contentDescription = activeMessage.title,
                        playButtonSize = 68.dp,
                        cornerRadius = 0.dp,
                        onClick = {
                            if (largeCards) activeInlineIds[activeMessage.id] = true
                            else onPlayMessage(activeMessage)
                        }
                    )
                }
            }

            // Scrollable full content below the pinned top frame
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
            item {
                val extraPhotos = if (activeMessage.isPhotoPost) activeMessage.allPhotos.drop(1) else emptyList()
                if (extraPhotos.isNotEmpty()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        extraPhotos.forEach { photoUrl ->
                            CloudPhotoImage(
                                urlOrPath = photoUrl,
                                contentDescription = activeMessage.title,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(4f / 3f)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = activeMessage.title,
                            style = Type.title.copy(fontSize = 20.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier.weight(1f)
                        )
                        Tap(onClick = { onDownloadMessage(activeMessage) }, modifier = Modifier.size(40.dp)) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                val saved = downloadedIds.contains(activeMessage.id)
                                Lc(
                                    icon = L.drawable.lucide_ic_ellipsis_vertical,
                                    tint = if (saved) Ink.download else Ink.text,
                                    size = 22.dp
                                )
                            }
                        }
                        Tap(onClick = { expanded = !expanded }, modifier = Modifier.size(40.dp)) {
                            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Lc(
                                    icon = if (expanded) L.drawable.lucide_ic_chevron_up else L.drawable.lucide_ic_chevron_down,
                                    tint = Ink.text,
                                    size = 24.dp
                                )
                            }
                        }
                    }
                    Text(
                        text = "${activeMessage.speaker} | ${activeMessage.date} | ${activeMessage.duration}",
                        style = Type.meta
                    )
                    AnimatedVisibility(visible = expanded) {
                        Text(
                            text = activeMessage.description,
                            style = Type.body,
                            modifier = Modifier.padding(top = 10.dp)
                        )
                    }
                }

                if (otherMessages.isNotEmpty()) {
                    HorizontalDivider(color = Ink.text.copy(alpha = 0.08f), thickness = 0.5.dp)

                    Text(
                        text = "Recent Messages",
                        style = Type.display,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 16.dp)
                    )
                }
            }

            itemsIndexed(otherMessages, key = { _, it -> it.id }) { index, item ->
                val saved = downloadedIds.contains(item.id)
                var rowExpanded by remember(item.id) { mutableStateOf(false) }

                if (largeCards) {
                    // WatchHub large 16:9 thumbnail card with inline playback (DancingDots + YouTube frame icons).
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        Box(
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            if (activeInlineIds[item.id] == true && fullscreenItem == null) {
                                InlineMessagePlayer(
                                    item = item,
                                    modifier = Modifier.fillMaxSize(),
                                    onExpand = { fullscreenItem = item }
                                )
                            } else if (item.isPhotoPost) {
                                CloudPhotoCollage(
                                    photoUrls = item.allPhotos,
                                    contentDescription = item.title,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clickable { onSelectMessage(item) }
                                )
                            } else {
                                CloudVideoThumbnail(
                                    videoUrl = item.videoUrl,
                                    fallbackThumbnailRes = item.thumbnailRes,
                                    contentDescription = item.title,
                                    playButtonSize = 58.dp,
                                    cornerRadius = 10.dp,
                                    onClick = { activeInlineIds[item.id] = true }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.title}",
                                    style = Type.title.copy(fontSize = 16.sp, fontWeight = FontWeight.Bold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${item.date}  |  ${item.duration}  |  ${item.speaker}",
                                    style = Type.meta.copy(fontSize = 12.sp, color = Ink.faint),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Tap(onClick = { onDownloadMessage(item) }, modifier = Modifier.size(38.dp)) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(
                                        icon = L.drawable.lucide_ic_ellipsis_vertical,
                                        tint = if (saved) Ink.download else Ink.text,
                                        size = 22.dp
                                    )
                                }
                            }
                        }
                        Text(
                            text = item.description,
                            style = Type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            maxLines = if (rowExpanded) 8 else 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                } else {
                    // Compact mode: never plays inline — opens message directly.
                    val shape = if (joinedCards) {
                        when {
                            otherMessages.size == 1 -> RoundedCornerShape(18.dp)
                            index == 0 -> RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
                            index == otherMessages.lastIndex -> RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)
                            else -> RoundedCornerShape(0.dp)
                        }
                    } else {
                        RoundedCornerShape(14.dp)
                    }

                    val outerPadBottom = if (joinedCards) 0.dp else 12.dp
                    val innerPadY = if (joinedCards) 18.dp else 12.dp

                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = outerPadBottom)
                            .clip(shape)
                            .background(Ink.surface).grain()
                            .clickable { onSelectMessage(item) }
                            .padding(horizontal = 14.dp, vertical = innerPadY)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.width(136.dp).aspectRatio(16f / 9f).clip(RoundedCornerShape(10.dp))) {
                                if (item.isPhotoPost) {
                                    CloudPhotoCollage(
                                        photoUrls = item.allPhotos,
                                        contentDescription = item.title,
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .clickable { onSelectMessage(item) }
                                    )
                                } else {
                                    CloudVideoThumbnail(
                                        videoUrl = item.videoUrl,
                                        fallbackThumbnailRes = item.thumbnailRes,
                                        contentDescription = item.title,
                                        playButtonSize = 36.dp,
                                        cornerRadius = 10.dp,
                                        onClick = { onSelectMessage(item) }
                                    )
                                }
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "${index + 1}. ${item.title}",
                                    style = Type.title.copy(fontSize = 16.sp),
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(Modifier.height(8.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "${item.date} | ${item.duration}",
                                        style = Type.meta.copy(fontSize = 12.sp),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Tap(onClick = { onDownloadMessage(item) }, modifier = Modifier.size(30.dp)) {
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
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = item.description,
                            style = Type.body.copy(fontSize = 14.sp, lineHeight = 20.sp),
                            maxLines = if (rowExpanded) 8 else 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    if (joinedCards && index < otherMessages.lastIndex) {
                        HorizontalDivider(
                            color = Ink.text.copy(alpha = 0.08f),
                            thickness = 0.5.dp,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                    }
                }
            }

            item { Spacer(Modifier.height(24.dp)) }
            }
        }

        // Full-screen player overlay (opened by expand icon or rotating horizontal while playing).
        fullscreenItem?.let { fsItem ->
            Box(Modifier.fillMaxSize().background(Color.Black)) {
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
