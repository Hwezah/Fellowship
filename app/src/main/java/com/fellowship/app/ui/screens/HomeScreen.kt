package com.fellowship.app.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fellowship.app.R
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.ChurchBadge
import com.fellowship.app.ui.components.VideoThumbnailCard
import com.fellowship.app.ui.theme.*

@Composable
fun HomeScreen(
    latestMessage: MessageItem,
    onOpenMessage: (MessageItem) -> Unit,
    onAuthAction: (String) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(PureBlack)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
    ) {
        Spacer(Modifier.height(14.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Welcome",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold
            )
            ChurchBadge(size = 38.dp, active = false)
        }

        Spacer(Modifier.height(18.dp))

        // Blue CTA card matching reference shot
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(8.dp))
                .background(AccentBlue)
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Text(
                text = "Get the full Fellowship Experience",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Medium
            )
            Spacer(Modifier.height(16.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Button(
                    onClick = { onAuthAction("Create an account") },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color.White,
                        contentColor = AccentBlue
                    ),
                    shape = RoundedCornerShape(6.dp),
                    contentPadding = PaddingValues(horizontal = 22.dp, vertical = 12.dp)
                ) {
                    Text(
                        text = "Create an account",
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                TextButton(onClick = { onAuthAction("Sign in") }) {
                    Text(
                        text = "Sign in",
                        color = Color.White,
                        fontSize = 15.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(28.dp))

        Text(
            text = "Latest Message",
            color = Color.White,
            fontSize = 32.sp,
            fontWeight = FontWeight.ExtraBold
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = latestMessage.title,
            color = Color.White,
            fontSize = 21.sp,
            fontWeight = FontWeight.Bold
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = latestMessage.speaker,
            color = Color.White,
            fontSize = 15.sp
        )
        Text(
            text = latestMessage.date,
            color = TextSecondary,
            fontSize = 14.sp
        )

        Spacer(Modifier.height(14.dp))

        VideoThumbnailCard(
            thumbnailRes = latestMessage.thumbnailRes,
            playButtonSize = 68.dp,
            onClick = { onOpenMessage(latestMessage) }
        )

        Spacer(Modifier.height(30.dp))

        // White featured card matching reference shot
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(10.dp))
                .background(Color.White)
                .padding(horizontal = 18.dp, vertical = 20.dp)
        ) {
            Text(
                text = "Resources & Notes",
                color = TextOnLightMuted,
                fontSize = 14.sp
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = "Featured this month",
                color = TextOnLight,
                fontSize = 24.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(14.dp))
            Image(
                painter = painterResource(id = R.drawable.demo_featured_book),
                contentDescription = "Featured devotional",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(160.dp)
            )
        }

        Spacer(Modifier.height(24.dp))
    }
}
