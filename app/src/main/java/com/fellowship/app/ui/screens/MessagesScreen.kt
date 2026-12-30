package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.CloudPhotoImage
import com.fellowship.app.ui.components.CloudVideoThumbnail
import com.fellowship.app.ui.components.InlineMessagePlayer
import com.fellowship.app.ui.components.InlineMessageSlot
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.Tap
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
    var fullscreenItem by remember { mutableStateOf<MessageItem?>(null) }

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

    Box(Modifier.fillMaxSize()) {
        Column(modifier = Modifier.fillMaxSize()) {
            // Sticky main frame up top (YouTube portrait style — plays immediately for videos, stays pinned while scrolling)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                if (activeMessage.isPhotoPost) {
                    val leadPhoto = activeMessage.allPhotos.firstOrNull() ?: activeMessage.videoUrl
                    CloudPhotoImage(
                        urlOrPath = leadPhoto,
                        contentDescription = activeMessage.title,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (!activeMessage.videoUrl.isNullOrBlank() && fullscreenItem == null) {
                    InlineMessagePlayer(
                        item = activeMessage,
                        modifier = Modifier.fillMaxSize(),
                        onExpand = { fullscreenItem = activeMessage }
                    )
                } else {
                    CloudVideoThumbnail(
                        videoUrl = activeMessage.videoUrl,
                        fallbackThumbnailRes = activeMessage.thumbnailRes,
                        contentDescription = activeMessage.title,
                        playButtonSize = 68.dp,
                        cornerRadius = 0.dp,
                        onClick = { onPlayMessage(activeMessage) }
                    )
                }
            }

            // Dedicated personal content area — strictly this item only (no Recent Messages or unrelated content)
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
            ) {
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
                        .padding(horizontal = 16.dp, vertical = 16.dp)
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
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${activeMessage.speaker} | ${activeMessage.date} | ${activeMessage.duration}",
                        style = Type.meta
                    )
                    if (activeMessage.description.isNotBlank()) {
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = activeMessage.description,
                            style = Type.body.copy(fontSize = 15.sp, lineHeight = 23.sp)
                        )
                    }
                }

                Spacer(Modifier.height(100.dp))
            }
        }

        // Full-screen player overlay (hides bottom nav and shows big top-left < back button)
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
