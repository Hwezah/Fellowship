package com.fellowship.app.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.theme.Ink
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private object PhotoMemoryCache {
    private val cache = object : LruCache<String, Bitmap>(24 * 1024) {
        override fun sizeOf(key: String, value: Bitmap): Int = (value.byteCount / 1024).coerceAtLeast(1)
    }

    fun get(key: String): Bitmap? = cache.get(key)
    fun put(key: String, bmp: Bitmap) {
        cache.put(key, bmp)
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
