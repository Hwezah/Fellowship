package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.model.AudienceGroups
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Field
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.ui.components.Tap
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
    onPickPhotoWithMeta: (title: String, caption: String, author: String) -> Unit = { _, _, _ -> onPickPhoto() },
    onPickDocument: () -> Unit,
    onUploadToYouTube: (title: String, description: String, visibility: String, madeForKids: Boolean, tags: String) -> Unit = { _, _, _, _, _ -> },
    onSetUploadMeta: (audience: String, isSeries: Boolean, seriesName: String) -> Unit = { _, _, _ -> },
    onSaveEvent: (title: String, host: String, speaker: String, location: String, date: String, time: String, schedule: String) -> Unit = { _, _, _, _, _, _, _ -> }
) {
    var showYouTubeConnect by remember { mutableStateOf(false) }
    var showPhotoForm by remember { mutableStateOf(false) }
    var showEventForm by remember { mutableStateOf(false) }
    var audience by remember { mutableStateOf("All") }
    var isSeries by remember { mutableStateOf(false) }
    var seriesName by remember { mutableStateOf("") }

    fun commitMeta() = onSetUploadMeta(audience, isSeries, seriesName)

    if (showEventForm) {
        var eventTitle by remember { mutableStateOf("") }
        var eventHost by remember { mutableStateOf("") }
        var eventSpeaker by remember { mutableStateOf("") }
        var eventLocation by remember { mutableStateOf("") }
        var eventDate by remember { mutableStateOf("") }
        var eventTime by remember { mutableStateOf("") }
        var eventSchedule by remember { mutableStateOf("") }
        BottomSheet(
            title = "New Church Event",
            onDismiss = { showEventForm = false },
            rail = Ink.accent
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Publish an upcoming programme banner on the Home screen.",
                    style = Type.body
                )
                Field(
                    value = eventTitle,
                    onValue = { eventTitle = it },
                    placeholder = "Event title (e.g. Youth Fellowship Night)",
                    leading = L.drawable.lucide_ic_bookmark
                )
                Field(
                    value = eventHost,
                    onValue = { eventHost = it },
                    placeholder = "Host (e.g. Jehovah Ezer Home Church)",
                    leading = L.drawable.lucide_ic_user
                )
                Field(
                    value = eventSpeaker,
                    onValue = { eventSpeaker = it },
                    placeholder = "Lead speaker / preacher",
                    leading = L.drawable.lucide_ic_user
                )
                Field(
                    value = eventLocation,
                    onValue = { eventLocation = it },
                    placeholder = "Location"
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Box(modifier = Modifier.weight(1f)) {
                        Field(
                            value = eventDate,
                            onValue = { eventDate = it },
                            placeholder = "Date (e.g. Sun, Jan 10)"
                        )
                    }
                    Box(modifier = Modifier.weight(1f)) {
                        Field(
                            value = eventTime,
                            onValue = { eventTime = it },
                            placeholder = "Time (e.g. 9:00 AM)"
                        )
                    }
                }
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 104.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.text.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (eventSchedule.isEmpty()) {
                        Text(
                            text = "Programme schedule (one item per line)\n9:00 AM – Praise & Worship\n10:00 AM – Word",
                            style = Type.body.copy(color = Ink.faint)
                        )
                    }
                    BasicTextField(
                        value = eventSchedule,
                        onValueChange = { eventSchedule = it },
                        textStyle = Type.body.copy(color = Ink.text, lineHeight = 20.sp),
                        cursorBrush = SolidColor(Ink.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 80.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.accent)
                        .clickable {
                            if (eventTitle.isNotBlank()) {
                                onSaveEvent(
                                    eventTitle.trim(),
                                    eventHost.trim(),
                                    eventSpeaker.trim(),
                                    eventLocation.trim(),
                                    eventDate.trim(),
                                    eventTime.trim(),
                                    eventSchedule.trim()
                                )
                                showEventForm = false
                                onDismiss()
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Publish Event",
                        style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    } else if (showPhotoForm) {
        var photoTitle by remember { mutableStateOf("") }
        var photoCaption by remember { mutableStateOf("") }
        var photoAuthor by remember { mutableStateOf("") }
        BottomSheet(
            title = "Upload photo",
            onDismiss = { showPhotoForm = false },
            rail = Ink.accent
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Add a title and accompanying text, then choose one or more photos from your phone.",
                    style = Type.body
                )
                Field(
                    value = photoTitle,
                    onValue = { photoTitle = it },
                    placeholder = "Title (e.g. Sunday Fellowship)",
                    leading = L.drawable.lucide_ic_image
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.text.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (photoCaption.isEmpty()) {
                        Text(
                            text = "Write text or announcement to accompany the photo...",
                            style = Type.body.copy(color = Ink.faint)
                        )
                    }
                    BasicTextField(
                        value = photoCaption,
                        onValueChange = { photoCaption = it },
                        textStyle = Type.body.copy(color = Ink.text),
                        cursorBrush = SolidColor(Ink.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 72.dp)
                    )
                }
                Field(
                    value = photoAuthor,
                    onValue = { photoAuthor = it },
                    placeholder = "Posted by / speaker (optional)",
                    leading = L.drawable.lucide_ic_user
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.accent)
                        .clickable {
                            commitMeta()
                            onDismiss()
                            onPickPhotoWithMeta(
                                photoTitle.trim(),
                                photoCaption.trim(),
                                photoAuthor.trim()
                            )
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Choose photo(s) & upload",
                        style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    } else if (showYouTubeConnect) {
        var ytTitle by remember { mutableStateOf("") }
        var ytDescription by remember { mutableStateOf("") }
        var ytVisibility by remember { mutableStateOf("Public") }
        var ytMadeForKids by remember { mutableStateOf(false) }
        var ytTags by remember { mutableStateOf("") }
        BottomSheet(
            title = "Upload to YouTube",
            onDismiss = { showYouTubeConnect = false },
            rail = Ink.accent
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Fill in YouTube's upload details, then pick the video to open YouTube Upload. Public videos sync automatically into Jehovah Ezer.",
                    style = Type.body
                )
                Field(
                    value = ytTitle,
                    onValue = { ytTitle = it },
                    placeholder = "Video title (required)",
                    leading = L.drawable.lucide_ic_video
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 92.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Ink.text.copy(alpha = 0.06f))
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (ytDescription.isEmpty()) {
                        Text(
                            text = "Description (scripture, speaker, church notes...)",
                            style = Type.body.copy(color = Ink.faint)
                        )
                    }
                    BasicTextField(
                        value = ytDescription,
                        onValueChange = { ytDescription = it },
                        textStyle = Type.body.copy(color = Ink.text, lineHeight = 20.sp),
                        cursorBrush = SolidColor(Ink.accent),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 68.dp)
                    )
                }
                Text(
                    text = "VISIBILITY",
                    style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf("Public", "Unlisted", "Private").forEach { vis ->
                        val active = ytVisibility == vis
                        Tap(onClick = { ytVisibility = vis }, shape = RoundedCornerShape(50)) {
                            Box(
                                modifier = Modifier
                                    .background(if (active) Ink.accent else Ink.text.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = vis,
                                    style = Type.meta.copy(
                                        color = if (active) Ink.onAccent else Ink.text,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    )
                                )
                            }
                        }
                    }
                }
                Text(
                    text = "AUDIENCE (MADE FOR KIDS)",
                    style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp)
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "No, not for kids", true to "Yes, made for kids").forEach { (flag, label) ->
                        val active = ytMadeForKids == flag
                        Tap(onClick = { ytMadeForKids = flag }, shape = RoundedCornerShape(50)) {
                            Box(
                                modifier = Modifier
                                    .background(if (active) Ink.monoSelectedBg else Ink.text.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = Type.meta.copy(
                                        color = if (active) Ink.monoSelectedFg else Ink.text,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.sp
                                    )
                                )
                            }
                        }
                    }
                }
                Field(
                    value = ytTags,
                    onValue = { ytTags = it },
                    placeholder = "Tags (optional, comma-separated)"
                )
                Spacer(Modifier.height(4.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.accent)
                        .clickable {
                            if (ytTitle.isNotBlank()) {
                                commitMeta()
                                showYouTubeConnect = false
                                onDismiss()
                                onUploadToYouTube(
                                    ytTitle.trim(),
                                    ytDescription.trim(),
                                    ytVisibility,
                                    ytMadeForKids,
                                    ytTags.trim()
                                )
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Choose video & open YouTube",
                        style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
                    )
                }
                Spacer(Modifier.height(8.dp))
            }
        }
    } else {
        BottomSheet(
            title = "Share to Jehovah Ezer",
            onDismiss = onDismiss,
            contentPadding = 0.dp
        ) {
            // Audience & Series selector applied to the next upload/recording/import
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "AUDIENCE & FORMAT",
                        style = Type.overline.copy(color = Ink.accent, fontSize = 11.sp)
                    )
                    Text(
                        text = "EVENTS",
                        style = Type.overline.copy(
                            color = Ink.text,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .clickable { showEventForm = true }
                            .padding(horizontal = 6.dp, vertical = 2.dp)
                    )
                }
                Spacer(Modifier.height(4.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    AudienceGroups.all.forEach { group ->
                        val active = audience == group
                        Tap(
                            onClick = { audience = group },
                            shape = RoundedCornerShape(50)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(if (active) Ink.monoSelectedBg else Ink.text.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = group,
                                    style = Type.meta.copy(
                                        color = if (active) Ink.monoSelectedFg else Ink.text,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    )
                                )
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(false to "One-time", true to "Series").forEach { (flag, label) ->
                        val active = isSeries == flag
                        Tap(
                            onClick = { isSeries = flag },
                            shape = RoundedCornerShape(50)
                        ) {
                            Box(
                                modifier = Modifier
                                    .background(if (active) Ink.accent else Ink.text.copy(alpha = 0.08f))
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = label,
                                    style = Type.meta.copy(
                                        color = if (active) Ink.onAccent else Ink.text,
                                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                                        fontSize = 12.5.sp
                                    )
                                )
                            }
                        }
                    }
                }
                if (isSeries) {
                    Field(
                        value = seriesName,
                        onValue = { seriesName = it },
                        placeholder = "Series name (e.g. Faith Foundations)"
                    )
                }
                Spacer(Modifier.height(2.dp))
            }

            SheetAction(
                label = "Upload photo",
                hint = "Share one or more event photos with title & text",
                icon = L.drawable.lucide_ic_image,
                tint = Ink.accent,
                onClick = {
                    commitMeta()
                    showPhotoForm = true
                }
            )
            SheetAction(
                label = "Upload video or audio",
                hint = "Choose a sermon recording or song from your phone",
                icon = L.drawable.lucide_ic_film,
                onClick = {
                    commitMeta()
                    onDismiss()
                    onPickVideoOrAudio()
                }
            )
            SheetAction(
                label = "Record video",
                hint = "Capture a live message with your camera",
                icon = L.drawable.lucide_ic_video,
                onClick = {
                    commitMeta()
                    onDismiss()
                    onRecordVideo()
                }
            )
            SheetAction(
                label = "Add devotion",
                hint = "Publish a daily text or video encouragement",
                icon = L.drawable.lucide_ic_bookmark,
                onClick = {
                    commitMeta()
                    onDismiss()
                    onAddDevotion()
                }
            )
            SheetAction(
                label = "Prep",
                hint = "Sermon notes, highlights, PDF editing, convert & share",
                icon = L.drawable.lucide_ic_pencil,
                onClick = {
                    onDismiss()
                    onOpenPrep()
                }
            )
            SheetAction(
                label = "Upload document or notes",
                hint = "Share PDFs, study guides, or sermon outlines",
                icon = L.drawable.lucide_ic_file_text,
                onClick = {
                    commitMeta()
                    onDismiss()
                    onPickDocument()
                }
            )
            SheetAction(
                label = "Upload to YouTube",
                hint = "Publish to your channel — auto-syncs to Home & Library",
                icon = L.drawable.lucide_ic_upload,
                onClick = {
                    commitMeta()
                    showYouTubeConnect = true
                }
            )
        }
    }
}
