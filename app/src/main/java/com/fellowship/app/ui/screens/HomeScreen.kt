package com.fellowship.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.fellowship.app.R
import com.fellowship.app.model.MessageItem
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.components.ColoredStripesButton
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.Tap
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.*

@Composable
fun HomeScreen(
    latestMessage: MessageItem,
    showFeatured: Boolean,
    isSettingsOpen: Boolean,
    onOpenSettings: () -> Unit,
    isLatestDownloaded: Boolean,
    onDownloadLatest: (MessageItem) -> Unit,
    onOpenMessage: (MessageItem) -> Unit,
    onAuthAction: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = "Welcome", style = Type.hero)
            // Settings moved to the bottom-right circular nav button
        }

        Spacer(Modifier.height(18.dp))

        Text(text = "Latest Message", style = Type.display)
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = latestMessage.title, style = Type.title)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${latestMessage.speaker} · ${latestMessage.date}",
                    style = Type.meta
                )
            }
            Tap(
                onClick = { onDownloadLatest(latestMessage) },
                modifier = Modifier.size(44.dp)
            ) {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Lc(
                        icon = if (isLatestDownloaded) L.drawable.lucide_ic_check else R.drawable.ic_download_tray,
                        tint = Ink.download,
                        size = 24.dp
                    )
                }
            }
        }

        Spacer(Modifier.height(14.dp))

        VideoThumbnailCard(
            thumbnailRes = latestMessage.thumbnailRes,
            playButtonSize = 64.dp,
            cornerRadius = 14.dp,
            onClick = { onOpenMessage(latestMessage) }
        )

        if (showFeatured) {
            Spacer(Modifier.height(26.dp))
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color.White)
                    .padding(horizontal = 18.dp, vertical = 20.dp)
            ) {
                Text(
                    text = "RESOURCES & NOTES",
                    style = Type.overline.copy(color = Color(0xFF575757))
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = "Featured this month",
                    style = Type.display.copy(color = Color(0xFF141414))
                )
                Spacer(Modifier.height(14.dp))
                Image(
                    painter = painterResource(id = R.drawable.demo_featured_book),
                    contentDescription = "Featured devotional",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                )
            }
        }

        Spacer(Modifier.height(26.dp))
    }
}
