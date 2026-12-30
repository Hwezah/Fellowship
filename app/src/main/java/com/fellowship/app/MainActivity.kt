package com.fellowship.app

import androidx.activity.compose.BackHandler
import android.Manifest
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Row
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.fellowship.app.ui.components.Lc
import kotlinx.coroutines.delay
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.unit.dp
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import android.graphics.Color as AndroidColor
import android.view.WindowManager
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.fellowship.app.downloads.DownloadHelper
import com.fellowship.app.downloads.MediaFormat
import com.fellowship.app.model.AdminLock
import com.fellowship.app.model.AdminLockSheet
import com.fellowship.app.model.ChurchEventStore
import com.fellowship.app.model.MessageItem
import com.fellowship.app.model.CloudStorage
import com.fellowship.app.model.CloudUploadResult
import com.fellowship.app.model.LocalUploadsStore
import com.fellowship.app.model.YouTubeChannelSync
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.OpenSheets
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.ui.components.FellowshipBottomNav
import com.fellowship.app.ui.components.NavTab
import com.fellowship.app.ui.components.UpdateBanner
import com.fellowship.app.ui.screens.BibleScreen
import com.fellowship.app.ui.screens.HomeScreen
import com.fellowship.app.ui.screens.LibraryScreen
import com.fellowship.app.ui.screens.SearchScreen
import com.fellowship.app.ui.screens.MessagesScreen
import com.fellowship.app.ui.screens.RolePickerScreen
import com.fellowship.app.ui.screens.SettingsScreen
import com.fellowship.app.ui.screens.PrepScreen
import com.fellowship.app.ui.screens.UploadSheet
import com.fellowship.app.ui.theme.*
import com.fellowship.app.update.AutoUpdater
import com.fellowship.app.update.UpdateInfo
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val crashFile = File(filesDir, "last_crash.txt")
        val prevHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val report = "${throwable::class.java.name}: ${throwable.message}\n\n${throwable.stackTraceToString().take(4000)}"
                crashFile.writeText(report)
            } catch (_: Throwable) {}
            prevHandler?.uncaughtException(thread, throwable)
        }
        super.onCreate(savedInstanceState)
        applyImmersiveFullscreen()
        AdminLock.init(this)

        if (crashFile.exists()) {
            val report = runCatching { crashFile.readText() }.getOrDefault("Unable to read crash log.")
            showCrashView(report, crashFile)
            return
        }

        try {
            setContent {
                val context = LocalContext.current
                var settings by remember { mutableStateOf(SettingsStore.load(context)) }
                FellowshipTheme(settings = settings) {
                    androidx.compose.runtime.CompositionLocalProvider(
                        com.fellowship.app.ui.components.LocalSheetGradient provides (settings.bgGradient != "None")
                    ) {
                    FellowshipApp(
                        settings = settings,
                        onUpdateSettings = { updated ->
                            settings = updated
                            SettingsStore.save(context, updated)
                        }
                    )
                    }
                }
            }
        } catch (t: Throwable) {
            val report = "${t::class.java.name}: ${t.message}\n\n${t.stackTraceToString().take(4000)}"
            runCatching { crashFile.writeText(report) }
            showCrashView(report, crashFile)
        }
    }

    private fun applyImmersiveFullscreen() {
        WindowCompat.setDecorFitsSystemWindows(window, false)
        @Suppress("DEPRECATION")
        window.statusBarColor = AndroidColor.TRANSPARENT
        @Suppress("DEPRECATION")
        window.navigationBarColor = AndroidColor.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            window.attributes = window.attributes.apply {
                layoutInDisplayCutoutMode =
                    WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES
            }
        }
        WindowInsetsControllerCompat(window, window.decorView).apply {
            systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersiveFullscreen()
    }

    private fun showCrashView(report: String, crashFile: File) {
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.BLACK)
            setPadding(36, 96, 36, 48)
        }
        val title = android.widget.TextView(this).apply {
            text = "Jehovah Ezer Crash Log"
            setTextColor(android.graphics.Color.parseColor("#FF4B6E"))
            textSize = 20f
            setPadding(0, 0, 0, 16)
        }
        val copyBtn = android.widget.Button(this).apply {
            text = "Copy Crash Log"
            setOnClickListener {
                val cm = getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                cm.setPrimaryClip(android.content.ClipData.newPlainText("fellowship_crash", report))
                Toast.makeText(this@MainActivity, "Copied!", Toast.LENGTH_SHORT).show()
            }
        }
        val retryBtn = android.widget.Button(this).apply {
            text = "Clear & Retry App"
            setOnClickListener {
                crashFile.delete()
                recreate()
            }
        }
        val scroll = android.widget.ScrollView(this)
        val body = android.widget.TextView(this).apply {
            text = report
            setTextColor(android.graphics.Color.WHITE)
            textSize = 12f
            setPadding(0, 24, 0, 24)
            setTextIsSelectable(true)
        }
        scroll.addView(body)
        root.addView(title)
        root.addView(copyBtn)
        root.addView(retryBtn)
        root.addView(scroll)
        setContentView(root)
    }
}

@Composable
private fun FellowshipApp(
    settings: AppSettings,
    onUpdateSettings: (AppSettings) -> Unit
) {
    val context = LocalContext.current
    val appScope = rememberCoroutineScope()
    var localUploads by remember { mutableStateOf(LocalUploadsStore.load(context)) }
    var cloudMessages by remember { mutableStateOf(CloudStorage.loadCachedMessages(context)) }
    var youtubeMessages by remember { mutableStateOf(YouTubeChannelSync.loadCachedMessages(context)) }
    var churchEvents by remember { mutableStateOf(ChurchEventStore.load(context)) }
    val messages = remember(cloudMessages, localUploads, youtubeMessages) {
        val dateFmt = java.text.SimpleDateFormat("MMM d, yyyy", java.util.Locale.US)
        fun sortKey(m: MessageItem): Long {
            if (m.publishedAtMs > 0L) return m.publishedAtMs
            return runCatching { dateFmt.parse(m.date)?.time ?: 0L }.getOrDefault(0L)
        }
        (cloudMessages + localUploads + youtubeMessages)
            .distinctBy { it.id }
            .sortedByDescending { sortKey(it) }
    }
    var lastRecordingFile by remember { mutableStateOf<File?>(null) }
    var pendingAudience by remember { mutableStateOf("All") }
    var pendingIsSeries by remember { mutableStateOf(false) }
    var pendingSeriesName by remember { mutableStateOf("") }
    var pendingPhotoTitle by remember { mutableStateOf("") }
    var pendingPhotoCaption by remember { mutableStateOf("") }
    var pendingPhotoAuthor by remember { mutableStateOf("") }
    var pendingYtTitle by remember { mutableStateOf("") }
    var pendingYtDesc by remember { mutableStateOf("") }
    var pendingYtVisibility by remember { mutableStateOf("Public") }
    var pendingYtKids by remember { mutableStateOf(false) }
    var pendingYtTags by remember { mutableStateOf("") }

    fun pushToCloud(item: MessageItem, kind: String) {
        if (!CloudStorage.canUpload(context)) return
        val filePath = item.videoUrl?.let { android.net.Uri.parse(it).path } ?: return
        val file = File(filePath)
        if (!file.exists()) return
        Toast.makeText(context, "Uploading to Cloudflare R2…", Toast.LENGTH_SHORT).show()
        appScope.launch {
            when (val res = CloudStorage.uploadFile(context, file, item, kind)) {
                is CloudUploadResult.Success -> {
                    cloudMessages = listOf(res.item) + cloudMessages.filterNot { it.id == res.item.id }
                    localUploads = LocalUploadsStore.delete(context, item.id)
                    val msg = if (res.usage.nearCap) {
                        "Uploaded! Warning: ${res.usage.usedLabel} / ${res.usage.maxLabel} used"
                    } else {
                        "Uploaded to cloud (${res.usage.usedLabel} / ${res.usage.maxLabel})"
                    }
                    Toast.makeText(context, msg, Toast.LENGTH_LONG).show()
                }
                is CloudUploadResult.Failure -> {
                    val toastLen = if (res.isCapReached) Toast.LENGTH_LONG else Toast.LENGTH_SHORT
                    Toast.makeText(context, res.message, toastLen).show()
                }
            }
        }
    }

    LaunchedEffect(Unit) {
        val synced = YouTubeChannelSync.syncIfConnected(context)
        if (synced.isNotEmpty()) youtubeMessages = synced
        if (CloudStorage.isConfigured(context)) {
            CloudStorage.syncMessages(context).onSuccess { pulled ->
                cloudMessages = pulled
            }
        }
    }
    var selectedTab by remember { mutableStateOf(NavTab.HOME) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var activeMessage by remember { mutableStateOf<MessageItem?>(messages.firstOrNull()) }
    LaunchedEffect(messages) {
        if (activeMessage == null && messages.isNotEmpty()) activeMessage = messages.first()
    }
    var showUploadSheet by remember { mutableStateOf(false) }
    var isPrepOpen by remember { mutableStateOf(false) }
    var addDevotionTrigger by remember { mutableIntStateOf(0) }
    var showEntrySplash by rememberSaveable { mutableStateOf(true) }
    var selectedRole by rememberSaveable { mutableStateOf<String?>(null) }
    val isAdmin = selectedRole == "ADMIN"
    LaunchedEffect(Unit) {
        if (showEntrySplash) {
            delay(2600L)
            showEntrySplash = false
        }
    }
    var actionMessage by remember { mutableStateOf<MessageItem?>(null) }
    var editingMessage by remember { mutableStateOf<MessageItem?>(null) }

    BackHandler(
        enabled = isPrepOpen || showUploadSheet || actionMessage != null || isSettingsOpen || selectedTab != NavTab.HOME
    ) {
        when {
            isPrepOpen -> isPrepOpen = false
            showUploadSheet -> showUploadSheet = false
            actionMessage != null -> actionMessage = null
            isSettingsOpen -> isSettingsOpen = false
            selectedTab == NavTab.MESSAGES -> selectedTab = NavTab.LIBRARY
            selectedTab != NavTab.HOME -> selectedTab = NavTab.HOME
        }
    }
    var downloadedIds by remember { mutableStateOf(DownloadHelper.getDownloadedIds(context)) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissUpdate by remember { mutableStateOf(false) }
    var pendingUpdateDownloadId by remember { mutableLongStateOf(-1L) }
    val updateDownloading by AutoUpdater.isDownloading.collectAsState()
    val updateReady by AutoUpdater.isReadyToInstall.collectAsState()
    val updateProgress by AutoUpdater.downloadProgress.collectAsState()

    LaunchedEffect(updateDownloading) {
        while (updateDownloading) {
            if (!AutoUpdater.pollDownloadProgress(context)) break
            kotlinx.coroutines.delay(250L)
        }
    }

    val prefs = remember { context.getSharedPreferences("fellowship_prefs", Context.MODE_PRIVATE) }
    var youtubeAccount by remember { mutableStateOf(prefs.getString("youtube_account", null)) }

    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) { AdminLock.backgrounded() }
            if (event == Lifecycle.Event.ON_RESUME) {
                AdminLock.onResumed()
                scope.launch {
                    val fresh = AutoUpdater.checkForUpdate(context)
                    if (fresh != null) {
                        if (fresh.isNewer && fresh.publishedAt != updateInfo?.publishedAt) {
                            dismissUpdate = false
                        }
                        updateInfo = fresh
                        if (fresh.isNewer && !AutoUpdater.isReadyToInstall.value && !AutoUpdater.isDownloading.value) {
                            val id = AutoUpdater.downloadAndPromptInstall(context, fresh)
                            if (id >= 0L) pendingUpdateDownloadId = id
                        }
                    }
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    DisposableEffect(pendingUpdateDownloadId) {
        if (pendingUpdateDownloadId < 0L) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (id == pendingUpdateDownloadId) {
                    AutoUpdater.onDownloadComplete(context, updateInfo)
                }
            }
        }
        val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            context.registerReceiver(receiver, filter, Context.RECEIVER_EXPORTED)
        } else {
            context.registerReceiver(receiver, filter)
        }
        onDispose { context.unregisterReceiver(receiver) }
    }

    val pickMediaLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            val mime = context.contentResolver.getType(uri).orEmpty()
            val isAudio = mime.startsWith("audio/")
            val kind = if (isAudio) "Audio" else "Video"
            val ext = when {
                mime.contains("mpeg") || mime.contains("mp3") -> "mp3"
                mime.contains("wav") -> "wav"
                mime.contains("ogg") -> "ogg"
                mime.contains("aac") -> "aac"
                isAudio -> "m4a"
                else -> "mp4"
            }
            localUploads = LocalUploadsStore.addFromUri(context, uri, kind, ext, pendingAudience, pendingIsSeries, pendingSeriesName)
            localUploads.firstOrNull()?.let { pushToCloud(it, kind) }
            selectedTab = NavTab.LIBRARY
            Toast.makeText(context, "$kind added to Library → All messages", Toast.LENGTH_SHORT).show()
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents()
    ) { uris ->
        if (uris.isNotEmpty()) {
            localUploads = LocalUploadsStore.addMultiplePhotos(
                context, uris,
                pendingAudience, pendingIsSeries, pendingSeriesName,
                customTitle = pendingPhotoTitle,
                customDescription = pendingPhotoCaption,
                customSpeaker = pendingPhotoAuthor
            )
            pendingPhotoTitle = ""
            pendingPhotoCaption = ""
            pendingPhotoAuthor = ""
            localUploads.firstOrNull()?.let { added ->
                if (uris.size == 1) pushToCloud(added, "Photo")
            }
            selectedTab = NavTab.LIBRARY
            val label = if (uris.size > 1) "${uris.size} photos added to Library" else "Photo added to Library"
            Toast.makeText(context, label, Toast.LENGTH_SHORT).show()
        }
    }

    val pickYouTubeVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val fullDesc = buildString {
                if (pendingYtDesc.isNotBlank()) append(pendingYtDesc)
                if (pendingYtTags.isNotBlank()) {
                    if (isNotEmpty()) append("\n\n")
                    append("Tags: ").append(pendingYtTags)
                }
            }
            val clipText = buildString {
                append(pendingYtTitle)
                if (fullDesc.isNotBlank()) append("\n\n").append(fullDesc)
            }
            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
            cm.setPrimaryClip(android.content.ClipData.newPlainText("YouTube Upload", clipText))

            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                type = "video/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_TITLE, pendingYtTitle)
                putExtra(Intent.EXTRA_SUBJECT, pendingYtTitle)
                putExtra(Intent.EXTRA_TEXT, fullDesc)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                setPackage("com.google.android.youtube")
            }
            val launched = runCatching {
                context.startActivity(sendIntent)
                true
            }.getOrDefault(false)
            if (!launched) {
                sendIntent.setPackage(null)
                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Upload video to YouTube")) }
            }
            val kidsNote = if (pendingYtKids) "Yes" else "No"
            Toast.makeText(
                context,
                "Details copied · Set Visibility: $pendingYtVisibility · Kids: $kidsNote",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    val pickDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localUploads = LocalUploadsStore.addFromUri(context, uri, "Document", "pdf", pendingAudience, pendingIsSeries, pendingSeriesName)
            localUploads.firstOrNull()?.let { pushToCloud(it, "Document") }
            selectedTab = NavTab.LIBRARY
            Toast.makeText(context, "Document added to Library", Toast.LENGTH_SHORT).show()
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            lastRecordingFile?.let { file ->
                localUploads = LocalUploadsStore.addRecordedFile(context, file, pendingAudience, pendingIsSeries, pendingSeriesName)
                localUploads.firstOrNull()?.let { pushToCloud(it, "Video") }
                selectedTab = NavTab.LIBRARY
            }
            Toast.makeText(context, "Recording added to Library", Toast.LENGTH_SHORT).show()
        }
    }

    fun startCameraCapture() {
        val recDir = File(context.cacheDir, "recordings").apply { mkdirs() }
        val videoFile = File(recDir, "fellowship_${System.currentTimeMillis()}.mp4")
        lastRecordingFile = videoFile
        val videoUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            videoFile
        )
        captureVideoLauncher.launch(videoUri)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startCameraCapture()
        else Toast.makeText(context, "Camera permission is needed to record video", Toast.LENGTH_SHORT).show()
    }

    val rootModifier = if (isSettingsOpen) {
        Modifier.fillMaxSize().grain()
    } else {
        Modifier.fillMaxSize().ambientBg(settings.bgGradient).grain()
    }

    Box(modifier = Modifier.fillMaxSize()) {
    Scaffold(
        containerColor = Ink.bg,
        bottomBar = {
            if (OpenSheets.count == 0 && !com.fellowship.app.ui.components.FullscreenVideoState.active) {
                FellowshipBottomNav(
                    settings = settings,
                    selectedTab = selectedTab,
                    isSettingsOpen = isSettingsOpen,
                    onSelectTab = {
                        isSettingsOpen = false
                        selectedTab = it
                    },
                    onOpenUpload = { AdminLock.requireAdmin("Enter admin PIN to upload content") { showUploadSheet = true } },
                    onToggleSettings = { isSettingsOpen = !isSettingsOpen },
                showUpload = isAdmin
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = rootModifier.padding(innerPadding)
        ) {
            val info = updateInfo
            if (info != null && info.isNewer && !dismissUpdate) {
                UpdateBanner(
                    info = info,
                    isDownloading = updateDownloading,
                    isReady = updateReady,
                    progress = updateProgress,
                    onUpdateClick = {
                        if (updateReady) {
                            AutoUpdater.launchInstallerIfPresent(context)
                        } else {
                            val id = AutoUpdater.downloadAndPromptInstall(context, info)
                            if (id >= 0L) pendingUpdateDownloadId = id
                            Toast.makeText(context, "Downloading update…", Toast.LENGTH_SHORT).show()
                        }
                    },
                    onDismiss = { dismissUpdate = true }
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                if (isSettingsOpen) {
                    SettingsScreen(
                        settings = settings,
                        youtubeAccount = youtubeAccount,
                        onYouTubeSynced = { pulled -> youtubeMessages = pulled },
                        onCloudSynced = { pulled -> cloudMessages = pulled },
                        onUpdateSettings = onUpdateSettings,
                        onClose = { isSettingsOpen = false }
                    )
                } else {
                    when (selectedTab) {
                        NavTab.HOME -> HomeScreen(
                            latestMessage = messages.firstOrNull(),
                            showFeatured = settings.showFeaturedOnHome,
                            isSettingsOpen = isSettingsOpen,
                            onOpenSettings = { isSettingsOpen = true },
                            isLatestDownloaded = messages.firstOrNull()?.let { downloadedIds.contains(it.id) } ?: false,
                            onDownloadLatest = { item -> actionMessage = item },
                            onOpenMessage = {
                                activeMessage = it
                                selectedTab = NavTab.MESSAGES
                            },
                            openAddDevotionTrigger = addDevotionTrigger,
                            onConsumedAddDevotionTrigger = { addDevotionTrigger = 0 },
                            isAdmin = isAdmin,
                            upcomingEvent = churchEvents.firstOrNull() ?: ChurchEventStore.nextScheduledTemplate(),
                            onDeleteEvent = { id ->
                                churchEvents = ChurchEventStore.delete(context, id)
                            },
                            onAuthAction = { label ->
                                Toast.makeText(context, "$label coming soon", Toast.LENGTH_SHORT).show()
                            }
                        )

                        NavTab.MESSAGES -> MessagesScreen(
                            messages = messages,
                            activeMessage = activeMessage,
                            downloadedIds = downloadedIds,
                            joinedCards = settings.joinedCards,
                            largeCards = settings.largeMessageCards,
                            onSelectMessage = { activeMessage = it },
                            onPlayMessage = {
                                if (it.videoUrl.isNullOrBlank()) Toast.makeText(context, "No media file attached yet", Toast.LENGTH_SHORT).show() else { activeMessage = it }
                            },
                            onDownloadMessage = { item ->
                                actionMessage = item
                            }
                        )

                        NavTab.LIBRARY -> LibraryScreen(
                            messages = messages,
                            downloadedIds = downloadedIds,
                            joinedCards = settings.joinedCards,
                            largeCards = settings.largeMessageCards,
                            onOpenMessage = {
                                activeMessage = it
                                selectedTab = NavTab.MESSAGES
                            },
                            onDownloadOrShare = { actionMessage = it }
                        )

                        NavTab.BIBLE -> BibleScreen(
                            defaultLang = settings.bibleLang
                        )

                        NavTab.SEARCH -> SearchScreen(
                            messages = messages,
                            bibleLang = settings.bibleLang,
                            onOpenMessage = {
                                activeMessage = it
                                selectedTab = NavTab.MESSAGES
                            }
                        )
                    }
                }
            }
        }
    }

    if (!showEntrySplash && selectedRole == null) {
        RolePickerScreen(
            onSelectAdmin = {
                AdminLock.requireAdmin("Enter admin password or PIN") {
                    selectedRole = "ADMIN"
                }
            },
            onSelectGuest = {
                AdminLock.relock()
                selectedRole = "GUEST"
            }
        )
    }

    AnimatedVisibility(
        visible = showEntrySplash,
        exit = fadeOut(tween(450))
    ) {
        JehovahEzerEntrySplash(
            bgGradient = settings.bgGradient,
            onSkip = { showEntrySplash = false }
        )
    }
    }

    val sheetItem = actionMessage
    if (sheetItem != null) {
        val isLocalUpload = localUploads.any { it.id == sheetItem.id }
        val isDownloaded = downloadedIds.contains(sheetItem.id)
        val isCloudItem = cloudMessages.any { it.id == sheetItem.id }
        val isYouTubeItem = sheetItem.id.startsWith("yt_") || youtubeMessages.any { it.id == sheetItem.id }
        BottomSheet(
            title = sheetItem.title,
            onDismiss = { actionMessage = null },
            contentPadding = 0.dp
        ) {
            SheetAction(
                label = "Open",
                hint = "Open and view this content",
                icon = com.composables.icons.lucide.R.drawable.lucide_ic_play,
                tint = Ink.text,
                onClick = {
                    activeMessage = sheetItem
                    selectedTab = NavTab.MESSAGES
                    actionMessage = null
                }
            )
            if (isAdmin && (isLocalUpload || isCloudItem)) {
                SheetAction(
                    label = "Edit details",
                    hint = "Update title, text, or speaker",
                    icon = com.composables.icons.lucide.R.drawable.lucide_ic_pencil,
                    tint = Ink.text,
                    onClick = {
                        editingMessage = sheetItem
                        actionMessage = null
                    }
                )
            }
            SheetAction(
                label = "Share",
                hint = "Opens Android share sheet",
                icon = com.composables.icons.lucide.R.drawable.lucide_ic_share_2,
                tint = Ink.text,
                onClick = {
                    DownloadHelper.shareMessage(context, sheetItem, MediaFormat.NOTES_TXT)
                    actionMessage = null
                }
            )
            if (!isYouTubeItem) {
                SheetAction(
                    label = if (isDownloaded) "Downloaded locally" else "Download",
                    hint = if (sheetItem.duration.equals("Photo", ignoreCase = true)) "Save a copy to your phone" else "Save offline (${if (settings.dataSaverDownloads) settings.dataSaverDownloadsResolution + " Data Saver" else settings.downloadResolution})",
                    icon = if (isDownloaded) com.composables.icons.lucide.R.drawable.lucide_ic_check else com.fellowship.app.R.drawable.ic_download,
                    tint = if (isDownloaded) Ink.download else Ink.text,
                    onClick = {
                        val fmt = if (sheetItem.duration.equals("Photo", ignoreCase = true)) MediaFormat.NOTES_TXT else MediaFormat.VIDEO_MP4
                        DownloadHelper.downloadMessage(context, sheetItem, fmt, if (settings.dataSaverDownloads) settings.dataSaverDownloadsResolution else settings.downloadResolution) { id ->
                            downloadedIds = downloadedIds + id
                        }
                        actionMessage = null
                    }
                )
            }
            if (isLocalUpload || isDownloaded) {
                SheetAction(
                    label = "Delete from my library",
                    hint = "Removes only your local copy (does not affect cloud storage)",
                    icon = com.composables.icons.lucide.R.drawable.lucide_ic_trash_2,
                    tint = Ink.text,
                    onClick = {
                        if (isLocalUpload) {
                            localUploads = LocalUploadsStore.delete(context, sheetItem.id)
                        }
                        if (isDownloaded) {
                            downloadedIds = DownloadHelper.removeDownloaded(context, sheetItem.id)
                        }
                        if (activeMessage?.id == sheetItem.id) {
                            activeMessage = (cloudMessages + localUploads + youtubeMessages).firstOrNull { it.id != sheetItem.id }
                        }
                        actionMessage = null
                        Toast.makeText(context, "Removed from your local library", Toast.LENGTH_SHORT).show()
                    }
                )
            }
            if (isAdmin && isYouTubeItem) {
                SheetAction(
                    label = "Delete message (Admin only)",
                    hint = "Removes from the app only — does not delete from your YouTube channel",
                    icon = com.composables.icons.lucide.R.drawable.lucide_ic_trash_2,
                    tint = Ink.danger,
                    onClick = {
                        val target = sheetItem
                        actionMessage = null
                        AdminLock.requireAdmin("Enter admin PIN to delete message") {
                            youtubeMessages = YouTubeChannelSync.hideVideo(context, target.id)
                            if (activeMessage?.id == target.id) {
                                activeMessage = (cloudMessages + localUploads + youtubeMessages).firstOrNull()
                            }
                            Toast.makeText(context, "Removed from app (still on your YouTube channel)", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }
            if (isAdmin && isCloudItem) {
                SheetAction(
                    label = "Delete from cloud (Admin only)",
                    hint = "Permanently deletes for everyone from Cloudflare R2",
                    icon = com.composables.icons.lucide.R.drawable.lucide_ic_trash_2,
                    tint = Ink.danger,
                    onClick = {
                        val target = sheetItem
                        actionMessage = null
                        AdminLock.requireAdmin("Enter admin PIN to delete from cloud") {
                            if (!CloudStorage.canUpload(context)) {
                                Toast.makeText(context, "Admin Upload Token required in Settings → Cloud Storage", Toast.LENGTH_LONG).show()
                            } else {
                                appScope.launch {
                                    CloudStorage.deleteMessage(context, target.id)
                                        .onSuccess { usage ->
                                            cloudMessages = cloudMessages.filterNot { it.id == target.id }
                                            localUploads = LocalUploadsStore.delete(context, target.id)
                                            downloadedIds = DownloadHelper.removeDownloaded(context, target.id)
                                            if (activeMessage?.id == target.id) {
                                                activeMessage = (cloudMessages + localUploads + youtubeMessages).firstOrNull()
                                            }
                                            Toast.makeText(context, "Deleted from cloud (${usage.usedLabel} / ${usage.maxLabel})", Toast.LENGTH_SHORT).show()
                                        }
                                        .onFailure { err ->
                                            Toast.makeText(context, err.message ?: "Cloud delete failed", Toast.LENGTH_LONG).show()
                                        }
                                }
                            }
                        }
                    }
                )
            }
        }
    }


    val editItem = editingMessage
    if (editItem != null) {
        var editTitle by remember(editItem.id) { mutableStateOf(editItem.title) }
        var editDesc by remember(editItem.id) { mutableStateOf(editItem.description) }
        var editSpeaker by remember(editItem.id) { mutableStateOf(editItem.speaker) }
        BottomSheet(
            title = "Edit details",
            onDismiss = { editingMessage = null }
        ) {
            Column(
                modifier = Modifier.padding(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                com.fellowship.app.ui.components.Field(
                    value = editTitle,
                    onValue = { editTitle = it },
                    placeholder = "Title"
                )
                com.fellowship.app.ui.components.Field(
                    value = editDesc,
                    onValue = { editDesc = it },
                    placeholder = "Accompanying text / description"
                )
                com.fellowship.app.ui.components.Field(
                    value = editSpeaker,
                    onValue = { editSpeaker = it },
                    placeholder = "Author / Speaker"
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .clip(androidx.compose.foundation.shape.RoundedCornerShape(10.dp))
                        .background(Ink.accent)
                        .clickable {
                            val cleanTitle = editTitle.trim().ifBlank { editItem.title }
                            val cleanDesc = editDesc.trim()
                            val cleanSpeaker = editSpeaker.trim().ifBlank { editItem.speaker }
                            localUploads = LocalUploadsStore.updateMeta(
                                context, editItem.id, cleanTitle, cleanDesc, cleanSpeaker
                            )
                            val isCloudEdited = cloudMessages.any { it.id == editItem.id }
                            if (isCloudEdited) {
                                cloudMessages = CloudStorage.updateCachedMessageMeta(
                                    context, editItem.id, cleanTitle, cleanDesc, cleanSpeaker
                                )
                                appScope.launch {
                                    CloudStorage.updateMessageMetaRemote(
                                        context, editItem.id, cleanTitle, cleanDesc, cleanSpeaker
                                    ).onSuccess {
                                        Toast.makeText(context, "Synced live for all members", Toast.LENGTH_SHORT).show()
                                    }.onFailure { err ->
                                        Toast.makeText(context, "Saved on phone (${err.message})", Toast.LENGTH_LONG).show()
                                    }
                                }
                            }
                            val updated = (cloudMessages + localUploads).firstOrNull { it.id == editItem.id }
                            if (updated != null && activeMessage?.id == editItem.id) {
                                activeMessage = updated
                            }
                            editingMessage = null
                            Toast.makeText(context, "Updated!", Toast.LENGTH_SHORT).show()
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Save changes",
                        style = Type.label.copy(color = Ink.onAccent, fontWeight = androidx.compose.ui.text.font.FontWeight.Bold)
                    )
                }
            }
        }
    }

    if (isPrepOpen) {
        PrepScreen(
            onBack = { isPrepOpen = false },
            modifier = Modifier.fillMaxSize()
        )
    }

    if (showUploadSheet) {
        UploadSheet(
            youtubeAccountEmail = youtubeAccount,
            onDismiss = { showUploadSheet = false },
            onSetUploadMeta = { aud, ser, sName ->
                pendingAudience = aud
                pendingIsSeries = ser
                pendingSeriesName = sName
            },
            onOpenPrep = { isPrepOpen = true },
            onAddDevotion = {
                isSettingsOpen = false
                selectedTab = NavTab.HOME
                addDevotionTrigger++
            },
            onRecordVideo = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) startCameraCapture()
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onPickVideoOrAudio = { pickMediaLauncher.launch(arrayOf("video/*", "audio/*")) },
            onPickPhoto = { pickPhotoLauncher.launch("image/*") },
            onPickPhotoWithMeta = { title, caption, author ->
                pendingPhotoTitle = title
                pendingPhotoCaption = caption
                pendingPhotoAuthor = author
                pickPhotoLauncher.launch("image/*")
            },
            onPickDocument = { pickDocLauncher.launch(arrayOf("application/pdf", "text/*", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "*/*")) },
            onUploadToYouTube = { title, desc, vis, kids, tags ->
                pendingYtTitle = title
                pendingYtDesc = desc
                pendingYtVisibility = vis
                pendingYtKids = kids
                pendingYtTags = tags
                pickYouTubeVideoLauncher.launch("video/*")
            },
            onSaveEvent = { title, host, speaker, location, date, time, schedule ->
                churchEvents = ChurchEventStore.add(
                    context, title, host, speaker, location, date, time, schedule
                )
                isSettingsOpen = false
                selectedTab = NavTab.HOME
                Toast.makeText(context, "Event published to Home!", Toast.LENGTH_SHORT).show()
            }
        )
    }

    AdminLockSheet()
}

@Composable
private fun JehovahEzerEntrySplash(
    bgGradient: String,
    onSkip: () -> Unit
) {
    val title = "Jehovah Ezer"
    val emblemScale = remember { Animatable(1.45f) }
    val emblemAlpha = remember { Animatable(0f) }
    val subAlpha = remember { Animatable(0f) }
    val subOffsetY = remember { Animatable(18f) }

    LaunchedEffect(Unit) {
        launch { emblemAlpha.animateTo(1f, tween(380)) }
        launch { emblemScale.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = 240f)) }
        delay(950L)
        launch { subAlpha.animateTo(1f, tween(480)) }
        launch { subOffsetY.animateTo(0f, spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = 220f)) }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.bg)
            .ambientBg(bgGradient)
            .grain()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onSkip
            ),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
            modifier = Modifier.padding(horizontal = 24.dp)
        ) {
            Lc(
                icon = R.drawable.ic_home_church,
                tint = Ink.text,
                size = 60.dp,
                modifier = Modifier.graphicsLayer {
                    scaleX = emblemScale.value
                    scaleY = emblemScale.value
                    alpha = emblemAlpha.value
                }
            )
            Spacer(Modifier.height(18.dp))
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center
            ) {
                title.forEachIndexed { index, ch ->
                    val letterScale = remember { Animatable(2.6f) }
                    val letterAlpha = remember { Animatable(0f) }
                    val letterOffsetY = remember { Animatable(-44f) }
                    LaunchedEffect(Unit) {
                        delay(120L + index * 62L)
                        launch { letterAlpha.animateTo(1f, tween(180)) }
                        launch { letterScale.animateTo(1f, spring(dampingRatio = 0.68f, stiffness = 260f)) }
                        launch { letterOffsetY.animateTo(0f, spring(dampingRatio = 0.70f, stiffness = 260f)) }
                    }
                    Text(
                        text = if (ch == ' ') "  " else ch.toString(),
                        style = Type.hero.copy(
                            color = Ink.text,
                            fontSize = 36.sp,
                            fontWeight = FontWeight.Bold
                        ),
                        modifier = Modifier.graphicsLayer {
                            scaleX = letterScale.value
                            scaleY = letterScale.value
                            alpha = letterAlpha.value
                            translationY = letterOffsetY.value
                        }
                    )
                }
            }
            Spacer(Modifier.height(10.dp))
            Text(
                text = "Come Fellowship With Us",
                style = Type.body.copy(
                    color = Ink.muted,
                    fontSize = 15.sp
                ),
                modifier = Modifier.graphicsLayer {
                    alpha = subAlpha.value
                    translationY = subOffsetY.value
                }
            )
        }
    }
}
