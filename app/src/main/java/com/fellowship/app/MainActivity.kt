package com.fellowship.app

import android.Manifest
import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.launch
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.fellowship.app.downloads.DownloadHelper
import com.fellowship.app.downloads.MediaFormat
import com.fellowship.app.model.MessageItem
import com.fellowship.app.model.LocalUploadsStore
import com.fellowship.app.model.YouTubeChannelSync
import com.fellowship.app.ui.components.BottomSheet
import com.fellowship.app.ui.components.OpenSheets
import com.fellowship.app.ui.components.SheetAction
import com.fellowship.app.model.DemoContent
import com.fellowship.app.ui.components.FellowshipBottomNav
import com.fellowship.app.ui.components.NavTab
import com.fellowship.app.ui.components.UpdateBanner
import com.fellowship.app.ui.screens.BibleScreen
import com.fellowship.app.ui.screens.HomeScreen
import com.fellowship.app.ui.screens.LibraryScreen
import com.fellowship.app.ui.screens.SearchScreen
import com.fellowship.app.ui.screens.MessagesScreen
import com.fellowship.app.ui.screens.SettingsScreen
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
                    FellowshipApp(
                        settings = settings,
                        onUpdateSettings = { updated ->
                            settings = updated
                            SettingsStore.save(context, updated)
                        }
                    )
                }
            }
        } catch (t: Throwable) {
            val report = "${t::class.java.name}: ${t.message}\n\n${t.stackTraceToString().take(4000)}"
            runCatching { crashFile.writeText(report) }
            showCrashView(report, crashFile)
        }
    }

    private fun showCrashView(report: String, crashFile: File) {
        val root = android.widget.LinearLayout(this).apply {
            orientation = android.widget.LinearLayout.VERTICAL
            setBackgroundColor(android.graphics.Color.BLACK)
            setPadding(36, 96, 36, 48)
        }
        val title = android.widget.TextView(this).apply {
            text = "Fellowship Crash Log"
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
    var localUploads by remember { mutableStateOf(LocalUploadsStore.load(context)) }
    var youtubeMessages by remember { mutableStateOf(YouTubeChannelSync.loadCachedMessages(context)) }
    val messages = remember(localUploads, youtubeMessages) {
        localUploads + youtubeMessages + DemoContent.messages
    }
    var lastRecordingFile by remember { mutableStateOf<File?>(null) }
    LaunchedEffect(Unit) {
        val synced = YouTubeChannelSync.syncIfConnected(context)
        if (synced.isNotEmpty()) youtubeMessages = synced
    }
    var selectedTab by remember { mutableStateOf(NavTab.HOME) }
    var isSettingsOpen by remember { mutableStateOf(false) }
    var activeMessage by remember { mutableStateOf(messages.first()) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var actionMessage by remember { mutableStateOf<MessageItem?>(null) }
    var downloadedIds by remember { mutableStateOf(DownloadHelper.getDownloadedIds(context)) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissUpdate by remember { mutableStateOf(false) }
    var pendingUpdateDownloadId by remember { mutableLongStateOf(-1L) }
    val updateDownloading by AutoUpdater.isDownloading.collectAsState()
    val updateReady by AutoUpdater.isReadyToInstall.collectAsState()

    val prefs = remember { context.getSharedPreferences("fellowship_prefs", Context.MODE_PRIVATE) }
    var youtubeAccount by remember { mutableStateOf(prefs.getString("youtube_account", null)) }

    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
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
            localUploads = LocalUploadsStore.addFromUri(context, uri, "Video", "mp4")
            selectedTab = NavTab.LIBRARY
            Toast.makeText(context, "Added to Library → All messages", Toast.LENGTH_SHORT).show()
        }
    }

    val pickPhotoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            localUploads = LocalUploadsStore.addFromUri(context, uri, "Photo", "jpg")
            selectedTab = NavTab.LIBRARY
            Toast.makeText(context, "Photo added to Library", Toast.LENGTH_SHORT).show()
        }
    }

    val pickDocLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            localUploads = LocalUploadsStore.addFromUri(context, uri, "Document", "pdf")
            selectedTab = NavTab.LIBRARY
            Toast.makeText(context, "Document added to Library", Toast.LENGTH_SHORT).show()
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            lastRecordingFile?.let { file ->
                localUploads = LocalUploadsStore.addRecordedFile(context, file)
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

    Scaffold(
        containerColor = Ink.bg,
        bottomBar = {
            if (OpenSheets.count == 0) {
                FellowshipBottomNav(
                    settings = settings,
                    selectedTab = selectedTab,
                    isSettingsOpen = isSettingsOpen,
                    onSelectTab = {
                        isSettingsOpen = false
                        selectedTab = it
                    },
                    onOpenUpload = { showUploadSheet = true },
                    onToggleSettings = { isSettingsOpen = !isSettingsOpen }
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
                        onUpdateSettings = onUpdateSettings,
                        onClose = { isSettingsOpen = false }
                    )
                } else {
                    when (selectedTab) {
                        NavTab.HOME -> HomeScreen(
                            latestMessage = messages.first(),
                            showFeatured = settings.showFeaturedOnHome,
                            isSettingsOpen = isSettingsOpen,
                            onOpenSettings = { isSettingsOpen = true },
                            isLatestDownloaded = downloadedIds.contains(messages.first().id),
                            onDownloadLatest = { item -> actionMessage = item },
                            onOpenMessage = {
                                activeMessage = it
                                selectedTab = NavTab.MESSAGES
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
                                Toast.makeText(context, "Demo preview: \"${it.title}\"", Toast.LENGTH_SHORT).show()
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

    val sheetItem = actionMessage
    if (sheetItem != null) {
        BottomSheet(
            title = sheetItem.title,
            onDismiss = { actionMessage = null }
        ) {
            MediaFormat.entries.forEach { fmt ->
                SheetAction(
                    label = "Download ${fmt.label}",
                    hint = if (fmt == MediaFormat.VIDEO_MP4) "${fmt.hint} · ${if (settings.dataSaver) settings.dataSaverResolution + " (Data Saver)" else settings.downloadResolution}" else fmt.hint,
                    icon = com.fellowship.app.R.drawable.ic_download,
                    tint = Ink.text,
                    onClick = {
                        DownloadHelper.downloadMessage(context, sheetItem, fmt, if (settings.dataSaver) settings.dataSaverResolution else settings.downloadResolution) { id ->
                            downloadedIds = downloadedIds + id
                        }
                        actionMessage = null
                    }
                )
            }
            SheetAction(
                label = "Share sermon notes / link",
                hint = "Opens Android share sheet",
                icon = com.composables.icons.lucide.R.drawable.lucide_ic_share_2,
                onClick = {
                    DownloadHelper.shareMessage(context, sheetItem, MediaFormat.NOTES_TXT)
                    actionMessage = null
                }
            )
        }
    }

    if (showUploadSheet) {
        UploadSheet(
            youtubeAccountEmail = youtubeAccount,
            onDismiss = { showUploadSheet = false },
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
            onPickDocument = { pickDocLauncher.launch(arrayOf("application/pdf", "text/*", "application/msword", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", "*/*")) },
            onConnectYouTubeAccount = { acct ->
                youtubeAccount = acct
                prefs.edit().putString("youtube_account", acct).apply()
                Toast.makeText(context, "Saved YouTube source: $acct", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
