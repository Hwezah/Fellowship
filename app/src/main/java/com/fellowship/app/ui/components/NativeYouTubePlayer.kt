package com.fellowship.app.ui.components

import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.HlsMediaSource
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.model.MessageItem
import com.fellowship.app.model.YouTubeNativeExtractor
import com.fellowship.app.model.YtStream
import com.fellowship.app.ui.theme.AppSettings
import com.fellowship.app.ui.theme.SettingsStore
import com.fellowship.app.ui.theme.Ink
import com.fellowship.app.ui.theme.Type
import com.fellowship.app.ui.theme.grain
import kotlinx.coroutines.delay

/**
 * WatchHub-style native YouTube player powered by NewPipeExtractor + Media3 ExoPlayer.
 * - ZERO YouTube icons, title, avatar, share button, red play button, or Watch on YouTube badge.
 * - Real resolution switching (honoring Data Saver (Streaming)) without resetting playback position.
 * - Calls [onFallbackToWeb] if NewPipe extraction fails so playback never breaks.
 */
/** Keeps extracted YouTube streams & current position when toggling inline <-> fullscreen. */
private object SharedYtHandover {
    var youtubeId: String? = null
    var positionMs: Long = 0L
    var quality: String? = null
    var userPickedQuality: Boolean = false
    var streams: List<YtStream>? = null
}

@OptIn(UnstableApi::class)
@Composable
fun NativeYouTubePlayer(
    item: MessageItem,
    youtubeId: String,
    appSettings: AppSettings,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false,
    onExpand: () -> Unit = {},
    onFallbackToWeb: () -> Unit = {}
) {
    val context = LocalContext.current
    val liveSettings = remember(youtubeId, fullscreen) { SettingsStore.load(context) }
    val configuredQuality = if (liveSettings.dataSaverStreaming) liveSettings.dataSaverStreamingResolution
        else liveSettings.streamingResolution
    var streams by remember(youtubeId) { mutableStateOf<List<YtStream>?>(null) }
    var activeQuality by remember(youtubeId) {
        val handoverQuality = if (
            SharedYtHandover.youtubeId == youtubeId &&
            SharedYtHandover.userPickedQuality &&
            !SharedYtHandover.quality.isNullOrBlank()
        ) SharedYtHandover.quality else null
        mutableStateOf(handoverQuality ?: configuredQuality)
    }
    var selectedStream by remember(youtubeId) { mutableStateOf<YtStream?>(null) }
    var playing by remember(youtubeId) { mutableStateOf(true) }
    var buffering by remember(youtubeId) { mutableStateOf(true) }
    var hasRenderedFirstFrame by remember(youtubeId) { mutableStateOf(false) }
    var atMs by remember(youtubeId) { mutableLongStateOf(0L) }
    var totalMs by remember(youtubeId) { mutableLongStateOf(0L) }
    var dragging by remember(youtubeId) { mutableStateOf<Float?>(null) }
    var controlsVisible by remember(youtubeId) { mutableStateOf(true) }
    var shownAt by remember(youtubeId) { mutableLongStateOf(System.currentTimeMillis()) }
    var seekFlash by remember(youtubeId) { mutableIntStateOf(0) }
    var showQualitySheet by remember(youtubeId) { mutableStateOf(false) }

    val player = remember(youtubeId) {
        ExoPlayer.Builder(context).build().apply {
            playWhenReady = true
        }
    }

    fun buildMediaSource(s: YtStream) = run {
        val ua = YouTubeNativeExtractor.userAgent(s.videoUrl)
        val factory = DefaultHttpDataSource.Factory()
            .setUserAgent(ua)
            .setAllowCrossProtocolRedirects(true)
        when {
            s.hls -> HlsMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(s.videoUrl))
            s.audioUrl != null -> {
                val videoSrc = ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(s.videoUrl))
                val audioSrc = ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(s.audioUrl))
                MergingMediaSource(videoSrc, audioSrc)
            }
            else -> ProgressiveMediaSource.Factory(factory).createMediaSource(MediaItem.fromUri(s.videoUrl))
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                buffering = state == Player.STATE_BUFFERING
                if (state == Player.STATE_READY && player.duration > 0L) {
                    totalMs = player.duration
                }
                if (state == Player.STATE_ENDED) {
                    playing = false
                    controlsVisible = true
                }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                playing = isPlaying
                if (isPlaying) {
                    hasRenderedFirstFrame = true
                    shownAt = System.currentTimeMillis()
                }
            }

            override fun onRenderedFirstFrame() {
                hasRenderedFirstFrame = true
                buffering = false
            }

            override fun onPlayerError(error: PlaybackException) {
                onFallbackToWeb()
            }
        }
        player.addListener(listener)
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }

    // Extract streams on background thread (or reuse immediately when switching inline <-> fullscreen)
    LaunchedEffect(youtubeId) {
        val freshSettings = SettingsStore.load(context)
        val freshConfigured = if (freshSettings.dataSaverStreaming) freshSettings.dataSaverStreamingResolution
            else freshSettings.streamingResolution
        val sameVideo = SharedYtHandover.youtubeId == youtubeId
        if (!sameVideo) {
            SharedYtHandover.userPickedQuality = false
            SharedYtHandover.quality = null
        }
        val reused = if (sameVideo) SharedYtHandover.streams else null
        val resumePos = if (sameVideo) SharedYtHandover.positionMs else 0L
        val startQuality = if (sameVideo && SharedYtHandover.userPickedQuality && !SharedYtHandover.quality.isNullOrBlank()) {
            SharedYtHandover.quality!!
        } else {
            freshConfigured
        }
        activeQuality = startQuality
        val found = reused ?: runCatching { YouTubeNativeExtractor.extractStreams(youtubeId) }.getOrDefault(emptyList())
        if (found.isEmpty()) {
            onFallbackToWeb()
        } else {
            SharedYtHandover.youtubeId = youtubeId
            SharedYtHandover.streams = found
            streams = found
            val initial = YouTubeNativeExtractor.pickForQuality(found, startQuality)
            selectedStream = initial
            if (initial != null) {
                player.setMediaSource(buildMediaSource(initial))
                if (resumePos > 0L) player.seekTo(resumePos)
                player.prepare()
                player.playWhenReady = true
            } else {
                onFallbackToWeb()
            }
        }
    }

    // Smooth progress polling while playing
    LaunchedEffect(player, playing) {
        while (true) {
            if (dragging == null) {
                atMs = player.currentPosition.coerceAtLeast(0L)
                if (player.duration > 0L) totalMs = player.duration
                if (SharedYtHandover.youtubeId == youtubeId && atMs > 0L) {
                    SharedYtHandover.positionMs = atMs
                    if (SharedYtHandover.userPickedQuality) {
                        SharedYtHandover.quality = activeQuality
                    }
                }
            }
            delay(350L)
        }
    }

    // Auto-hide controls after 3s of playback
    LaunchedEffect(playing, controlsVisible, shownAt, dragging, showQualitySheet) {
        if (playing && controlsVisible && dragging == null && !showQualitySheet) {
            delay(3000L)
            if (System.currentTimeMillis() - shownAt >= 2900L && playing && dragging == null && !showQualitySheet) {
                controlsVisible = false
            }
        }
    }

    LaunchedEffect(seekFlash) {
        if (seekFlash != 0) {
            delay(650L)
            seekFlash = 0
        }
    }

    val togglePlay: () -> Unit = {
        if (player.isPlaying) {
            player.pause()
            playing = false
        } else {
            if (player.playbackState == Player.STATE_ENDED) player.seekTo(0L)
            player.play()
            playing = true
        }
        controlsVisible = true
        shownAt = System.currentTimeMillis()
    }

    val seekToMs: (Long) -> Unit = { target ->
        val clamped = target.coerceIn(0L, totalMs.coerceAtLeast(1L))
        atMs = clamped
        player.seekTo(clamped)
        shownAt = System.currentTimeMillis()
    }

    val formatTime: (Long) -> String = { ms ->
        val total = (ms / 1000L).toInt().coerceAtLeast(0)
        val h = total / 3600
        val m = (total % 3600) / 60
        val s = total % 60
        if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    useController = false
                    setShutterBackgroundColor(android.graphics.Color.BLACK)
                    resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                    this.player = player
                }
            },
            update = { view ->
                if (view.player !== player) view.player = player
            },
            modifier = Modifier.fillMaxSize()
        )

        // Clean centered thumbnail cover (no duplicate play button) until first decoded frame appears
        if (!hasRenderedFirstFrame) {
            Box(
                modifier = Modifier.fillMaxSize().background(Color.Black),
                contentAlignment = Alignment.Center
            ) {
                CloudPhotoImage(
                    urlOrPath = "https://i.ytimg.com/vi/$youtubeId/hqdefault.jpg",
                    contentDescription = item.title,
                    modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                )
            }
        }

        // Gesture shield: single tap toggles controls, double tap left/right seeks ±10s
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(youtubeId) {
                    detectTapGestures(
                        onTap = {
                            controlsVisible = !controlsVisible
                            if (controlsVisible) shownAt = System.currentTimeMillis()
                        },
                        onDoubleTap = { offset ->
                            if (offset.x < size.width / 2f) {
                                seekToMs(atMs - 10_000L)
                                seekFlash = -1
                            } else {
                                seekToMs(atMs + 10_000L)
                                seekFlash = 1
                            }
                        }
                    )
                }
        )

        if (buffering) {
            DancingDots(color = Color.White, modifier = Modifier.align(Alignment.Center))
        }

        if (seekFlash != 0) {
            Box(
                modifier = Modifier
                    .align(if (seekFlash < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 28.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.55f))
                    .padding(14.dp),
                contentAlignment = Alignment.Center
            ) {
                Lc(
                    icon = if (seekFlash < 0) L.drawable.lucide_ic_rewind else L.drawable.lucide_ic_fast_forward,
                    tint = Color.White,
                    size = 24.dp
                )
            }
        }

        // Clean WatchHub/Fellowship controls overlay — ZERO YouTube branding anywhere
        AnimatedVisibility(
            visible = controlsVisible || !playing,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = if (!playing) 0.45f else 0.25f))
            ) {
                if (fullscreen) {
                    Tap(
                        onClick = { SharedYtHandover.youtubeId = youtubeId; SharedYtHandover.positionMs = player.currentPosition.coerceAtLeast(0L); if (SharedYtHandover.userPickedQuality) SharedYtHandover.quality = activeQuality; SharedYtHandover.streams = streams; onExpand() },
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.TopStart)
                            .padding(18.dp)
                            .size(56.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Lc(icon = L.drawable.lucide_ic_chevron_left, tint = Color.White, size = 32.dp)
                        }
                    }
                }

                // Top-right: resolution pill + expand icon
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val activeLabel = selectedStream?.let {
                        if (activeQuality == "Auto") "Auto" else activeQuality
                    } ?: activeQuality
                    Tap(onClick = { showQualitySheet = true }, shape = RoundedCornerShape(50)) {
                        Box(
                            modifier = Modifier
                                .background(Color.Black.copy(alpha = 0.65f))
                                .padding(horizontal = 10.dp, vertical = 5.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = activeLabel,
                                style = Type.meta.copy(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                            )
                        }
                    }
                    if (!fullscreen) {
                        Tap(onClick = onExpand, shape = CircleShape) {
                            Lc(
                                icon = L.drawable.lucide_ic_maximize,
                                modifier = Modifier.padding(8.dp),
                                tint = Color.White,
                                size = 24.dp
                            )
                        }
                    }
                }

                // Center play / pause button (hidden while buffering so DancingDots sit cleanly alone)
                if (!buffering) {
                    Tap(
                        onClick = togglePlay,
                        shape = CircleShape,
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(62.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Black.copy(alpha = 0.55f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Lc(
                                icon = if (playing) R.drawable.ic_pause_bars else L.drawable.lucide_ic_play,
                                tint = Color.White,
                                size = 28.dp
                            )
                        }
                    }
                }

                // Bottom scrubber bar
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    val shownMs = dragging?.let { (it * totalMs).toLong() } ?: atMs
                    val frac = if (totalMs > 0L) (shownMs.toFloat() / totalMs.toFloat()).coerceIn(0f, 1f) else 0f
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = formatTime(shownMs),
                            style = Type.meta.copy(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                        )
                        Text(
                            text = formatTime(totalMs),
                            style = Type.meta.copy(color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                        )
                    }
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(26.dp)
                            .pointerInput(youtubeId, totalMs) {
                                detectTapGestures { offset ->
                                    if (totalMs > 0L) {
                                        val f = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        seekToMs((f * totalMs).toLong())
                                    }
                                }
                            }
                            .pointerInput(youtubeId, totalMs) {
                                detectHorizontalDragGestures(
                                    onDragStart = { offset ->
                                        dragging = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                                        shownAt = System.currentTimeMillis()
                                    },
                                    onHorizontalDrag = { change, _ ->
                                        change.consume()
                                        dragging = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                                    },
                                    onDragEnd = {
                                        dragging?.let { seekToMs((it * totalMs).toLong()) }
                                        dragging = null
                                    },
                                    onDragCancel = { dragging = null }
                                )
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(Modifier.fillMaxWidth().height(12.dp)) {
                            val cy = size.height / 2f
                            val x = size.width * frac
                            drawLine(
                                color = Color.White.copy(alpha = 0.35f),
                                start = Offset(0f, cy),
                                end = Offset(size.width, cy),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = Color(0xFFE53935),
                                start = Offset(0f, cy),
                                end = Offset(x, cy),
                                strokeWidth = 3.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                            drawCircle(
                                color = Color(0xFFE53935),
                                radius = 5.5.dp.toPx(),
                                center = Offset(x, cy)
                            )
                        }
                    }
                }
            }
        }

        // 100%-width themed + paper grain quality sheet starting inside the video frame
        if (showQualitySheet) {
            val availableHeights = streams.orEmpty()
                .filter { !it.hls && it.height > 0 }
                .map { "${it.height}p" }
                .distinct()
            val qualityOpts = listOf("Auto") + availableHeights.ifEmpty {
                listOf("1080p", "720p", "480p", "360p", "240p")
            }
            Dialog(
                onDismissRequest = { showQualitySheet = false },
                properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.45f))
                        .pointerInput(Unit) { detectTapGestures { showQualitySheet = false } },
                    contentAlignment = Alignment.BottomCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 120.dp)
                            .clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp))
                            .background(Ink.surface)
                            .grain()
                            .pointerInput(Unit) { detectTapGestures { } }
                            .navigationBarsPadding()
                            .padding(top = 10.dp, bottom = 18.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterHorizontally)
                                .width(36.dp)
                                .height(4.dp)
                                .clip(RoundedCornerShape(50))
                                .background(Ink.text.copy(alpha = 0.22f))
                        )
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = "Quality",
                            style = Type.title.copy(color = Ink.text, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                        Spacer(Modifier.height(4.dp))
                        qualityOpts.forEach { q ->
                            val picked = activeQuality == q
                            SheetAction(
                                label = if (q == "Auto") "Auto (recommended)" else q,
                                hint = if (picked) "Selected" else if (liveSettings.dataSaverStreaming && q == liveSettings.dataSaverStreamingResolution) "Data Saver cap" else null,
                                icon = if (picked) L.drawable.lucide_ic_check else L.drawable.lucide_ic_video,
                                tint = if (picked) Ink.accent else Ink.text,
                                onClick = {
                                    activeQuality = q
                                    SharedYtHandover.youtubeId = youtubeId
                                    SharedYtHandover.quality = q
                                    SharedYtHandover.userPickedQuality = true
                                    val list = streams.orEmpty()
                                    val next = YouTubeNativeExtractor.pickForQuality(list, q)
                                    if (next != null && next != selectedStream) {
                                        val keepPos = player.currentPosition.coerceAtLeast(0L)
                                        val wasPlaying = player.playWhenReady
                                        selectedStream = next
                                        player.setMediaSource(buildMediaSource(next))
                                        player.seekTo(keepPos)
                                        player.prepare()
                                        player.playWhenReady = wasPlaying
                                    }
                                    shownAt = System.currentTimeMillis()
                                    showQualitySheet = false
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}
