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
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Field
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.ui.theme.*

@Composable
fun UploadSheet(
    youtubeAccountEmail: String?,
    onDismiss: () -> Unit,
    onOpenPrep: () -> Unit,
    onAddDevotion: () -> Unit,
    onRecordVideo: () -> Unit,
    onPickVideoOrAudio: () -> Unit,
    onPickPhoto: () -> Unit,
    onPickDocument: () -> Unit,
    onConnectYouTubeAccount: (String) -> Unit
) {
    var showYouTubeConnect by remember { mutableStateOf(false) }

    if (showYouTubeConnect) {
        var accountInput by remember { mutableStateOf(youtubeAccountEmail ?: "") }
        BottomSheet(
            title = "Import from YouTube",
            onDismiss = { showYouTubeConnect = false },
            rail = Ink.accent
        ) {
            Column(modifier = Modifier.padding(vertical = 8.dp)) {
                Text(
                    text = "Paste a YouTube video link or connect your church channel to share recorded messages.",
                    style = Type.body
                )
                Spacer(Modifier.height(14.dp))
                Field(
                    value = accountInput,
                    onValue = { accountInput = it },
                    placeholder = "YouTube link, email, or @handle",
                    leading = L.drawable.lucide_ic_link,
                    onSubmit = {
                        val cleaned = accountInput.trim()
                        if (cleaned.isNotEmpty()) {
                            onConnectYouTubeAccount(cleaned)
                            onDismiss()
                        }
                    }
                )
                Spacer(Modifier.height(16.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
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
                        text = "Continue",
                        style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(Modifier.height(10.dp))
            }
        }
    } else {
        BottomSheet(
            title = "Share to Jehovah Ezer",
            onDismiss = onDismiss,
            contentPadding = 0.dp
        ) {
            SheetAction(
                label = "Prep",
                hint = "Sermon notes, highlights, PDF editing, convert & share",
                icon = L.drawable.lucide_ic_pencil,
                tint = Ink.accent,
                onClick = {
                    onDismiss()
                    onOpenPrep()
                }
            )
            SheetAction(
                label = "Add devotion",
                hint = "Publish a daily text or video encouragement",
                icon = L.drawable.lucide_ic_bookmark,
                onClick = {
                    onDismiss()
                    onAddDevotion()
                }
            )
            SheetAction(
                label = "Record video",
                hint = "Capture a live message with your camera",
                icon = L.drawable.lucide_ic_video,
                onClick = {
                    onDismiss()
                    onRecordVideo()
                }
            )
            SheetAction(
                label = "Upload video or audio",
                hint = "Choose a sermon recording or song from your phone",
                icon = L.drawable.lucide_ic_film,
                onClick = {
                    onDismiss()
                    onPickVideoOrAudio()
                }
            )
            SheetAction(
                label = "Import from YouTube",
                hint = if (youtubeAccountEmail.isNullOrBlank()) "Paste a video link or connect a church channel" else "Connected: $youtubeAccountEmail",
                icon = L.drawable.lucide_ic_upload,
                tint = Ink.accent,
                onClick = { showYouTubeConnect = true }
            )
            SheetAction(
                label = "Upload photo",
                hint = "Share fellowship photos, flyers, or announcements",
                icon = L.drawable.lucide_ic_image,
                onClick = {
                    onDismiss()
                    onPickPhoto()
                }
            )
            SheetAction(
                label = "Upload document or notes",
                hint = "Share PDFs, study guides, or sermon outlines",
                icon = L.drawable.lucide_ic_file_text,
                onClick = {
                    onDismiss()
                    onPickDocument()
                }
            )
        }
    }
}
