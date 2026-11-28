package com.shizi.cirrusmusic.ui.components

import android.content.Context
import android.os.SystemClock
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.imageLoader
import coil.request.CachePolicy
import coil.request.ImageRequest
import com.shizi.cirrusmusic.ui.state.DemoTrack

private const val PRELOAD_DEDUP_TTL_MS = 60_000L
private val recentPreloadedUrls = LruCache<String, Long>(96)

internal fun resolveArtworkUrl(coverUrl: String, sizeParam: Int): String {
    if (coverUrl.isBlank()) return ""
    if (!coverUrl.startsWith("http://") && !coverUrl.startsWith("https://")) return coverUrl
    return if (!coverUrl.contains("param=")) {
        val sep = if (coverUrl.contains("?")) "&" else "?"
        "${coverUrl}${sep}param=${sizeParam}y${sizeParam}"
    } else {
        coverUrl
    }
}

/**
 * Preloads artwork URLs into Coil's memory & disk cache so swiping between
 * neighboring tracks renders the full-res cover instantaneously on frame 0.
 * Deduplicates identical URL preloads within [PRELOAD_DEDUP_TTL_MS].
 */
fun preloadArtworks(context: Context, coverUrls: List<String>, sizeParam: Int = 800) {
    if (coverUrls.isEmpty()) return
    val appCtx = context.applicationContext
    val loader = appCtx.imageLoader
    val now = SystemClock.elapsedRealtime()
    for (raw in coverUrls) {
        val url = resolveArtworkUrl(raw, sizeParam)
        if (url.isBlank()) continue
        val lastAt = recentPreloadedUrls.get(url)
        if (lastAt != null && now - lastAt < PRELOAD_DEDUP_TTL_MS) continue
        recentPreloadedUrls.put(url, now)
        val req = ImageRequest.Builder(appCtx)
            .data(url)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
        loader.enqueue(req)
    }
}

/**
 * Preloads current and ±2 neighboring queue covers for instant swipe/morph transitions.
 */
fun preloadNeighborArtworks(
    context: Context,
    queue: List<DemoTrack>,
    currentIndex: Int,
    includeThumbnail: Boolean = true,
) {
    val size = queue.size
    if (size == 0 || currentIndex !in 0 until size) return
    val urls = listOf(-2, -1, 0, 1, 2).mapNotNull { offset ->
        val targetIdx = ((currentIndex + offset) % size + size) % size
        queue.getOrNull(targetIdx)?.coverUrl?.takeIf { it.isNotBlank() }
    }.distinct()
    preloadArtworks(context, urls, sizeParam = 800)
    if (includeThumbnail) {
        preloadArtworks(context, urls, sizeParam = 180)
    }
}

/**
 * Unified artwork surface with smooth gradient placeholder and Coil async loading.
 * Automatically requests resized thumbnails from NetEase CDN (`?param=...`) when appropriate.
 */
@Composable
fun CirrusArtwork(
    coverUrl: String,
    fallbackPrimary: Color,
    fallbackSecondary: Color,
    modifier: Modifier = Modifier,
    cornerRadius: Dp = 12.dp,
    sizeParam: Int = 400,
    crossfadeMs: Int = 200,
) {
    val context = LocalContext.current
    val shape = remember(cornerRadius) { RoundedCornerShape(cornerRadius) }
    val fallbackBrush = remember(fallbackPrimary, fallbackSecondary) {
        Brush.linearGradient(listOf(fallbackPrimary, fallbackSecondary))
    }
    val resolvedUrl = remember(coverUrl, sizeParam) { resolveArtworkUrl(coverUrl, sizeParam) }

    Box(
        modifier = modifier
            .clip(shape)
            .background(fallbackBrush),
    ) {
        if (resolvedUrl.isNotBlank()) {
            val request = remember(context, resolvedUrl, crossfadeMs) {
                ImageRequest.Builder(context)
                    .data(resolvedUrl)
                    .apply { if (crossfadeMs > 0) crossfade(crossfadeMs) else crossfade(false) }
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build()
            }
            AsyncImage(
                model = request,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
