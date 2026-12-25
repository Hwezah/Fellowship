package com.fellowship.app.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.model.AdminLock
import com.fellowship.app.model.DevotionItem
import com.fellowship.app.model.DevotionStore
import com.fellowship.app.model.DevotionType
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.components.BarChoices
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.Field
import com.fellowship.app.ui.components.InlineMessagePlayer
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.components.SheetAction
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
    onAuthAction: (String) -> Unit,
    openAddDevotionTrigger: Int = 0,
    onConsumedAddDevotionTrigger: () -> Unit = {}
) {
    val context = LocalContext.current
    val devotionStore = remember(context) { DevotionStore(context) }
    var devotions by remember { mutableStateOf(devotionStore.load()) }
    var showAddDevotion by remember { mutableStateOf(false) }
    LaunchedEffect(openAddDevotionTrigger) {
        if (openAddDevotionTrigger > 0) {
            showAddDevotion = true
            onConsumedAddDevotionTrigger()
        }
    }
    var showAboutChurch by remember { mutableStateOf(false) }
    var readingDevotion by remember { mutableStateOf<DevotionItem?>(null) }

    var playingLatestInline by remember { mutableStateOf(false) }
    var playingDevotionId by remember { mutableStateOf<String?>(null) }
    var fullscreenItem by remember { mutableStateOf<MessageItem?>(null) }

    Box(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
        ) {
            Spacer(Modifier.height(14.dp))
            val aboutArrowRotation by animateFloatAsState(
                targetValue = if (showAboutChurch) 180f else 0f,
                animationSpec = tween(220),
                label = "aboutArrow"
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Welcome", style = Type.hero)
                Tap(
                    onClick = { showAboutChurch = !showAboutChurch },
                    shape = CircleShape,
                    modifier = Modifier.size(44.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Lc(
                            icon = L.drawable.lucide_ic_chevron_down,
                            tint = Ink.text,
                            size = 28.dp,
                            modifier = Modifier.rotate(aboutArrowRotation)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showAboutChurch,
                enter = expandVertically(tween(240)) + fadeIn(tween(220)),
                exit = shrinkVertically(tween(200)) + fadeOut(tween(180))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 12.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Ink.surface).grain()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "ABOUT THE FELLOWSHIP",
                            style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp)
                        )
                        Text(
                            text = "Jehovah Ezer",
                            style = Type.display.copy(fontSize = 22.sp, fontWeight = FontWeight.Bold)
                        )
                        Text(
                            text = "A home-based Fellowship holding in Magere Seeta. Come fellowship with us.",
                            style = Type.body.copy(color = Ink.muted, fontSize = 14.sp, lineHeight = 20.sp)
                        )
                    }
                    Text(
                        text = "PROGRAMMES",
                        style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp)
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        ChurchProgrammeRow(
                            title = "Sunday Service",
                            detail = "Main Church Fellowship",
                            time = "10:00 AM – 1:00 PM"
                        )
                        ChurchProgrammeRow(
                            title = "Bible Studies",
                            detail = "Tuesday",
                            time = "6:00 PM – 8:00 PM"
                        )
                        ChurchProgrammeRow(
                            title = "Outreach",
                            detail = "Buyinja",
                            time = "Saturday"
                        )
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Latest Message hero card (WatchHub large 16:9 with inline playback)
            Text(text = "Latest Message", style = Type.display)
            Spacer(Modifier.height(10.dp))

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .clip(RoundedCornerShape(10.dp))
            ) {
                if (playingLatestInline && fullscreenItem == null) {
                    InlineMessagePlayer(
                        item = latestMessage,
                        modifier = Modifier.fillMaxSize(),
                        onExpand = { fullscreenItem = latestMessage }
                    )
                } else {
                    VideoThumbnailCard(
                        thumbnailRes = latestMessage.thumbnailRes,
                        playButtonSize = 60.dp,
                        cornerRadius = 10.dp,
                        onClick = {
                            playingDevotionId = null
                            playingLatestInline = true
                        }
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenMessage(latestMessage) },
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = latestMessage.title,
                        style = Type.title.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "${latestMessage.speaker}  |  ${latestMessage.date}  |  ${latestMessage.duration}",
                        style = Type.meta.copy(color = Ink.muted, fontSize = 12.sp),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Spacer(Modifier.width(8.dp))
                Tap(
                    onClick = { onDownloadLatest(latestMessage) },
                    shape = CircleShape,
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Lc(
                            icon = if (isLatestDownloaded) L.drawable.lucide_ic_check else R.drawable.ic_download,
                            tint = if (isLatestDownloaded) Ink.download else Ink.text,
                            size = 26.dp
                        )
                    }
                }
            }

            // Daily Devotions (Admin can add Video or Text blocks)
            Spacer(Modifier.height(28.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(text = "Devotions", style = Type.display)
                    Text(text = "Daily video & text encouragement", style = Type.meta)
                }
                Tap(
                    onClick = { AdminLock.requireAdmin("Enter admin PIN to add a devotion") { showAddDevotion = true } },
                    shape = RoundedCornerShape(50)
                ) {
                    Row(
                        modifier = Modifier
                            .background(Ink.monoSelectedBg)
                            .padding(horizontal = 16.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Lc(icon = L.drawable.lucide_ic_plus, tint = Ink.monoSelectedFg, size = 20.dp)
                        Text(
                            text = "Add",
                            style = Type.label.copy(
                                color = Ink.monoSelectedFg,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                    }
                }
            }

            Spacer(Modifier.height(14.dp))

            devotions.forEach { dev ->
                if (dev.type == DevotionType.VIDEO) {
                    val asMsg = MessageItem(
                        id = dev.id,
                        title = dev.title,
                        speaker = dev.author,
                        date = dev.date,
                        duration = dev.duration.ifBlank { "Video" },
                        thumbnailRes = dev.thumbnailRes,
                        description = dev.body,
                        videoUrl = dev.videoUrl
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 20.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(10.dp))
                        ) {
                            if (playingDevotionId == dev.id && fullscreenItem == null) {
                                InlineMessagePlayer(
                                    item = asMsg,
                                    modifier = Modifier.fillMaxSize(),
                                    onExpand = { fullscreenItem = asMsg }
                                )
                            } else {
                                VideoThumbnailCard(
                                    thumbnailRes = dev.thumbnailRes,
                                    playButtonSize = 52.dp,
                                    cornerRadius = 10.dp,
                                    onClick = {
                                        playingLatestInline = false
                                        playingDevotionId = dev.id
                                    }
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { readingDevotion = dev },
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = buildString {
                                        append("VIDEO DEVOTION")
                                        if (dev.scriptureRef.isNotBlank()) append("  ·  ${dev.scriptureRef.uppercase()}")
                                    },
                                    style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp)
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    text = dev.title,
                                    style = Type.title.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${dev.author}  |  ${dev.date}",
                                    style = Type.meta.copy(color = Ink.muted, fontSize = 12.sp)
                                )
                            }
                            Tap(
                                onClick = { readingDevotion = dev },
                                shape = CircleShape,
                                modifier = Modifier.size(34.dp)
                            ) {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Lc(icon = L.drawable.lucide_ic_ellipsis_vertical, tint = Ink.muted, size = 22.dp)
                                }
                            }
                        }
                        if (dev.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = dev.body,
                                style = Type.body.copy(color = Ink.muted, fontSize = 13.sp, lineHeight = 19.sp),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    // Text devotion block — sleek borderless WatchHub surface card
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 14.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Ink.surface).grain()
                            .clickable { readingDevotion = dev }
                            .padding(16.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = buildString {
                                    append("TEXT DEVOTION")
                                    if (dev.scriptureRef.isNotBlank()) append("  ·  ${dev.scriptureRef.uppercase()}")
                                },
                                style = Type.overline.copy(color = Ink.accent, fontSize = 10.sp),
                                modifier = Modifier.weight(1f)
                            )
                            Lc(icon = L.drawable.lucide_ic_chevron_right, tint = Ink.muted, size = 24.dp)
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = dev.title,
                            style = Type.title.copy(fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
                        )
                        if (dev.body.isNotBlank()) {
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = dev.body,
                                style = Type.body.copy(color = Ink.muted, fontSize = 14.sp, lineHeight = 20.sp),
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Text(
                            text = "${dev.author}  ·  ${dev.date}",
                            style = Type.meta.copy(color = Ink.faint, fontSize = 12.sp)
                        )
                    }
                }
            }

            if (showFeatured) {
                Spacer(Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Ink.surface).grain()
                        .padding(horizontal = 18.dp, vertical = 20.dp)
                ) {
                    Text(
                        text = "RESOURCES & NOTES",
                        style = Type.overline.copy(color = Ink.muted)
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "Featured this month",
                        style = Type.display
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

            Spacer(Modifier.height(110.dp))
        }

        // Fullscreen player overlay
        fullscreenItem?.let { fsItem ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                InlineMessagePlayer(
                    item = fsItem,
                    modifier = Modifier.fillMaxSize(),
                    fullscreen = true,
                    onExpand = { fullscreenItem = null }
                )
            }
        }
    }

    // Admin Add Devotion sheet (Text or Video block)
    if (showAddDevotion) {
        var typeIndex by remember { mutableIntStateOf(0) } // 0 = Text, 1 = Video
        var title by remember { mutableStateOf("") }
        var scriptureRef by remember { mutableStateOf("") }
        var body by remember { mutableStateOf("") }
        var videoUrl by remember { mutableStateOf("") }
        var author by remember { mutableStateOf("Pastor Penny") }

        BottomSheet(
            title = "New Devotion",
            onDismiss = { showAddDevotion = false }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                BarChoices(
                    options = listOf("Text block", "Video block"),
                    selectedIndex = typeIndex,
                    onPick = { typeIndex = it }
                )

                Field(
                    value = title,
                    onValue = { title = it },
                    placeholder = "Title (e.g. Peace in the Storm)"
                )

                Field(
                    value = scriptureRef,
                    onValue = { scriptureRef = it },
                    placeholder = "Scripture reference (optional, e.g. John 14:27)"
                )

                if (typeIndex == 1) {
                    Field(
                        value = videoUrl,
                        onValue = { videoUrl = it },
                        placeholder = "Video URL (YouTube or direct MP4)",
                        leading = L.drawable.lucide_ic_link
                    )
                }

                // Clean borderless multiline body editor matching WatchHub's subtle fill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 96.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(
                            when {
                                !Ink.isDark -> Ink.text.copy(alpha = 0.05f)
                                Ink.isAmoled -> Ink.text.copy(alpha = 0.03f)
                                else -> Ink.text.copy(alpha = 0.05f)
                            }
                        )
                        .padding(horizontal = 14.dp, vertical = 12.dp)
                ) {
                    if (body.isEmpty()) {
                        Text(
                            text = if (typeIndex == 1) "Short summary or prayer..." else "Write today's devotion text...",
                            style = Type.body.copy(color = Ink.faint)
                        )
                    }
                    BasicTextField(
                        value = body,
                        onValueChange = { body = it },
                        textStyle = Type.body.copy(color = Ink.text, lineHeight = 21.sp),
                        cursorBrush = SolidColor(Ink.text),
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Field(
                    value = author,
                    onValue = { author = it },
                    placeholder = "Author / Speaker"
                )

                Tap(
                    onClick = {
                        if (title.isBlank()) {
                            Toast.makeText(context, "Add a title first", Toast.LENGTH_SHORT).show()
                        } else {
                            val chosenType = if (typeIndex == 1) DevotionType.VIDEO else DevotionType.TEXT
                            devotions = devotionStore.add(
                                type = chosenType,
                                title = title,
                                scriptureRef = scriptureRef,
                                body = body,
                                author = author,
                                videoUrl = if (chosenType == DevotionType.VIDEO) videoUrl else null
                            )
                            Toast.makeText(context, "Devotion published", Toast.LENGTH_SHORT).show()
                            showAddDevotion = false
                        }
                    },
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .background(Ink.monoSelectedBg),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Publish Devotion",
                            style = Type.label.copy(color = Ink.monoSelectedFg, fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        }
    }

    // Full devotion reader & actions sheet
    readingDevotion?.let { dev ->
        BottomSheet(
            title = dev.title,
            onDismiss = { readingDevotion = null }
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = buildString {
                        append(if (dev.type == DevotionType.VIDEO) "Video Devotion" else "Text Devotion")
                        if (dev.scriptureRef.isNotBlank()) append("  ·  ${dev.scriptureRef}")
                        append("  ·  ${dev.author}  ·  ${dev.date}")
                    },
                    style = Type.meta.copy(color = Ink.accent)
                )
                if (dev.body.isNotBlank()) {
                    Text(
                        text = dev.body,
                        style = Type.body.copy(color = Ink.text, lineHeight = 22.sp)
                    )
                }
                Spacer(Modifier.height(6.dp))
                SheetAction(
                    label = "Copy text",
                    horizontalPadding = 0.dp,
                    icon = L.drawable.lucide_ic_copy,
                    onClick = {
                        val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        val text = "${dev.title}\n${dev.scriptureRef}\n\n${dev.body}".trim()
                        cb.setPrimaryClip(ClipData.newPlainText("Devotion", text))
                        Toast.makeText(context, "Devotion copied", Toast.LENGTH_SHORT).show()
                    }
                )
                SheetAction(
                    label = "Share",
                    horizontalPadding = 0.dp,
                    icon = L.drawable.lucide_ic_share_2,
                    onClick = {
                        val shareText = "${dev.title}${if (dev.scriptureRef.isNotBlank()) " (${dev.scriptureRef})" else ""}\n\n${dev.body}".trim()
                        val intent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_TEXT, shareText)
                        }
                        context.startActivity(Intent.createChooser(intent, "Share devotion"))
                    }
                )
                SheetAction(
                    label = "Delete devotion",
                    horizontalPadding = 0.dp,
                    icon = L.drawable.lucide_ic_trash_2,
                    tint = Ink.danger,
                    onClick = {
                        AdminLock.requireAdmin("Enter admin PIN to delete this devotion") {
                            devotions = devotionStore.delete(dev.id)
                            if (playingDevotionId == dev.id) playingDevotionId = null
                            readingDevotion = null
                            Toast.makeText(context, "Devotion removed", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
        }
    }
}

@Composable
private fun ChurchProgrammeRow(
    title: String,
    detail: String,
    time: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .background(Ink.surface2).grain()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = Type.label.copy(color = Ink.text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            )
            Text(
                text = detail,
                style = Type.meta.copy(color = Ink.muted, fontSize = 12.sp)
            )
        }
        Text(
            text = time,
            style = Type.meta.copy(color = Ink.text, fontWeight = FontWeight.Medium, fontSize = 12.sp)
        )
    }
}
