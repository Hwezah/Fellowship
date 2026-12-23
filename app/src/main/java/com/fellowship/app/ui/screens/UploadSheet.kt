package com.fellowship.app.ui.screens

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.theme.*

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
        containerColor = Ink.surface,
        contentColor = Ink.text,
        shape = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp)
                .navigationBarsPadding()
        ) {
            Text(text = "Upload Message", style = Type.display.copy(fontSize = 24.sp))
            Spacer(Modifier.height(4.dp))
            Text(text = "Add a recorded sermon or fellowship video.", style = Type.meta)

            Spacer(Modifier.height(18.dp))

            UploadOptionCard(
                icon = L.drawable.lucide_ic_folder,
                title = "Local storage",
                subtitle = "Choose a recorded video from your phone",
                onClick = {
                    onDismiss()
                    onPickLocalVideo()
                }
            )
            Spacer(Modifier.height(12.dp))

            UploadOptionCard(
                icon = L.drawable.lucide_ic_video,
                title = "Live capture with camera",
                subtitle = "Record directly using your camera",
                onClick = {
                    onDismiss()
                    onRecordWithCamera()
                }
            )
            Spacer(Modifier.height(12.dp))

            UploadOptionCard(
                icon = L.drawable.lucide_ic_upload,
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
            containerColor = Ink.surface2,
            titleContentColor = Ink.text,
            textContentColor = Ink.muted,
            title = { Text("Add YouTube Account", style = Type.title) },
            text = {
                Column {
                    Text(
                        "Connect your home church YouTube account to pull or publish recorded messages.",
                        style = Type.body.copy(fontSize = 14.sp)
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
                    colors = ButtonDefaults.buttonColors(containerColor = Ink.accent, contentColor = Ink.onAccent),
                    shape = RoundedCornerShape(50)
                ) {
                    Text("Connect", style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold))
                }
            },
            dismissButton = {
                TextButton(onClick = { showYouTubeDialog = false }) {
                    Text("Cancel", style = Type.meta)
                }
            }
        )
    }
}

@Composable
private fun UploadOptionCard(
    @DrawableRes icon: Int,
    title: String,
    subtitle: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .background(Ink.surface2)
            .clickable(onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Ink.accent.copy(alpha = 0.16f)),
            contentAlignment = Alignment.Center
        ) {
            Lc(icon = icon, tint = Ink.accent, size = 24.dp)
        }
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = Type.title.copy(fontSize = 16.sp))
            Spacer(Modifier.height(2.dp))
            Text(text = subtitle, style = Type.meta.copy(color = Ink.faint))
        }
    }
}
