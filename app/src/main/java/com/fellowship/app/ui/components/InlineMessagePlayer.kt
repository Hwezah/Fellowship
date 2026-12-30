package com.fellowship.app.ui.components

import android.content.res.Configuration
import android.graphics.SurfaceTexture
import android.media.MediaPlayer
import android.net.Uri
import android.view.Surface
import android.view.TextureView
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.Toast
import com.fellowship.app.ui.theme.SettingsStore
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.composables.icons.lucide.R as L
import com.fellowship.app.R
import com.fellowship.app.model.MessageItem
import com.fellowship.app.ui.theme.Ink
import com.fellowship.app.ui.theme.Type
import com.fellowship.app.ui.theme.grain
import kotlinx.coroutines.delay
import kotlin.math.sin

/**
 * Ensures only one inline message player plays at a time:
 * starting another automatically pauses the previously playing one.
 */
/** Tracks whether any InlineMessagePlayer is currently in fullscreen mode so MainActivity hides bottom nav. */
object FullscreenVideoState {
    var active by mutableStateOf(false)
}

object InlineMessageSlot {
    var activeId by mutableStateOf<String?>(null)
        private set
    private var pauseCurrent: (() -> Unit)? = null

    fun claim(id: String, pause: () -> Unit) {
        if (activeId != null && activeId != id) {
            pauseCurrent?.invoke()
        }
        activeId = id
        pauseCurrent = pause
    }

    fun release(id: String) {
        if (activeId == id) {
            activeId = null
            pauseCurrent = null
        }
    }

    fun stopAll() {
        pauseCurrent?.invoke()
        activeId = null
        pauseCurrent = null
    }
}

/** Small 3-dot gliding wave loader matching WatchHub's inline player. */
@Composable
fun DancingDots(color: Color = Color.White, modifier: Modifier = Modifier) {
    val glide = rememberInfiniteTransition(label = "dots")
    val phase by glide.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1100, easing = LinearEasing)),
        label = "phase"
    )
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(3) { i ->
            val t = ((phase - i / 3f) % 1f + 1f) % 1f
            val lift = sin((t * 2 * Math.PI).toFloat()).coerceAtLeast(0f)
            Box(
                Modifier
                    .size(8.dp)
                    .graphicsLayer { translationY = -lift * 7.dp.toPx() }
                    .clip(CircleShape)
                    .background(color.copy(alpha = 0.35f + 0.65f * lift))
            )
        }
    }
}

private fun parseDurationSeconds(label: String): Float {
    val parts = label.split(":").mapNotNull { it.trim().toIntOrNull() }
    return when (parts.size) {
        3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]).toFloat()
        2 -> (parts[0] * 60 + parts[1]).toFloat()
        else -> 120f
    }.coerceAtLeast(1f)
}

private fun formatClock(seconds: Float): String {
    val total = seconds.toInt().coerceAtLeast(0)
    val h = total / 3600
    val m = (total % 3600) / 60
    val s = total % 60
    return if (h > 0) "%d:%02d:%02d".format(h, m, s) else "%d:%02d".format(m, s)
}

/**
 * WatchHub YouTube-style inline message player inside the 16:9 thumbnail frame.
 * - Uses YouTube's exact frame icons: center `lucide_ic_play` / `ic_pause_bars`,
 *   double-tap `lucide_ic_rewind` / `lucide_ic_fast_forward`, thin red scrubber,
 *   and top-right plain white `lucide_ic_maximize`.
 * - Shows 3 gliding `DancingDots` while loading/buffering.
 * - Auto-pauses any previously playing inline message via `InlineMessageSlot`.
 * - Expands to full-screen on tapping maximize or rotating the device horizontal while playing.
 */
@Composable
fun InlineMessagePlayer(
    item: MessageItem,
    modifier: Modifier = Modifier,
    fullscreen: Boolean = false,
    onExpand: () -> Unit = {}
) {
    val context = LocalContext.current
    val youtubeId = remember(item.videoUrl) { extractYouTubeVideoId(item.videoUrl) }
    val hasRealVideo = !item.videoUrl.isNullOrBlank() && youtubeId == null
    val fallbackDuration = remember(item.duration) { parseDurationSeconds(item.duration) }

    var playing by remember(item.id) { mutableStateOf(true) }
    var loading by remember(item.id) { mutableStateOf(true) }
    var atSec by remember(item.id) { mutableFloatStateOf(0f) }
    var totalSec by remember(item.id) { mutableFloatStateOf(fallbackDuration) }
    var dragging by remember(item.id) { mutableStateOf<Float?>(null) }
    var shownAt by remember(item.id) { mutableLongStateOf(System.currentTimeMillis()) }
    var visible by remember(item.id) { mutableStateOf(true) }
    var seekFlash by remember(item.id) { mutableIntStateOf(0) }
    var mediaPlayer by remember(item.id) { mutableStateOf<MediaPlayer?>(null) }
    var videoAspect by remember(item.id) { mutableFloatStateOf(16f / 9f) }
    val appSettings = remember(item.id, youtubeId, fullscreen) { SettingsStore.load(context) }
    var activeQuality by remember(item.id, youtubeId, appSettings.dataSaverStreaming, appSettings.dataSaverStreamingResolution, appSettings.streamingResolution) {
        mutableStateOf(if (appSettings.dataSaverStreaming) appSettings.dataSaverStreamingResolution else appSettings.streamingResolution)
    }
    var showQualitySheet by remember(item.id) { mutableStateOf(false) }

    fun pauseSelf() {
        playing = false
        runCatching { if (mediaPlayer?.isPlaying == true) mediaPlayer?.pause() }
    }

    fun togglePlay() {
        val next = !playing
        if (next) {
            InlineMessageSlot.claim(item.id) { pauseSelf() }
            playing = true
            runCatching { mediaPlayer?.start() }
        } else {
            pauseSelf()
        }
        shownAt = System.currentTimeMillis()
        visible = true
    }

    fun seekTo(sec: Float) {
        val clamped = sec.coerceIn(0f, totalSec)
        atSec = clamped
        runCatching { mediaPlayer?.seekTo((clamped * 1000f).toInt()) }
    }

    val expandToFull: () -> Unit = {
        pauseSelf()
        InlineMessageSlot.release(item.id)
        onExpand()
    }

    DisposableEffect(fullscreen) {
        if (fullscreen) FullscreenVideoState.active = true
        onDispose {
            if (fullscreen) FullscreenVideoState.active = false
        }
    }

    if (youtubeId != null) {
        var useWebFallback by remember(youtubeId) { mutableStateOf(false) }
        if (!useWebFallback) {
            NativeYouTubePlayer(
                item = item,
                youtubeId = youtubeId,
                appSettings = appSettings,
                modifier = modifier,
                fullscreen = fullscreen,
                onExpand = onExpand,
                onFallbackToWeb = { useWebFallback = true }
            )
            return
        }
        val ytWebViewRef = remember(item.id) { mutableStateOf<WebView?>(null) }
        var ytPlaying by remember(item.id) { mutableStateOf(false) }
        var ytAt by remember(item.id) { mutableFloatStateOf(0f) }
        var ytTotal by remember(item.id) { mutableFloatStateOf(fallbackDuration) }
        var ytDragging by remember(item.id) { mutableStateOf<Float?>(null) }
        var ytControlsVisible by remember(item.id) { mutableStateOf(true) }
        var ytShownAt by remember(item.id) { mutableLongStateOf(System.currentTimeMillis()) }
        var ytSeekFlash by remember(item.id) { mutableIntStateOf(0) }
        var ytLoading by remember(item.id) { mutableStateOf(true) }
        var ytHasStarted by remember(item.id) { mutableStateOf(false) }

        val ytQualCode: (String) -> String = { q ->
            when (q) {
                "1080p" -> "hd1080"
                "720p" -> "hd720"
                "480p" -> "large"
                "360p" -> "medium"
                "240p" -> "small"
                "144p" -> "tiny"
                else -> "default"
            }
        }
        val initialYtQual = ytQualCode(activeQuality)

        val ytTogglePlay: () -> Unit = {
            if (ytPlaying) {
                ytWebViewRef.value?.evaluateJavascript("ytPause();", null)
                ytPlaying = false
            } else {
                ytWebViewRef.value?.evaluateJavascript("ytPlay();", null)
                ytPlaying = true
            }
            ytControlsVisible = true
            ytShownAt = System.currentTimeMillis()
        }

        val ytSeekTo: (Float) -> Unit = { sec ->
            val clamped = sec.coerceIn(0f, ytTotal.coerceAtLeast(1f))
            ytAt = clamped
            ytWebViewRef.value?.evaluateJavascript("ytSeek($clamped);", null)
            ytShownAt = System.currentTimeMillis()
        }

        LaunchedEffect(ytPlaying, ytControlsVisible, ytShownAt, ytDragging, showQualitySheet) {
            if (ytPlaying && ytControlsVisible && ytDragging == null && !showQualitySheet) {
                delay(3000L)
                if (System.currentTimeMillis() - ytShownAt >= 2900L && ytPlaying && ytDragging == null && !showQualitySheet) {
                    ytControlsVisible = false
                }
            }
        }

        LaunchedEffect(ytSeekFlash) {
            if (ytSeekFlash != 0) {
                delay(650L)
                ytSeekFlash = 0
            }
        }

        Box(modifier = modifier.background(Color.Black)) {
            AndroidView(
                factory = { ctx ->
                    WebView(ctx).apply {
                        setBackgroundColor(android.graphics.Color.BLACK)
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        settings.mediaPlaybackRequiresUserGesture = false
                        settings.cacheMode = WebSettings.LOAD_CACHE_ELSE_NETWORK
                        webChromeClient = WebChromeClient()
                        webViewClient = WebViewClient()
                        settings.loadWithOverviewMode = true
                        settings.useWideViewPort = true
                        settings.mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                        setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)

                        addJavascriptInterface(object {
                            @JavascriptInterface
                            fun onReady(duration: Float) {
                                post {
                                    ytLoading = false
                                    if (duration > 0f) ytTotal = duration
                                }
                            }

                            @JavascriptInterface
                            fun onState(state: Int) {
                                post {
                                    when (state) {
                                        1 -> { ytPlaying = true; ytHasStarted = true; ytLoading = false; ytShownAt = System.currentTimeMillis() }
                                        2, 0 -> { ytPlaying = false; ytLoading = false; ytControlsVisible = true }
                                        3 -> { ytLoading = true }
                                    }
                                }
                            }

                            @JavascriptInterface
                            fun onTime(current: Float, duration: Float) {
                                post {
                                    if (ytDragging == null) ytAt = current.coerceAtLeast(0f)
                                    if (duration > 0f) ytTotal = duration
                                }
                            }
                        }, "YtBridge")

                        val origin = "https://jehovah-ezer-cloud.jehovahezer2026.workers.dev"
                        val html = """
                            <!DOCTYPE html>
                            <html>
                            <head>
                              <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
                              <meta name="referrer" content="strict-origin-when-cross-origin">
                              <style>
                                html, body { margin: 0; padding: 0; width: 100%; height: 100%; background: #000; overflow: hidden; }
                                #player { position: fixed; top: 0; left: 0; width: 100%; height: 100%; pointer-events: none; }
                              </style>
                            </head>
                            <body>
                              <div id="player"></div>
                              <script src="https://www.youtube.com/iframe_api"></script>
                              <script>
                                var ytPlayer;
                                var desiredQual = '$initialYtQual';
                                function onYouTubeIframeAPIReady() {
                                  ytPlayer = new YT.Player('player', {
                                    videoId: '$youtubeId',
                                    playerVars: {
                                      playsinline: 1,
                                      controls: 0,
                                      disablekb: 1,
                                      fs: 0,
                                      iv_load_policy: 3,
                                      rel: 0,
                                      modestbranding: 1,
                                      enablejsapi: 1,
                                      origin: '$origin'
                                    },
                                    events: {
                                      onReady: function(e) {
                                        if (desiredQual && desiredQual !== 'default') {
                                          try { if (e.target.setPlaybackQualityRange) e.target.setPlaybackQualityRange(desiredQual, desiredQual); e.target.setPlaybackQuality(desiredQual); } catch(_) {}
                                        }
                                        try { YtBridge.onReady(e.target.getDuration() || 0); e.target.playVideo(); } catch(_) {}
                                        setInterval(function() {
                                          try {
                                            if (ytPlayer && ytPlayer.getCurrentTime) {
                                              YtBridge.onTime(ytPlayer.getCurrentTime() || 0, ytPlayer.getDuration() || 0);
                                            }
                                          } catch(_) {}
                                        }, 500);
                                      },
                                      onStateChange: function(e) {
                                        if (e.data === 1 && desiredQual && desiredQual !== 'default') {
                                          try { if (e.target.setPlaybackQualityRange) e.target.setPlaybackQualityRange(desiredQual, desiredQual); e.target.setPlaybackQuality(desiredQual); } catch(_) {}
                                        }
                                        try { YtBridge.onState(e.data); } catch(_) {}
                                      }
                                    }
                                  });
                                }
                                function ytPlay() { if (ytPlayer && ytPlayer.playVideo) ytPlayer.playVideo(); }
                                function ytPause() { if (ytPlayer && ytPlayer.pauseVideo) ytPlayer.pauseVideo(); }
                                function ytSeek(s) { if (ytPlayer && ytPlayer.seekTo) ytPlayer.seekTo(s, true); }
                                function setYtQuality(q) {
                                  desiredQual = q;
                                  if (!ytPlayer) return;
                                  try { if (ytPlayer.setPlaybackQualityRange) ytPlayer.setPlaybackQualityRange(q, q); } catch(_) {}
                                  try { if (ytPlayer.setPlaybackQuality) ytPlayer.setPlaybackQuality(q); } catch(_) {}
                                }
                              </script>
                            </body>
                            </html>
                        """.trimIndent()
                        loadDataWithBaseURL("$origin/", html, "text/html", "UTF-8", null)
                        ytWebViewRef.value = this
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            // Clean cover before first playback frame: hides YouTube's red play button, title, avatar, share & Watch on YouTube badge
            if (!ytHasStarted) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black)
                ) {
                    CloudVideoThumbnail(
                        videoUrl = item.videoUrl,
                        fallbackThumbnailRes = item.thumbnailRes,
                        contentDescription = item.title,
                        playButtonSize = 58.dp,
                        cornerRadius = 0.dp,
                        onClick = { ytTogglePlay() }
                    )
                }
            }

            // Full-frame transparent gesture shield: blocks YouTube's built-in chrome & handles our tap/double-tap
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onTap = {
                                ytControlsVisible = !ytControlsVisible
                                if (ytControlsVisible) ytShownAt = System.currentTimeMillis()
                            },
                            onDoubleTap = { offset ->
                                if (offset.x < size.width / 2f) {
                                    ytSeekTo(ytAt - 10f)
                                    ytSeekFlash = -1
                                } else {
                                    ytSeekTo(ytAt + 10f)
                                    ytSeekFlash = 1
                                }
                            }
                        )
                    }
            )

            // Loading dots
            if (ytLoading) {
                DancingDots(color = Color.White, modifier = Modifier.align(Alignment.Center))
            }

            // Double-tap seek flash
            if (ytSeekFlash != 0) {
                Box(
                    modifier = Modifier
                        .align(if (ytSeekFlash < 0) Alignment.CenterStart else Alignment.CenterEnd)
                        .padding(horizontal = 28.dp)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(
                        icon = if (ytSeekFlash < 0) L.drawable.lucide_ic_rewind else L.drawable.lucide_ic_fast_forward,
                        tint = Color.White,
                        size = 24.dp
                    )
                }
            }

            // Simplified Fellowship/WatchHub controls overlay
            AnimatedVisibility(
                visible = ytControlsVisible || !ytPlaying,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = if (!ytPlaying) 0.72f else 0.28f))
                ) {
                    // Fullscreen back button (top-left)
                    if (fullscreen) {
                        Tap(
                            onClick = expandToFull,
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

                    // Top-right: simplified resolution pill + expand icon
                    Row(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Tap(onClick = { showQualitySheet = true }, shape = RoundedCornerShape(50)) {
                            Box(
                                modifier = Modifier
                                    .background(Color.Black.copy(alpha = 0.65f))
                                    .padding(horizontal = 10.dp, vertical = 5.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = activeQuality,
                                    style = Type.meta.copy(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.SemiBold)
                                )
                            }
                        }
                        if (!fullscreen) {
                            Tap(onClick = expandToFull, shape = CircleShape) {
                                Lc(
                                    icon = L.drawable.lucide_ic_maximize,
                                    modifier = Modifier.padding(8.dp),
                                    tint = Color.White,
                                    size = 24.dp
                                )
                            }
                        }
                    }

                    // Center play / pause button
                    Tap(
                        onClick = ytTogglePlay,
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
                                icon = if (ytPlaying) R.drawable.ic_pause_bars else L.drawable.lucide_ic_play,
                                tint = Color.White,
                                size = 28.dp
                            )
                        }
                    }

                    // Bottom bar: clean time labels + thin red scrubber
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        val shownSec = ytDragging ?: ytAt
                        val frac = (shownSec / ytTotal.coerceAtLeast(1f)).coerceIn(0f, 1f)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = formatClock(shownSec),
                                style = Type.meta.copy(color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Medium)
                            )
                            Text(
                                text = formatClock(ytTotal),
                                style = Type.meta.copy(color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(26.dp)
                                .pointerInput(item.id, ytTotal) {
                                    detectTapGestures { offset ->
                                        val sec = (offset.x / size.width.toFloat()).coerceIn(0f, 1f) * ytTotal
                                        ytSeekTo(sec)
                                    }
                                }
                                .pointerInput(item.id, ytTotal) {
                                    detectHorizontalDragGestures(
                                        onDragStart = { offset ->
                                            ytDragging = ((offset.x / size.width.toFloat()).coerceIn(0f, 1f) * ytTotal)
                                            ytShownAt = System.currentTimeMillis()
                                        },
                                        onHorizontalDrag = { change, _ ->
                                            change.consume()
                                            ytDragging = ((change.position.x / size.width.toFloat()).coerceIn(0f, 1f) * ytTotal)
                                        },
                                        onDragEnd = {
                                            ytDragging?.let { ytSeekTo(it) }
                                            ytDragging = null
                                        },
                                        onDragCancel = { ytDragging = null }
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

            if (showQualitySheet) {
                val ytQuals = listOf("Auto", "1080p", "720p", "480p", "360p", "240p")
                Dialog(
                    onDismissRequest = { showQualitySheet = false },
                    properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .pointerInput(Unit) {
                                detectTapGestures { showQualitySheet = false }
                            },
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
                                text = "YouTube quality",
                                style = Type.title.copy(color = Ink.text, fontSize = 18.sp, fontWeight = FontWeight.Bold),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 20.dp, vertical = 6.dp)
                            )
                            Spacer(Modifier.height(4.dp))
                            ytQuals.forEach { q ->
                                val picked = activeQuality == q
                                SheetAction(
                                    label = if (q == "Auto") "Auto (recommended)" else q,
                                    hint = if (picked) "Selected" else if (appSettings.dataSaverStreaming && q == appSettings.dataSaverStreamingResolution) "Data Saver cap" else null,
                                    icon = if (picked) L.drawable.lucide_ic_check else L.drawable.lucide_ic_video,
                                    tint = if (picked) Ink.accent else Ink.text,
                                    onClick = {
                                        activeQuality = q
                                        val code = ytQualCode(q)
                                        ytWebViewRef.value?.evaluateJavascript("setYtQuality('$code');", null)
                                        ytShownAt = System.currentTimeMillis()
                                        showQualitySheet = false
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    LaunchedEffect(item.id) {
        InlineMessageSlot.claim(item.id) { pauseSelf() }
        if (!hasRealVideo) {
            // Brief DancingDots intro on local demo items so loading behavior matches real streams.
            delay(850L)
            loading = false
        }
    }

    // Rotate horizontal while playing -> open full-screen player automatically.
    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    LaunchedEffect(isLandscape) {
        if (!fullscreen && isLandscape && playing) {
            expandToFull()
        }
    }

    // Progress tick (reads MediaPlayer when present, or advances demo preview timer).
    LaunchedEffect(item.id, playing, loading, mediaPlayer) {
        while (true) {
            val mp = mediaPlayer
            if (mp != null && hasRealVideo && !loading && dragging == null) {
                runCatching {
                    if (mp.duration > 0) totalSec = mp.duration / 1000f
                    atSec = (mp.currentPosition / 1000f).coerceIn(0f, totalSec)
                }
            } else if (!hasRealVideo && playing && !loading && dragging == null) {
                atSec = (atSec + 0.3f).coerceAtMost(totalSec)
                if (atSec >= totalSec) pauseSelf()
            }
            visible = !playing || dragging != null || System.currentTimeMillis() - shownAt < 3200L
            delay(300L)
        }
    }

    LaunchedEffect(seekFlash) {
        if (seekFlash != 0) {
            delay(500L)
            seekFlash = 0
        }
    }

    DisposableEffect(item.id) {
        onDispose {
            InlineMessageSlot.release(item.id)
            runCatching {
                mediaPlayer?.stop()
                mediaPlayer?.release()
            }
            mediaPlayer = null
        }
    }

    val liveAt = rememberUpdatedState(dragging ?: atSec)
    val liveLength = rememberUpdatedState(totalSec)

    Box(
        modifier = modifier
            .background(Color.Black)
            .pointerInput(item.id) {
                detectTapGestures(
                    onDoubleTap = { o ->
                        val third = size.width / 3f
                        when {
                            o.x < third -> {
                                seekTo((liveAt.value - 10f).coerceAtLeast(0f))
                                seekFlash = -1
                            }
                            o.x > third * 2 -> {
                                seekTo((liveAt.value + 10f).coerceAtMost(liveLength.value))
                                seekFlash = 1
                            }
                            else -> togglePlay()
                        }
                        shownAt = System.currentTimeMillis()
                        visible = true
                    },
                    onTap = {
                        if (visible) togglePlay()
                        shownAt = System.currentTimeMillis()
                        visible = true
                    }
                )
            }
    ) {
        if (!hasRealVideo) {
            Image(
                painter = painterResource(id = item.thumbnailRes),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                AndroidView(
                    factory = { ctx ->
                        TextureView(ctx).apply {
                            surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                override fun onSurfaceTextureAvailable(st: SurfaceTexture, width: Int, height: Int) {
                                    runCatching {
                                        val mp = MediaPlayer().apply {
                                            setDataSource(ctx, Uri.parse(item.videoUrl))
                                            setSurface(Surface(st))
                                            setOnVideoSizeChangedListener { _, w, h ->
                                                if (w > 0 && h > 0) {
                                                    videoAspect = w.toFloat() / h.toFloat()
                                                }
                                            }
                                            setOnPreparedListener { ready ->
                                                loading = false
                                                if (ready.videoWidth > 0 && ready.videoHeight > 0) {
                                                    videoAspect = ready.videoWidth.toFloat() / ready.videoHeight.toFloat()
                                                }
                                                if (ready.duration > 0) totalSec = ready.duration / 1000f
                                                if (playing) ready.start()
                                            }
                                            setOnInfoListener { _, what, _ ->
                                                if (what == MediaPlayer.MEDIA_INFO_BUFFERING_START) loading = true
                                                else if (what == MediaPlayer.MEDIA_INFO_BUFFERING_END) loading = false
                                                false
                                            }
                                            setOnCompletionListener { pauseSelf() }
                                            prepareAsync()
                                        }
                                        mediaPlayer = mp
                                    }.onFailure { loading = false }
                                }
                                override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, width: Int, height: Int) {}
                                override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                    runCatching {
                                        mediaPlayer?.release()
                                        mediaPlayer = null
                                    }
                                    return true
                                }
                                override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                            }
                        }
                    },
                    modifier = Modifier.aspectRatio(videoAspect)
                )
            }
        }

        // Double-tap rewind / forward flash
        if (seekFlash != 0) {
            Box(
                Modifier
                    .align(if (seekFlash < 0) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(horizontal = 40.dp)
                    .background(Color.Black.copy(alpha = 0.5f), CircleShape)
                    .padding(14.dp)
            ) {
                Lc(
                    icon = if (seekFlash < 0) L.drawable.lucide_ic_rewind else L.drawable.lucide_ic_fast_forward,
                    tint = Color.White,
                    size = 26.dp
                )
            }
        }

        // Top-left big circular back button when fullscreen (matches WatchHub reference)
        if (fullscreen) {
            Tap(
                onClick = expandToFull,
                shape = CircleShape,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(18.dp)
                    .size(56.dp)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.6f)),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(
                        icon = L.drawable.lucide_ic_chevron_left,
                        tint = Color.White,
                        size = 32.dp
                    )
                }
            }
        }

        // Top-right expand/minimize button (exact YouTube frame icon: plain white, no circle badge)
        Row(
            modifier = Modifier.align(Alignment.TopEnd).padding(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Tap(
                onClick = {
                    showQualitySheet = true
                    shownAt = System.currentTimeMillis()
                    visible = true
                },
                shape = RoundedCornerShape(50)
            ) {
                Box(
                    modifier = Modifier
                        .background(Color.Black.copy(alpha = 0.55f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = activeQuality,
                        style = Type.meta.copy(
                            color = Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold
                        )
                    )
                }
            }
            Tap(
                onClick = expandToFull,
                shape = CircleShape
            ) {
                Lc(
                    icon = if (fullscreen) L.drawable.lucide_ic_minimize else L.drawable.lucide_ic_maximize,
                    modifier = Modifier.padding(8.dp),
                    tint = Color.White,
                    size = 24.dp
                )
            }
        }

        // Center DancingDots while loading/buffering
        if (loading) {
            Box(
                Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                DancingDots(color = Color.White)
            }
        } else {
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                Box(Modifier.fillMaxSize()) {
                    // Center translucent play / pause circle (exact YouTube frame style)
                    Box(
                        Modifier
                            .align(Alignment.Center)
                            .background(Color.Black.copy(alpha = 0.45f), CircleShape)
                            .padding(14.dp)
                    ) {
                        Lc(
                            icon = if (playing) R.drawable.ic_pause_bars else L.drawable.lucide_ic_play,
                            tint = Color.White,
                            size = 28.dp
                        )
                    }

                    // Bottom bar: timestamp · thin red scrubber · duration
                    Row(
                        Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(formatClock(dragging ?: atSec), style = Type.meta.copy(color = Color.White, fontSize = 12.sp))
                        ThinRedScrubber(
                            value = (dragging ?: atSec).coerceIn(0f, totalSec),
                            length = totalSec,
                            onDrag = {
                                dragging = it
                                shownAt = System.currentTimeMillis()
                            },
                            onDone = {
                                dragging?.let { seekTo(it) }
                                dragging = null
                            },
                            modifier = Modifier.weight(1f).padding(horizontal = 12.dp)
                        )
                        Text(formatClock(totalSec), style = Type.meta.copy(color = Color.White, fontSize = 12.sp))
                    }
                }
            }
        }
    }

    if (showQualitySheet) {
        val qualities = listOf("Auto", "1080p", "720p", "480p", "360p", "240p", "144p")
        Sheet(
            title = "Video quality",
            options = qualities.map { q ->
                Option(
                    value = q,
                    label = q,
                    tag = when (q) {
                        "Auto" -> "Best"
                        "1080p" -> "HD"
                        "144p", "240p" -> "Low data"
                        else -> null
                    }
                )
            },
            selected = activeQuality,
            onPick = { picked ->
                activeQuality = picked
                val updated = appSettings.copy(streamingResolution = picked)
                SettingsStore.save(context, updated)
                Toast.makeText(context, "Playback quality set to $picked", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { showQualitySheet = false }
        )
    }
}

@Composable
private fun ThinRedScrubber(
    value: Float,
    length: Float,
    onDrag: (Float) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier
) {
    val latest = rememberUpdatedState(length)
    fun at(x: Float, width: Int) = (x / width.coerceAtLeast(1)).coerceIn(0f, 1f) * latest.value
    Canvas(
        modifier
            .height(28.dp)
            .pointerInput(Unit) {
                detectTapGestures {
                    onDrag(at(it.x, size.width))
                    onDone()
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { onDrag(at(it.x, size.width)) },
                    onDragEnd = { onDone() },
                    onDragCancel = { onDone() },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        onDrag(at(change.position.x, size.width))
                    }
                )
            }
    ) {
        val cy = size.height / 2f
        val frac = if (length > 0f) (value / length).coerceIn(0f, 1f) else 0f
        val x = size.width * frac
        drawLine(Color.White.copy(alpha = 0.35f), Offset(0f, cy), Offset(size.width, cy), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color(0xFFE50914), Offset(0f, cy), Offset(x, cy), strokeWidth = 2.5.dp.toPx(), cap = StrokeCap.Round)
        drawLine(Color.White, Offset(x, cy - 6.dp.toPx()), Offset(x, cy + 6.dp.toPx()), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
    }
}
