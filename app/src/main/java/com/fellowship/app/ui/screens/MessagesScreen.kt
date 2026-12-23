package com.fellowship.app.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.AccentBlue
import com.fellowship.app.ui.theme.DividerGray
import com.fellowship.app.ui.theme.PureBlack
import com.fellowship.app.ui.theme.TextSecondary

@Composable
fun MessagesScreen(
    messages: List<MessageItem>,
    activeMessage: MessageItem,
    downloadedIds: Set<String>,
    onSelectMessage: (MessageItem) -> Unit,
    onPlayMessage: (MessageItem) -> Unit,
    onDownloadMessage: (MessageItem) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
    ) {
        item {
            VideoThumbnailCard(
                thumbnailRes = activeMessage.thumbnailRes,
                playButtonSize = 68.dp,
                onClick = { onPlayMessage(activeMessage) }
            )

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
                        color = Color.White,
                        fontSize = 21.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(onClick = { onDownloadMessage(activeMessage) }) {
                        val saved = downloadedIds.contains(activeMessage.id)
                        Icon(
                            imageVector = if (saved) Icons.Filled.CheckCircle else Icons.Filled.Download,
                            contentDescription = if (saved) "Downloaded" else "Download message",
                            tint = if (saved) AccentBlue else Color.White
                        )
                    }
                    IconButton(onClick = { expanded = !expanded }) {
                        Icon(
                            imageVector = if (expanded) Icons.Filled.KeyboardArrowUp else Icons.Filled.KeyboardArrowDown,
                            contentDescription = "Details",
                            tint = Color.White
                        )
                    }
                }
                Text(
                    text = activeMessage.speaker,
                    color = Color.White,
                    fontSize = 15.sp
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = activeMessage.date,
                    color = TextSecondary,
                    fontSize = 13.sp
                )

                AnimatedVisibility(visible = expanded) {
                    Text(
                        text = activeMessage.description,
                        color = TextSecondary,
                        fontSize = 14.sp,
                        lineHeight = 20.sp,
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }

            HorizontalDivider(color = DividerGray, thickness = 1.dp)

            Text(
                text = "Recent Messages",
                color = Color.White,
                fontSize = 30.sp,
                fontWeight = FontWeight.ExtraBold,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 18.dp)
            )
        }

        items(messages, key = { it.id }) { item ->
            val saved = downloadedIds.contains(item.id)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectMessage(item) }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Box(modifier = Modifier.weight(0.52f)) {
                    VideoThumbnailCard(
                        thumbnailRes = item.thumbnailRes,
                        duration = item.duration,
                        playButtonSize = 38.dp,
                        onClick = { onSelectMessage(item) }
                    )
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(0.48f)) {
                    Text(
                        text = item.title,
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(10.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.speaker,
                                color = TextSecondary,
                                fontSize = 13.sp
                            )
                            Text(
                                text = item.date,
                                color = TextSecondary,
                                fontSize = 12.sp
                            )
                        }
                        IconButton(
                            onClick = { onDownloadMessage(item) },
                            modifier = Modifier.size(34.dp)
                        ) {
                            Icon(
                                imageVector = if (saved) Icons.Filled.CheckCircle else Icons.Filled.Download,
                                contentDescription = if (saved) "Saved" else "Download",
                                tint = if (saved) AccentBlue else TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}
