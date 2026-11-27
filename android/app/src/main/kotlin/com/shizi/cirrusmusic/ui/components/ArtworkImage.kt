package com.shizi.cirrusmusic.ui.components

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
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
 */
fun preloadArtworks(context: Context, coverUrls: List<String>, sizeParam: Int = 800) {
    val loader = context.imageLoader
    for (raw in coverUrls) {
        val url = resolveArtworkUrl(raw, sizeParam)
        if (url.isBlank()) continue
        val req = ImageRequest.Builder(context)
            .data(url)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .build()
        loader.enqueue(req)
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
    val shape = RoundedCornerShape(cornerRadius)
    val resolvedUrl = resolveArtworkUrl(coverUrl, sizeParam)

    Box(
        modifier = modifier
            .clip(shape)
            .background(Brush.linearGradient(listOf(fallbackPrimary, fallbackSecondary))),
    ) {
        if (resolvedUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(LocalContext.current)
                    .data(resolvedUrl)
                    .apply { if (crossfadeMs > 0) crossfade(crossfadeMs) else crossfade(false) }
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .build(),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }
    }
}
