package com.shizi.cirrusmusic.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import java.io.File

/**
 * Process-wide Media3 streaming audio cache (`SimpleCache` with LRU eviction).
 * Keyed by stable `track_<id>_<level>` customCacheKey so cached songs replay
 * instantaneously even after expiring NetEase CDN query tokens rotate.
 */
@OptIn(UnstableApi::class)
object CirrusAudioCache {
    @Volatile
    private var cache: SimpleCache? = null

    private fun cacheDir(context: Context): File = File(context.applicationContext.cacheDir, "audio_cache")

    @Synchronized
    fun getOrCreate(context: Context): SimpleCache {
        cache?.let { return it }
        val appCtx = context.applicationContext
        val maxBytes = PlaybackPreferences.getCacheLimitMb(appCtx).toLong() * 1024L * 1024L
        val evictor = LeastRecentlyUsedCacheEvictor(maxBytes)
        val db = StandaloneDatabaseProvider(appCtx)
        return SimpleCache(cacheDir(appCtx), evictor, db).also { cache = it }
    }

    fun buildCacheDataSourceFactory(context: Context): DataSource.Factory {
        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(20_000)
        val cacheFactory = CacheDataSource.Factory()
            .setCache(getOrCreate(context))
            .setUpstreamDataSourceFactory(httpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        // Wrap with DefaultDataSource.Factory so content:// and file:// local audio bypass HTTP/Cache
        return DefaultDataSource.Factory(context.applicationContext, cacheFactory)
    }

    /**
     * Warms up the first [maxBytes] of an upcoming track into SimpleCache for near-gapless transitions.
     * No-ops if the cache key already has cached spans.
     */
    fun preloadHead(context: Context, url: String, cacheKey: String, maxBytes: Int = 256 * 1024) {
        if (url.isBlank() || cacheKey.isBlank()) return
        runCatching {
            val simpleCache = getOrCreate(context)
            if (simpleCache.getCachedLength(cacheKey, 0L, maxBytes.toLong()) >= maxBytes / 2L) return
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(10_000)
                .setReadTimeoutMs(10_000)
            val cacheDataSource = CacheDataSource.Factory()
                .setCache(simpleCache)
                .setUpstreamDataSourceFactory(httpFactory)
                .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
                .createDataSource()
            val spec = androidx.media3.datasource.DataSpec.Builder()
                .setUri(android.net.Uri.parse(url))
                .setKey(cacheKey)
                .setLength(maxBytes.toLong())
                .build()
            try {
                cacheDataSource.open(spec)
                val buf = ByteArray(16 * 1024)
                var readTotal = 0
                while (readTotal < maxBytes) {
                    val n = cacheDataSource.read(buf, 0, minOf(buf.size, maxBytes - readTotal))
                    if (n <= 0) break
                    readTotal += n
                }
            } finally {
                runCatching { cacheDataSource.close() }
            }
        }
    }

    fun currentUsageBytes(context: Context): Long {
        val active = cache
        if (active != null) return active.cacheSpace
        val dir = cacheDir(context)
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }

    @Synchronized
    fun clearCache(context: Context) {
        val active = cache
        if (active != null) {
            for (key in active.keys.toList()) {
                runCatching { active.removeResource(key) }
            }
        } else {
            runCatching { cacheDir(context).deleteRecursively() }
        }
    }

    @Synchronized
    fun updateCacheLimitMb(context: Context, limitMb: Int) {
        PlaybackPreferences.setCacheLimitMb(context, limitMb)
        // Re-create evictor cleanly if cache isn't actively locked; otherwise takes effect on next service start
        if (cache == null) return
        val active = cache!!
        val limitBytes = limitMb.toLong() * 1024L * 1024L
        if (active.cacheSpace > limitBytes) {
            for (key in active.keys.toList()) {
                if (active.cacheSpace <= limitBytes) break
                runCatching { active.removeResource(key) }
            }
        }
    }
}
