package com.fellowship.app.ui.components

import android.graphics.Bitmap
import android.content.Context
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.LruCache
import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.theme.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.net.HttpURLConnection
import java.net.URL


/** Extracts an 11-character YouTube video ID from watch, youtu.be, shorts, or embed URLs. */
fun extractYouTubeVideoId(url: String?): String? {
    if (url.isNullOrBlank()) return null
    val patterns = listOf(
        Regex("""(?:youtube\.com/watch\?.*v=|youtu\.be/|youtube\.com/embed/|youtube\.com/shorts/)([a-zA-Z0-9_-]{11})""")
    )
    for (p in patterns) {
        p.find(url)?.let { return it.groupValues[1] }
    }
    return null
}

private object PhotoMemoryCache {
    private val cache = object : LruCache<String, Bitmap>(32 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bmp: Bitmap) {
        cache.put(key, bmp)
    }
}

private object PhotoDiskCache {
    private fun fileFor(context: Context, key: String): File {
        val dir = File(context.cacheDir, "thumb_cache")
        if (!dir.exists()) dir.mkdirs()
        val digest = MessageDigest.getInstance("SHA-256").digest(key.toByteArray(Charsets.UTF_8))
        val hex = digest.joinToString("") { "%02x".format(it) }
        return File(dir, "$hex.jpg")
    }

    fun load(context: Context, key: String): Bitmap? = runCatching {
        val f = fileFor(context, key)
        if (f.exists() && f.length() > 0L) BitmapFactory.decodeFile(f.absolutePath) else null
    }.getOrNull()

    fun save(context: Context, key: String, bmp: Bitmap) {
        runCatching {
            val f = fileFor(context, key)
            FileOutputStream(f).use { out ->
                bmp.compress(Bitmap.CompressFormat.JPEG, 85, out)
            }
        }
    }
}

/**
 * Loads and caches a photo from either a local file path/file:// URI or a Cloudflare R2 https:// URL.
 * Shows a clean subtle image placeholder while loading (never a video play button).
 */
@Composable
fun CloudPhotoImage(
    urlOrPath: String?,
    contentDescription: String,
    modifier: Modifier = Modifier,
    contentScale: ContentScale = ContentScale.Crop
) {
    val key = urlOrPath?.trim().orEmpty()
    var bitmap by remember(key) { mutableStateOf(if (key.isNotEmpty()) PhotoMemoryCache.get(key) else null) }

    LaunchedEffect(key) {
        if (key.isEmpty() || bitmap != null) return@LaunchedEffect
        val loaded = withContext(Dispatchers.IO) {
            runCatching {
                when {
                    key.startsWith("http://") || key.startsWith("https://") -> {
                        val conn = (URL(key).openConnection() as HttpURLConnection).apply {
                            connectTimeout = 10_000
                            readTimeout = 20_000
                            doInput = true
                        }
                        conn.inputStream.use { input ->
                            BitmapFactory.decodeStream(input)
                        }
                    }
                    key.startsWith("file://") -> {
                        val path = Uri.parse(key).path ?: return@runCatching null
                        if (File(path).exists()) BitmapFactory.decodeFile(path) else null
                    }
                    else -> {
                        if (File(key).exists()) BitmapFactory.decodeFile(key) else null
                    }
                }
            }.getOrNull()
        }
        if (loaded != null) {
            PhotoMemoryCache.put(key, loaded)
            bitmap = loaded
        }
    }

    val bmp = bitmap
    if (bmp != null) {
        Image(
            bitmap = bmp.asImageBitmap(),
            contentDescription = contentDescription,
            contentScale = contentScale,
            modifier = modifier
        )
    } else {
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Ink.surface),
            contentAlignment = Alignment.Center
        ) {
            Lc(
                icon = L.drawable.lucide_ic_image,
                tint = Ink.faint,
                size = 32.dp
            )
        }
    }
}

/**
 * Extracts and caches a real video frame thumbnail using Android's built-in MediaMetadataRetriever
 * for both local file:// videos and Cloudflare R2 https:// videos, with a clean play-button overlay.
 */
@Composable
fun CloudVideoThumbnail(
    videoUrl: String?,
    @DrawableRes fallbackThumbnailRes: Int,
    contentDescription: String,
    playButtonSize: Dp = 58.dp,
    cornerRadius: Dp = 10.dp,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val ytId = remember(videoUrl) { extractYouTubeVideoId(videoUrl) }
    if (ytId != null) {
        Box(
            modifier = modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(cornerRadius))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            CloudPhotoImage(
                urlOrPath = "https://i.ytimg.com/vi/$ytId/hqdefault.jpg",
                contentDescription = contentDescription,
                modifier = Modifier.fillMaxSize()
            )
            if (playButtonSize > 0.dp) {
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(icon = L.drawable.lucide_ic_play, tint = Color.White, size = playButtonSize * 0.44f)
                }
            }
        }
        return
    }

    val context = LocalContext.current
    val rawKey = videoUrl?.trim().orEmpty()
    val cacheKey = if (rawKey.isNotEmpty()) "vid:$rawKey" else ""
    var bitmap by remember(cacheKey) { mutableStateOf(if (cacheKey.isNotEmpty()) PhotoMemoryCache.get(cacheKey) else null) }

    LaunchedEffect(cacheKey) {
        if (cacheKey.isEmpty() || bitmap != null) return@LaunchedEffect
        val frame = withContext(Dispatchers.IO) {
            // 1. Check persistent disk cache first so cold starts / updates / clear recents render instantly
            PhotoDiskCache.load(context, cacheKey)?.let { return@withContext it }
            // 2. Otherwise extract real frame and persist it to disk
            val retriever = MediaMetadataRetriever()
            try {
                when {
                    rawKey.startsWith("http://") || rawKey.startsWith("https://") -> {
                        retriever.setDataSource(rawKey, emptyMap())
                    }
                    rawKey.startsWith("file://") -> {
                        val path = Uri.parse(rawKey).path ?: return@withContext null
                        if (!File(path).exists()) return@withContext null
                        retriever.setDataSource(path)
                    }
                    else -> {
                        if (!File(rawKey).exists()) return@withContext null
                        retriever.setDataSource(rawKey)
                    }
                }
                val extracted = retriever.getFrameAtTime(1_000_000L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                    ?: retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                if (extracted != null) {
                    PhotoDiskCache.save(context, cacheKey, extracted)
                }
                extracted
            } catch (_: Throwable) {
                null
            } finally {
                runCatching { retriever.release() }
            }
        }
        if (frame != null) {
            PhotoMemoryCache.put(cacheKey, frame)
            bitmap = frame
        }
    }

    val bmp = bitmap
    if (bmp != null) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bmp.asImageBitmap(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (playButtonSize > 0.dp) {
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(
                        icon = L.drawable.lucide_ic_play,
                        tint = Color.White,
                        size = playButtonSize * 0.48f
                    )
                }
            }
        }
    } else if (rawKey.isNotEmpty()) {
        // Neutral dark placeholder while loading/extracting an R2 or local video cover (avoids blue fallback flash)
        Box(
            modifier = modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(cornerRadius))
                .background(Color(0xFF141414))
                .clickable { onClick() },
            contentAlignment = Alignment.Center
        ) {
            if (playButtonSize > 0.dp) {
                Box(
                    modifier = Modifier
                        .size(playButtonSize)
                        .clip(CircleShape)
                        .background(Color.Black.copy(alpha = 0.55f)),
                    contentAlignment = Alignment.Center
                ) {
                    Lc(
                        icon = L.drawable.lucide_ic_play,
                        tint = Color.White,
                        size = playButtonSize * 0.48f
                    )
                }
            }
        }
    } else {
        VideoThumbnailCard(
            thumbnailRes = fallbackThumbnailRes,
            playButtonSize = playButtonSize,
            cornerRadius = cornerRadius,
            onClick = onClick
        )
    }
}


/**
 * Library collage thumbnail for multi-photo event posts.
 * - 1 photo: full-bleed CloudPhotoImage
 * - 2 photos: 50/50 side-by-side
 * - 3 photos: lead left + 2 stacked right
 * - 4+ photos: 2x2 grid with +N badge on bottom-right cell
 */
@Composable
fun CloudPhotoCollage(
    photoUrls: List<String>,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val gap = 2.dp
    when {
        photoUrls.size <= 1 -> {
            CloudPhotoImage(
                urlOrPath = photoUrls.firstOrNull(),
                contentDescription = contentDescription,
                modifier = modifier.fillMaxSize()
            )
        }
        photoUrls.size == 2 -> {
            Row(modifier = modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CloudPhotoImage(photoUrls[0], contentDescription, Modifier.weight(1f).fillMaxHeight())
                CloudPhotoImage(photoUrls[1], contentDescription, Modifier.weight(1f).fillMaxHeight())
            }
        }
        photoUrls.size == 3 -> {
            Row(modifier = modifier.fillMaxSize(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                CloudPhotoImage(photoUrls[0], contentDescription, Modifier.weight(1.2f).fillMaxHeight())
                Column(modifier = Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(gap)) {
                    CloudPhotoImage(photoUrls[1], contentDescription, Modifier.weight(1f).fillMaxWidth())
                    CloudPhotoImage(photoUrls[2], contentDescription, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
        else -> {
            val extra = photoUrls.size - 4
            Column(modifier = modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(gap)) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CloudPhotoImage(photoUrls[0], contentDescription, Modifier.weight(1f).fillMaxHeight())
                    CloudPhotoImage(photoUrls[1], contentDescription, Modifier.weight(1f).fillMaxHeight())
                }
                Row(modifier = Modifier.weight(1f).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap)) {
                    CloudPhotoImage(photoUrls[2], contentDescription, Modifier.weight(1f).fillMaxHeight())
                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        CloudPhotoImage(photoUrls[3], contentDescription, Modifier.fillMaxSize())
                        if (extra > 0) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.52f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "+$extra",
                                    color = Color.White,
                                    fontSize = 20.sp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
