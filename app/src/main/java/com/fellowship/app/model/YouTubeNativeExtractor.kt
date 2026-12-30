package com.fellowship.app.model

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.MediaFormat
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.StreamInfo
import java.util.concurrent.TimeUnit

/**
 * A direct playable YouTube stream extracted on-device via NewPipeExtractor (matching WatchHub's Trailers.kt).
 * - When [audioUrl] is non-null, ExoPlayer merges [videoUrl] + [audioUrl] seamlessly via MergingMediaSource.
 * - When [hls] is true, ExoPlayer plays the adaptive HLS manifest directly.
 */
data class YtStream(
    val videoUrl: String,
    val audioUrl: String? = null,
    val height: Int = 0,
    val hls: Boolean = false
)

object YouTubeNativeExtractor {
    private const val BROWSER_UA =
        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"

    fun init() {
        runCatching {
            if (NewPipe.getDownloader() == null) {
                NewPipe.init(NewPipeHttp)
            }
        }
    }

    /**
     * Returns direct YouTube streams (all available heights + optional HLS fallback).
     * Never breaks RSS channel sync; runs strictly on Dispatchers.IO.
     */
    suspend fun extractStreams(youtubeId: String): List<YtStream> = withContext(Dispatchers.IO) {
        init()
        val info = StreamInfo.getInfo("https://www.youtube.com/watch?v=$youtubeId")
        val out = ArrayList<YtStream>()

        val sounds = info.audioStreams.orEmpty().filter {
            it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
        }
        val originalSounds = sounds.filter {
            it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL
        }.ifEmpty { sounds }
        val bestAudio = originalSounds
            .filter { it.format == MediaFormat.M4A }
            .maxByOrNull { it.averageBitrate }
            ?: originalSounds.maxByOrNull { it.averageBitrate }

        // Separate video-only streams grouped by height (prefer MP4/H.264 for universal hardware decode)
        val videoOnly = info.videoOnlyStreams.orEmpty().filter {
            it.isUrl && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.height > 0
        }
        if (bestAudio != null) {
            videoOnly.groupBy { it.height }
                .entries
                .sortedByDescending { it.key }
                .forEach { (h, list) ->
                    val picked = list.firstOrNull { it.format == MediaFormat.MPEG_4 } ?: list.first()
                    out += YtStream(videoUrl = picked.content, audioUrl = bestAudio.content, height = h)
                }
        }

        // Progressive muxed streams (usually 360p / 720p) as fallback or extra options
        info.videoStreams.orEmpty()
            .filter { it.isUrl && !it.isVideoOnly && it.deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP && it.height > 0 }
            .sortedByDescending { it.height }
            .forEach { s ->
                if (out.none { it.height == s.height && it.audioUrl == null }) {
                    out += YtStream(videoUrl = s.content, audioUrl = null, height = s.height)
                }
            }

        // HLS adaptive fallback (picture + audio combined)
        info.hlsUrl?.takeIf { it.isNotBlank() }?.let {
            out += YtStream(videoUrl = it, hls = true, height = 0)
        }

        out
    }

    /** Picks the best stream for a quality label like "Auto", "1080p", "720p", "480p", "360p", "240p". */
    fun pickForQuality(streams: List<YtStream>, qualityLabel: String): YtStream? {
        if (streams.isEmpty()) return null
        val targetH = when (qualityLabel) {
            "1080p" -> 1080
            "720p" -> 720
            "480p" -> 480
            "360p" -> 360
            "240p" -> 240
            "144p" -> 144
            else -> null // Auto
        }
        val nonHls = streams.filter { !it.hls && it.height > 0 }
        if (targetH == null) {
            // Auto: prefer up to 720p for crisp mobile playback without wasting data, else HLS, else first
            return nonHls.filter { it.height <= 720 }.maxByOrNull { it.height }
                ?: streams.firstOrNull { it.hls }
                ?: streams.first()
        }
        // Exact match, or closest lower tier, or closest overall
        return nonHls.firstOrNull { it.height == targetH }
            ?: nonHls.filter { it.height < targetH }.maxByOrNull { it.height }
            ?: nonHls.minByOrNull { kotlin.math.abs(it.height - targetH) }
            ?: streams.first()
    }

    /** Exact User-Agent expected by YouTube's signed stream URL (mirrors WatchHub Trailers.kt). */
    fun userAgent(url: String): String = when {
        "c=IOS" in url || "/c/IOS/" in url ->
            "com.google.ios.youtube/20.03.02 (iPhone16,2; U; CPU iOS 18_2_1 like Mac OS X;)"
        "c=ANDROID" in url || "/c/ANDROID/" in url ->
            "com.google.android.youtube/20.03.36 (Linux; U; Android 14) gzip"
        else -> BROWSER_UA
    }

    private object NewPipeHttp : Downloader() {
        private val client = OkHttpClient.Builder()
            .readTimeout(30, TimeUnit.SECONDS)
            .build()

        override fun execute(request: Request): Response {
            val body = request.dataToSend()?.let { it.toRequestBody(null, 0, it.size) }
            val builder = okhttp3.Request.Builder()
                .method(request.httpMethod(), body)
                .url(request.url())
                .addHeader("User-Agent", BROWSER_UA)
            for ((name, values) in request.headers()) {
                if (values.size > 1) {
                    builder.removeHeader(name)
                    values.forEach { builder.addHeader(name, it) }
                } else if (values.size == 1) {
                    builder.header(name, values[0])
                }
            }
            val response = client.newCall(builder.build()).execute()
            if (response.code == 429) {
                response.close()
                throw ReCaptchaException("reCaptcha Challenge requested", request.url())
            }
            val text = response.body?.string().orEmpty()
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                text,
                response.request.url.toString()
            )
        }
    }
}
