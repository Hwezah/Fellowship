package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fellowship.app.ui.theme.AccentBlue
import com.fellowship.app.ui.theme.DarkCard
import com.fellowship.app.ui.theme.DarkSurface
import com.fellowship.app.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UploadSheet(
    youtubeAccountEmail: String?,
    onDismiss: () -> Unit,
    onPickLocalVideo: () -> Unit,
    onRecordWithCamera: () -> Unit,
    onConnectYouTubeAccount: (String) -> Unit
) {
    var showYouTubeDialog by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = DarkSurface,
        contentColor = Color.White
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .navigationBarsPadding()
        ) {
            Text(
                text = "Upload Message",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = "Add a recorded sermon or fellowship video.",
                color = TextSecondary,
                fontSize = 14.sp
            )

            Spacer(Modifier.height(18.dp))

            UploadOptionCard(
                icon = Icons.Filled.FolderOpen,
                title = "Local storage",
                subtitle = "Choose a recorded video from your phone",
                onClick = {
                    onDismiss()
                    onPickLocalVideo()
                }
            )
            Spacer(Modifier.height(12.dp))

            UploadOptionCard(
                icon = Icons.Filled.Videocam,
                title = "Live capture with camera",
                subtitle = "Record directly using your camera",
                onClick = {
                    onDismiss()
                    onRecordWithCamera()
                }
            )
            Spacer(Modifier.height(12.dp))

            UploadOptionCard(
                icon = Icons.Filled.CloudUpload,
                title = "From YouTube",
                subtitle = if (youtubeAccountEmail.isNullOrBlank()) {
                    "Requires connecting a YouTube account"
                } else {
                    "Connected: $youtubeAccountEmail"
                },
                onClick = { showYouTubeDialog = true }
            )

            Spacer(Modifier.height(22.dp))
        }
    }

    if (showYouTubeDialog) {
        var accountInput by remember { mutableStateOf(youtubeAccountEmail ?: "") }
        AlertDialog(
            onDismissRequest = { showYouTubeDialog = false },
            containerColor = DarkCard,
            titleContentColor = Color.White,
            textContentColor = TextSecondary,
            title = { Text("Add YouTube Account", fontWeight = FontWeight.Bold) },
            text = {
                Column {
                    Text(
                        "Connect your home church YouTube account to pull or publish recorded messages. (Full Google OAuth integration can be wired once your client ID is ready.)",
                        fontSize = 13.sp
                    )
                    Spacer(Modifier.height(12.dp))
                    OutlinedTextField(
                        value = accountInput,
                        onValueChange = { accountInput = it },
                        label = { Text("YouTube email or @handle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleaned = accountInput.trim()
                        if (cleaned.isNotEmpty()) {
                            onConnectYouTubeAccount(cleaned)
                        }
                        showYouTubeDialog = false
                        onDismiss()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AccentBlue)
                ) {
                    Text("Connect")
                }
            },
            dismissButton = {
                TextButton(onClick = { showYouTubeDialog = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun UploadOptionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(DarkCard)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(AccentBlue.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = AccentBlue,
                modifier = Modifier.size(24.dp)
            )
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(2.dp))
            Text(
                text = subtitle,
                color = TextSecondary,
                fontSize = 13.sp
            )
        }
    }
}
