package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.components.BareInput
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.ui.theme.*

@Composable
fun UploadSheet(
    youtubeAccountEmail: String?,
    onDismiss: () -> Unit,
    onPickLocalVideo: () -> Unit,
    onRecordWithCamera: () -> Unit,
    onConnectYouTubeAccount: (String) -> Unit
) {
    var showYouTubeConnect by remember { mutableStateOf(false) }

    if (showYouTubeConnect) {
        var accountInput by remember { mutableStateOf(youtubeAccountEmail ?: "") }
        BottomSheet(
            title = "Add YouTube Account",
            onDismiss = { showYouTubeConnect = false },
            rail = Ink.accent
        ) {
            Column(modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)) {
                Text(
                    text = "Connect your home church YouTube account to pull or publish recorded messages.",
                    style = Type.body
                )
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(58.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Ink.surface2)
                        .padding(horizontal = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    BareInput(
                        value = accountInput,
                        onValue = { accountInput = it },
                        placeholder = "YouTube email or @handle",
                        modifier = Modifier.weight(1f),
                        onSubmit = {
                            val cleaned = accountInput.trim()
                            if (cleaned.isNotEmpty()) {
                                onConnectYouTubeAccount(cleaned)
                                onDismiss()
                            }
                        }
                    )
                }
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .clip(RoundedCornerShape(50))
                        .background(Ink.accent)
                        .clickable {
                            val cleaned = accountInput.trim()
                            if (cleaned.isNotEmpty()) {
                                onConnectYouTubeAccount(cleaned)
                            }
                            onDismiss()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Connect account",
                        style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    } else {
        BottomSheet(
            title = "Upload Message",
            onDismiss = onDismiss
        ) {
            SheetAction(
                label = "Local storage",
                hint = "Choose a recorded video from your phone",
                icon = L.drawable.lucide_ic_folder,
                onClick = {
                    onDismiss()
                    onPickLocalVideo()
                }
            )
            SheetAction(
                label = "Live capture with camera",
                hint = "Record directly using your camera",
                icon = L.drawable.lucide_ic_video,
                onClick = {
                    onDismiss()
                    onRecordWithCamera()
                }
            )
            SheetAction(
                label = "From YouTube",
                hint = if (youtubeAccountEmail.isNullOrBlank()) "Requires connecting a YouTube account" else "Connected: $youtubeAccountEmail",
                icon = L.drawable.lucide_ic_upload,
                tint = Ink.accent,
                onClick = { showYouTubeConnect = true }
            )
        }
    }
}
