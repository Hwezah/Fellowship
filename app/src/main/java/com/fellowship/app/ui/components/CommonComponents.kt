package com.fellowship.app.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.VolunteerActivism
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fellowship.app.ui.theme.AccentBlue
import com.fellowship.app.ui.theme.PureBlack
import com.fellowship.app.ui.theme.TextSecondary
import com.fellowship.app.update.UpdateInfo

enum class NavTab {
    HOME,
    MESSAGES,
    GIVE
}

@Composable
fun ChurchBadge(size: Dp = 36.dp, active: Boolean = false) {
    val bg = if (active) AccentBlue else Color.White
    val fg = if (active) Color.White else Color.Black
    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(bg),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "Fellow",
            color = fg,
            fontSize = if (size >= 34.dp) 9.sp else 7.sp,
            fontWeight = FontWeight.Bold,
            fontStyle = FontStyle.Italic,
            maxLines = 1
        )
    }
}

@Composable
fun UpdateBanner(
    info: UpdateInfo,
    onUpdateClick: () -> Unit,
    onDismiss: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(AccentBlue)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = Icons.Filled.SystemUpdate,
            contentDescription = "Update available",
            tint = Color.White,
            modifier = Modifier.size(20.dp)
        )
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = "New build ready",
                color = Color.White,
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = info.releaseName,
                color = Color.White.copy(alpha = 0.9f),
                fontSize = 11.sp,
                maxLines = 1
            )
        }
        TextButton(onClick = onDismiss) {
            Text("Later", color = Color.White.copy(alpha = 0.85f), fontSize = 12.sp)
        }
        Button(
            onClick = onUpdateClick,
            colors = ButtonDefaults.buttonColors(containerColor = Color.White, contentColor = AccentBlue),
            shape = RoundedCornerShape(18.dp),
            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            modifier = Modifier.height(32.dp)
        ) {
            Text("Update", fontSize = 12.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun VideoThumbnailCard(
    @DrawableRes thumbnailRes: Int,
    modifier: Modifier = Modifier,
    duration: String? = null,
    playButtonSize: Dp = 64.dp,
    onClick: () -> Unit
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(16f / 9f)
            .clickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = thumbnailRes),
            contentDescription = "Message video thumbnail",
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Dark tint so play button pops cleanly
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.16f))
        )
        // Centered circular play overlay
        Box(
            modifier = Modifier
                .size(playButtonSize)
                .align(Alignment.Center)
                .clip(CircleShape)
                .background(Color.Black.copy(alpha = 0.42f))
                .border(width = 2.dp, color = Color.White, shape = CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Play",
                tint = Color.White,
                modifier = Modifier.size(playButtonSize * 0.58f)
            )
        }
        if (!duration.isNullOrBlank()) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .background(Color.Black.copy(alpha = 0.85f))
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = null,
                    tint = Color.White,
                    modifier = Modifier.size(14.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(
                    text = duration,
                    color = Color.White,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
}

@Composable
fun FellowshipBottomNav(
    selectedTab: NavTab,
    onSelectTab: (NavTab) -> Unit,
    onOpenUpload: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(PureBlack)
            .navigationBarsPadding()
            .padding(top = 8.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.SpaceAround,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Home
        Column(
            modifier = Modifier
                .clickable { onSelectTab(NavTab.HOME) }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            ChurchBadge(size = 28.dp, active = selectedTab == NavTab.HOME)
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Home",
                color = if (selectedTab == NavTab.HOME) Color.White else TextSecondary,
                fontSize = 11.sp
            )
        }

        // Messages
        Column(
            modifier = Modifier
                .clickable { onSelectTab(NavTab.MESSAGES) }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.PlayArrow,
                contentDescription = "Messages",
                tint = if (selectedTab == NavTab.MESSAGES) AccentBlue else Color.White,
                modifier = Modifier.size(28.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Messages",
                color = if (selectedTab == NavTab.MESSAGES) Color.White else TextSecondary,
                fontSize = 11.sp
            )
        }

        // Big "+" Upload button (replaces RSS/Live icon)
        Box(
            modifier = Modifier
                .size(52.dp)
                .clip(CircleShape)
                .background(AccentBlue)
                .clickable(onClick = onOpenUpload),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Filled.Add,
                contentDescription = "Upload video",
                tint = Color.White,
                modifier = Modifier.size(32.dp)
            )
        }

        // Give
        Column(
            modifier = Modifier
                .clickable { onSelectTab(NavTab.GIVE) }
                .padding(horizontal = 12.dp, vertical = 4.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Outlined.VolunteerActivism,
                contentDescription = "Give",
                tint = if (selectedTab == NavTab.GIVE) AccentBlue else Color.White,
                modifier = Modifier.size(26.dp)
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Give",
                color = if (selectedTab == NavTab.GIVE) Color.White else TextSecondary,
                fontSize = 11.sp
            )
        }
    }
}
