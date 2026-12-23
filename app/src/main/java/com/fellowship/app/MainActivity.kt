package com.fellowship.app

import android.Manifest
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.app.DownloadManager
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.fellowship.app.downloads.DownloadHelper
import com.fellowship.app.model.DemoContent
import com.fellowship.app.ui.components.FellowshipBottomNav
import com.fellowship.app.ui.components.NavTab
import com.fellowship.app.ui.components.UpdateBanner
import com.fellowship.app.ui.screens.GiveScreen
import com.fellowship.app.ui.screens.HomeScreen
import com.fellowship.app.ui.screens.MessagesScreen
import com.fellowship.app.ui.screens.UploadSheet
import com.fellowship.app.ui.theme.FellowshipTheme
import com.fellowship.app.ui.theme.PureBlack
import com.fellowship.app.update.AutoUpdater
import com.fellowship.app.update.UpdateInfo
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            FellowshipTheme {
                FellowshipApp()
            }
        }
    }
}

@Composable
private fun FellowshipApp() {
    val context = LocalContext.current
    val messages = remember { DemoContent.messages }
    var selectedTab by remember { mutableStateOf(NavTab.HOME) }
    var activeMessage by remember { mutableStateOf(messages.first()) }
    var showUploadSheet by remember { mutableStateOf(false) }
    var downloadedIds by remember { mutableStateOf(DownloadHelper.getDownloadedIds(context)) }
    var updateInfo by remember { mutableStateOf<UpdateInfo?>(null) }
    var dismissUpdate by remember { mutableStateOf(false) }
    var pendingUpdateDownloadId by remember { mutableLongStateOf(-1L) }

    val prefs = remember { context.getSharedPreferences("fellowship_prefs", Context.MODE_PRIVATE) }
    var youtubeAccount by remember { mutableStateOf(prefs.getString("youtube_account", null)) }

    // Check GitHub pre-release `phone-latest` on launch (WatchHub flow)
    LaunchedEffect(Unit) {
        updateInfo = AutoUpdater.checkForUpdate(context)
    }

    // Prompt APK installer when update download finishes
    DisposableEffect(pendingUpdateDownloadId) {
        if (pendingUpdateDownloadId < 0L) return@DisposableEffect onDispose {}
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context?, intent: Intent?) {
                val id = intent?.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L) ?: -1L
                if (id == pendingUpdateDownloadId) {
                    AutoUpdater.launchInstallerIfPresent(context)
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

    // Local video picker
    val pickVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            Toast.makeText(context, "Selected video for upload", Toast.LENGTH_SHORT).show()
        }
    }

    // Camera capture
    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { success ->
        if (success) {
            Toast.makeText(context, "Recording saved and ready to upload", Toast.LENGTH_SHORT).show()
        }
    }

    fun startCameraCapture() {
        val recDir = File(context.cacheDir, "recordings").apply { mkdirs() }
        val videoFile = File(recDir, "fellowship_${System.currentTimeMillis()}.mp4")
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
        if (granted) {
            startCameraCapture()
        } else {
            Toast.makeText(context, "Camera permission is needed to record video", Toast.LENGTH_SHORT).show()
        }
    }

    Scaffold(
        containerColor = PureBlack,
        bottomBar = {
            FellowshipBottomNav(
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onOpenUpload = { showUploadSheet = true }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(PureBlack)
                .padding(innerPadding)
        ) {
            val info = updateInfo
            if (info != null && info.isNewer && !dismissUpdate) {
                UpdateBanner(
                    info = info,
                    onUpdateClick = {
                        pendingUpdateDownloadId = AutoUpdater.downloadAndPromptInstall(context, info)
                        Toast.makeText(context, "Downloading update…", Toast.LENGTH_SHORT).show()
                    },
                    onDismiss = { dismissUpdate = true }
                )
            }

            Box(modifier = Modifier.weight(1f)) {
                when (selectedTab) {
                    NavTab.HOME -> HomeScreen(
                        latestMessage = messages.first(),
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
                        onSelectMessage = { activeMessage = it },
                        onPlayMessage = {
                            Toast.makeText(context, "Demo preview: \"${it.title}\"", Toast.LENGTH_SHORT).show()
                        },
                        onDownloadMessage = { item ->
                            DownloadHelper.downloadMessage(context, item) { id ->
                                downloadedIds = downloadedIds + id
                            }
                        }
                    )

                    NavTab.GIVE -> GiveScreen(
                        onDonateClick = {
                            Toast.makeText(context, "Giving flow coming soon", Toast.LENGTH_SHORT).show()
                        },
                        onAuthAction = { label ->
                            Toast.makeText(context, "$label coming soon", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }

    if (showUploadSheet) {
        UploadSheet(
            youtubeAccountEmail = youtubeAccount,
            onDismiss = { showUploadSheet = false },
            onPickLocalVideo = { pickVideoLauncher.launch("video/*") },
            onRecordWithCamera = {
                val granted = ContextCompat.checkSelfPermission(
                    context,
                    Manifest.permission.CAMERA
                ) == PackageManager.PERMISSION_GRANTED
                if (granted) startCameraCapture()
                else cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
            },
            onConnectYouTubeAccount = { acct ->
                youtubeAccount = acct
                prefs.edit().putString("youtube_account", acct).apply()
                Toast.makeText(context, "Connected YouTube: $acct", Toast.LENGTH_SHORT).show()
            }
        )
    }
}
