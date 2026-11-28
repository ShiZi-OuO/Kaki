package com.shizi.cirrusmusic.player

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.SystemClock
import android.util.LruCache
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.shizi.cirrusmusic.data.netease.AudioQuality
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.DemoTrack
import com.shizi.cirrusmusic.ui.state.RepeatPlayMode
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Bridges Compose UI state, NeteaseRepository (XEAPI stream URLs & lyrics),
 * and AndroidX Media3 MediaController connected to [CirrusPlaybackService].
 */
class CirrusPlayerController(
    context: Context,
    private val repository: NeteaseRepository,
    private val uiState: CirrusUiState,
) {
    private val appContext = context.applicationContext
    private val stateStore = PlaybackStateStore(appContext)
    private val historyStore = HistoryStore(appContext)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null
    private var loadJob: Job? = null
    private var tickerJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var saveStateJob: Job? = null
    private var pendingTrack: Pair<DemoTrack, Long>? = null
    private var pendingResumeSeekMs: Long = 0L
    private var loadingTrackId: String? = null
    private var lastSavedAtMs: Long = 0L
    private var scrobbledTrackSessionKey: String = ""
    private var preloadedNextForSessionKey: String = ""
    private var gaplessQueuedTrackId: String? = null
    private var gaplessQueuedInfo: com.shizi.cirrusmusic.data.netease.StreamUrlInfo? = null
    private var isRefillingFm: Boolean = false
    private var trackPlaySessionSeq: Int = 0

    private data class PreloadedStreamEntry(
        val quality: AudioQuality,
        val info: com.shizi.cirrusmusic.data.netease.StreamUrlInfo,
        val cachedAtElapsedMs: Long = SystemClock.elapsedRealtime(),
    )

    private val preloadedStreams = LruCache<String, PreloadedStreamEntry>(16)

    fun restoreSavedState() {
        uiState.wifiQuality = PlaybackPreferences.getWifiQuality(appContext)
        uiState.cellularQuality = PlaybackPreferences.getCellularQuality(appContext)
        uiState.cacheLimitMb = PlaybackPreferences.getCacheLimitMb(appContext)
        uiState.loudnessNormalized = PlaybackPreferences.isLoudnessEnabled(appContext)

        scope.launch {
            val (listening, search, saved) = withContext(Dispatchers.IO) {
                Triple(
                    historyStore.loadListeningHistory(),
                    historyStore.loadSearchHistory(),
                    if (uiState.queue.isEmpty()) stateStore.load() else null,
                )
            }
            if (uiState.listeningHistory.isEmpty()) uiState.listeningHistory = listening
            if (uiState.searchHistory.isEmpty()) uiState.searchHistory = search

            if (uiState.queue.isNotEmpty() || saved == null) return@launch
            uiState.queue.clear()
            uiState.queue.addAll(saved.queue)
            uiState.currentIndex = saved.currentIndex
            uiState.positionMs = saved.positionMs
            uiState.durationMs = saved.durationMs
            uiState.progress = if (saved.durationMs > 0L) {
                (saved.positionMs.toFloat() / saved.durationMs.toFloat()).coerceIn(0f, 1f)
            } else {
                0f
            }
            uiState.repeatMode = saved.repeatMode
            uiState.selectedQuality = saved.quality
            uiState.playbackSpeed = saved.speed
            // Only force isPlaying=false if MediaController isn't already actively playing in the background!
            uiState.isPlaying = controller?.isPlaying == true
            uiState.syncBaseQueueFromCurrent()
            syncFromController()
            syncWidget()
            // Warm up lyrics for the restored track right away
            val cur = uiState.currentTrack ?: return@launch
            if (!cur.isLocal) {
                val lyrics = repository.loadSongLyrics(cur.id)
                if (uiState.currentTrack?.id == cur.id) {
                    uiState.currentLyrics = lyrics
                }
            }
        }
    }

    fun persistCurrentState(immediate: Boolean = false) {
        val idx = uiState.currentIndex
        if (uiState.queue.isEmpty() || idx !in uiState.queue.indices) return
        val snapshot = PlaybackStateStore.SavedPlaybackState(
            queue = uiState.queue.toList(),
            currentIndex = idx,
            positionMs = uiState.positionMs,
            durationMs = uiState.durationMs,
            repeatMode = uiState.repeatMode,
            quality = uiState.selectedQuality,
            speed = uiState.playbackSpeed,
        )
        lastSavedAtMs = SystemClock.elapsedRealtime()
        saveStateJob?.cancel()
        if (immediate) {
            stateStore.save(snapshot)
        } else {
            saveStateJob = scope.launch(Dispatchers.IO) {
                stateStore.save(snapshot)
            }
        }
    }

    init {
        CirrusSessionBridge.handler = object : CirrusSessionBridge.ActionHandler {
            override fun onSessionNext() {
                scope.launch { uiState.nextTrack() }
            }

            override fun onSessionPrev() {
                scope.launch { uiState.prevTrack() }
            }

            override fun onSessionToggleLike() {
                scope.launch {
                    val cur = uiState.currentTrack ?: return@launch
                    if (!cur.isLocal) {
                        toggleLike(cur.id)
                    }
                }
            }

            override fun onSessionCycleRepeat() {
                scope.launch {
                    uiState.cycleRepeatMode()
                    persistCurrentState()
                }
            }
        }
        val token = SessionToken(appContext, ComponentName(appContext, CirrusPlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                runCatching { future.get() }.onSuccess { mc ->
                    controller = mc
                    mc.addListener(playerListener)
                    mc.playbackParameters = PlaybackParameters(uiState.playbackSpeed)
                    syncFromController()
                    if (mc.isPlaying) ensureTickerRunning()
                    pendingTrack?.let { (t, seekMs) ->
                        pendingTrack = null
                        loadAndPlay(t, seekMs)
                    }
                }
            },
            ContextCompat.getMainExecutor(appContext),
        )
    }

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (loadingTrackId != null) return
            uiState.isPlaying = isPlaying
            syncWidget()
            if (isPlaying) {
                ensureTickerRunning()
            } else {
                tickerJob?.cancel()
                persistCurrentState()
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            val mc = controller
            val activeId = uiState.currentTrack?.id
            if (loadingTrackId != null || (activeId != null && mc?.currentMediaItem?.mediaId != activeId)) {
                return
            }
            uiState.isBuffering = playbackState == Player.STATE_BUFFERING
            if (playbackState == Player.STATE_READY) {
                val dur = mc?.duration ?: 0L
                if (dur > 0L) uiState.durationMs = dur
                val resumeMs = pendingResumeSeekMs
                if (resumeMs > 0L && mc != null) {
                    pendingResumeSeekMs = 0L
                    val target = if (dur > 0L) resumeMs.coerceAtMost((dur - 1000L).coerceAtLeast(0L)) else resumeMs
                    if (kotlin.math.abs(mc.currentPosition - target) > 1500L) {
                        mc.seekTo(target)
                    }
                }
                if (mc?.isPlaying == true) ensureTickerRunning()
            }
            if (playbackState == Player.STATE_ENDED) {
                if (uiState.sleepTimerMinutes == -1) {
                    // Stop after current track
                    uiState.sleepTimerMinutes = 0
                    uiState.sleepTimerDeadlineMs = 0L
                    uiState.isPlaying = false
                    return
                }
                when (uiState.repeatMode) {
                    RepeatPlayMode.RepeatOne -> {
                        controller?.seekTo(0L)
                        controller?.play()
                    }
                    RepeatPlayMode.Shuffle, RepeatPlayMode.Sequence, RepeatPlayMode.Heartbeat -> {
                        uiState.nextTrack()
                    }
                }
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            val newId = mediaItem?.mediaId ?: return
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && newId == gaplessQueuedTrackId) {
                // True 0ms ExoPlayer gapless transition! Sync UI state without touching AudioTrack or reloading.
                val nextIdx = uiState.queue.indexOfFirst { it.id == newId }
                if (nextIdx >= 0) {
                    trackPlaySessionSeq++
                    uiState.currentIndex = nextIdx
                    val newTrack = uiState.queue[nextIdx]
                    uiState.positionMs = 0L
                    uiState.progress = 0f
                    val dur = controller?.duration?.takeIf { it > 0L } ?: (newTrack.durationSec * 1000L)
                    uiState.durationMs = dur
                    uiState.currentStreamInfo = gaplessQueuedInfo
                    uiState.playbackError = null
                    uiState.isBuffering = false
                    gaplessQueuedTrackId = null
                    gaplessQueuedInfo = null
                    preloadedNextForSessionKey = ""

                    val cachedLyrics = if (newTrack.isLocal) null else repository.getCachedLyrics(newTrack.id)
                    uiState.currentLyrics = cachedLyrics ?: emptyList()
                    if (!newTrack.isLocal && cachedLyrics == null) {
                        scope.launch {
                            val loaded = repository.loadSongLyrics(newTrack.id)
                            if (uiState.currentTrack?.id == newTrack.id) {
                                uiState.currentLyrics = loaded
                            }
                        }
                    }
                    syncWidget(trackOverride = newTrack)
                    persistCurrentState()
                    maybeRefillPersonalFm()
                }
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            uiState.isBuffering = false
            uiState.isPlaying = false
            uiState.playbackError = "播放失败：${error.errorCodeName}"
        }
    }

    /** Re-syncs UI play/pause & progress immediately from the live MediaController (e.g. on ON_RESUME / reconnect). */
    fun syncFromController() {
        val mc = controller ?: return
        if (loadingTrackId != null) return
        val liveMediaId = mc.currentMediaItem?.mediaId
        if (!liveMediaId.isNullOrBlank()) {
            val matchIdx = uiState.queue.indexOfFirst { it.id == liveMediaId }
            if (matchIdx >= 0 && matchIdx != uiState.currentIndex) {
                uiState.currentIndex = matchIdx
            }
        }
        if (mc.mediaItemCount > 0) {
            uiState.isPlaying = mc.isPlaying
            uiState.isBuffering = mc.playbackState == Player.STATE_BUFFERING
            val dur = mc.duration.coerceAtLeast(0L)
            val pos = mc.currentPosition.coerceAtLeast(0L)
            if (dur > 0L) {
                uiState.durationMs = dur
                uiState.positionMs = pos
                uiState.progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
            }
            if (mc.isPlaying) ensureTickerRunning()
        }
    }

    private fun ensureTickerRunning() {
        if (tickerJob?.isActive == true) return
        tickerJob = scope.launch {
            while (isActive) {
                val mc = controller ?: break
                val curTrack = uiState.currentTrack
                val mediaMatches = curTrack != null && mc.currentMediaItem?.mediaId == curTrack.id
                if (mediaMatches && loadingTrackId == null && mc.mediaItemCount > 0 && pendingResumeSeekMs == 0L) {
                    if (uiState.isPlaying != mc.isPlaying) {
                        uiState.isPlaying = mc.isPlaying
                    }
                    if (!mc.isPlaying) break
                }
                if (mediaMatches && loadingTrackId == null && mc.mediaItemCount > 0 && mc.playbackState == Player.STATE_READY && pendingResumeSeekMs == 0L) {
                    val pos = mc.currentPosition.coerceAtLeast(0L)
                    val dur = mc.duration.coerceAtLeast(0L)
                    uiState.positionMs = pos
                    if (dur > 0L) {
                        uiState.durationMs = dur
                        uiState.progress = (pos.toFloat() / dur.toFloat()).coerceIn(0f, 1f)
                    }
                    if (mc.isPlaying && SystemClock.elapsedRealtime() - lastSavedAtMs >= 3000L) {
                        persistCurrentState()
                    }
                    // Record local listening history + anti-duplicate NetEase scrobble after 15s played
                    val sessionKey = "${curTrack.id}_$trackPlaySessionSeq"
                    if (mc.isPlaying && pos >= 15_000L && scrobbledTrackSessionKey != sessionKey) {
                        scrobbledTrackSessionKey = sessionKey
                        val playedSec = (pos / 1000L).toInt()
                        scope.launch {
                            val updated = withContext(Dispatchers.IO) {
                                historyStore.recordPlayedTrack(curTrack)
                            }
                            uiState.listeningHistory = updated
                            if (!curTrack.isLocal) {
                                repository.reportScrobble(curTrack.id, playedSec)
                            }
                        }
                    }
                    // True Media3 Gapless preloading: past 45% or within 30s of end, pre-resolve next track AND append to ExoPlayer!
                    if (mc.isPlaying &&
                        dur > 8_000L &&
                        (pos >= (dur * 45L) / 100L || dur - pos <= 30_000L) &&
                        preloadedNextForSessionKey != sessionKey &&
                        uiState.sleepTimerMinutes != -1 &&
                        uiState.repeatMode != RepeatPlayMode.RepeatOne &&
                        uiState.queue.size > 1
                    ) {
                        preloadedNextForSessionKey = sessionKey
                        val nextIdx = (uiState.currentIndex + 1) % uiState.queue.size
                        val nextTrack = uiState.queue.getOrNull(nextIdx)
                        if (nextTrack != null && nextTrack.id != curTrack.id) {
                            if (nextTrack.isLocal) {
                                queueGaplessItemOnMain(nextTrack, nextTrack.localUri, null, null)
                            } else {
                                val nextQuality = PlaybackPreferences.effectiveQuality(appContext)
                                scope.launch(Dispatchers.IO) {
                                    val info = repository.loadStreamUrl(nextTrack.id, nextQuality.apiLevel)
                                    val url = info.url
                                    if (!url.isNullOrBlank()) {
                                        val cacheKey = "track_${nextTrack.id}_${nextQuality.apiLevel}"
                                        preloadedStreams.put(nextTrack.id, PreloadedStreamEntry(nextQuality, info))
                                        CirrusAudioCache.preloadHead(
                                            context = appContext,
                                            url = url,
                                            cacheKey = cacheKey,
                                        )
                                        withContext(Dispatchers.Main.immediate) {
                                            if (uiState.currentTrack?.id == curTrack.id &&
                                                uiState.repeatMode != RepeatPlayMode.RepeatOne &&
                                                uiState.sleepTimerMinutes != -1
                                            ) {
                                                queueGaplessItemOnMain(nextTrack, url, cacheKey, info)
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                // Monotonic sleep timer check (immune to wall-clock changes / Doze drift)
                val deadline = uiState.sleepTimerDeadlineMs
                if (deadline > 0L && SystemClock.elapsedRealtime() >= deadline) {
                    uiState.sleepTimerMinutes = 0
                    uiState.sleepTimerDeadlineMs = 0L
                    controller?.pause()
                }
                delay(250L)
            }
        }
    }

    fun loadAndPlay(track: DemoTrack, seekMs: Long = 0L, explicitQuality: AudioQuality? = null) {
        val sessionSeq = ++trackPlaySessionSeq
        maybeRefillPersonalFm()
        val targetQuality = explicitQuality ?: PlaybackPreferences.effectiveQuality(appContext)
        uiState.selectedQuality = targetQuality
        persistCurrentState()
        syncWidget(trackOverride = track)
        val mc = controller
        if (mc == null) {
            pendingTrack = track to seekMs
            return
        }
        loadJob?.cancel()
        loadingTrackId = track.id
        gaplessQueuedTrackId = null
        gaplessQueuedInfo = null
        preloadedNextForSessionKey = ""
        if (mc.currentMediaItem?.mediaId != track.id) {
            // Stop old track immediately so its position can never bleed into the new track's UI
            mc.pause()
        }
        loadJob = scope.launch {
            uiState.isBuffering = true
            uiState.playbackError = null
            uiState.currentStreamInfo = null
            val cachedLyrics = if (track.isLocal) null else repository.getCachedLyrics(track.id)
            uiState.currentLyrics = cachedLyrics ?: emptyList()
            if (seekMs == 0L) {
                uiState.positionMs = 0L
                uiState.progress = 0f
                uiState.durationMs = track.durationSec * 1000L
            } else {
                uiState.positionMs = seekMs
                val estDur = uiState.durationMs.takeIf { it > 0L } ?: (track.durationSec * 1000L)
                uiState.progress = (seekMs.toFloat() / estDur.toFloat()).coerceIn(0f, 1f)
            }

            if (track.isLocal) {
                // Local MediaStore audio: play directly via content:// URI without XEAPI or SimpleCache
                val metadata = MediaMetadata.Builder()
                    .setTitle(track.title)
                    .setArtist(track.artist)
                    .setAlbumTitle(track.album)
                    .apply {
                        if (track.coverUrl.isNotBlank()) {
                            setArtworkUri(Uri.parse(track.coverUrl))
                        }
                    }
                    .build()
                val item = MediaItem.Builder()
                    .setMediaId(track.id)
                    .setUri(Uri.parse(track.localUri))
                    .setMediaMetadata(metadata)
                    .build()
                pendingResumeSeekMs = seekMs.coerceAtLeast(0L)
                if (seekMs > 0L) {
                    mc.setMediaItem(item, seekMs)
                } else {
                    mc.setMediaItem(item)
                }
                loadingTrackId = null
                mc.playbackParameters = PlaybackParameters(uiState.playbackSpeed)
                mc.prepare()
                mc.play()
                ensureTickerRunning()
                return@launch
            }

            // Fetch lyrics if not cached + preload ±2 neighbor tracks' lyrics in background
            launch {
                if (cachedLyrics == null) {
                    val lyrics = repository.loadSongLyrics(track.id)
                    if (isActive && sessionSeq == trackPlaySessionSeq && uiState.currentTrack?.id == track.id) {
                        uiState.currentLyrics = lyrics
                    }
                }
                val qSize = uiState.queue.size
                if (isActive && qSize > 1) {
                    val idx = uiState.currentIndex
                    val neighborIds = listOf(-2, -1, 1, 2).mapNotNull { offset ->
                        val tIdx = ((idx + offset) % qSize + qSize) % qSize
                        uiState.queue.getOrNull(tIdx)?.takeIf { !it.isLocal }?.id
                    }.distinct()
                    repository.preloadLyrics(neighborIds)
                }
            }

            // Use gapless pre-resolved URL if available and fresh (within TTL), otherwise fetch live via XEAPI
            var resolvedQuality = targetQuality
            val preloaded = preloadedStreams.remove(track.id)
            val preloadedFresh = preloaded != null &&
                preloaded.quality == targetQuality &&
                !preloaded.info.url.isNullOrBlank() &&
                SystemClock.elapsedRealtime() - preloaded.cachedAtElapsedMs <= PRELOAD_STREAM_TTL_MS
            var info = if (preloadedFresh) {
                preloaded!!.info
            } else {
                repository.loadStreamUrl(track.id, targetQuality.apiLevel)
            }
            if (!isActive || sessionSeq != trackPlaySessionSeq || uiState.currentTrack?.id != track.id) return@launch
            if (info.url.isNullOrBlank() && targetQuality != AudioQuality.Standard) {
                resolvedQuality = AudioQuality.Standard
                info = repository.loadStreamUrl(track.id, AudioQuality.Standard.apiLevel)
            }
            if (!isActive || sessionSeq != trackPlaySessionSeq || uiState.currentTrack?.id != track.id) return@launch

            val streamUrl = info.url
            if (streamUrl.isNullOrBlank()) {
                loadingTrackId = null
                uiState.isBuffering = false
                uiState.isPlaying = false
                uiState.playbackError = info.message.ifBlank { "暂无可用音源（可能需要登录会员或受版权限制）" }
                return@launch
            }

            uiState.currentStreamInfo = info
            val metadata = MediaMetadata.Builder()
                .setTitle(track.title)
                .setArtist(track.artist)
                .setAlbumTitle(track.album)
                .apply {
                    if (track.coverUrl.isNotBlank()) {
                        setArtworkUri(Uri.parse(track.coverUrl))
                    }
                }
                .build()
            val item = MediaItem.Builder()
                .setMediaId(track.id)
                .setUri(streamUrl)
                .setCustomCacheKey("track_${track.id}_${resolvedQuality.apiLevel}")
                .setMediaMetadata(metadata)
                .build()

            pendingResumeSeekMs = seekMs.coerceAtLeast(0L)
            if (seekMs > 0L) {
                mc.setMediaItem(item, seekMs)
            } else {
                mc.setMediaItem(item)
            }
            loadingTrackId = null
            mc.playbackParameters = PlaybackParameters(uiState.playbackSpeed)
            mc.prepare()
            mc.play()
            ensureTickerRunning()
        }
    }

    fun togglePlayPause() {
        val mc = controller ?: return
        if (mc.isPlaying) {
            mc.pause()
            persistCurrentState()
        } else if (mc.mediaItemCount > 0) {
            mc.play()
        } else {
            // Cold-start resume: re-fetch fresh XEAPI URL and seek right back to saved positionMs!
            uiState.currentTrack?.let { loadAndPlay(it, seekMs = uiState.positionMs) }
        }
    }

    fun seekToFraction(fraction: Float) {
        val mc = controller ?: return
        val dur = uiState.durationMs
        if (dur > 0L) {
            val target = (dur * fraction.coerceIn(0f, 1f)).toLong()
            uiState.positionMs = target
            uiState.progress = fraction.coerceIn(0f, 1f)
            if (mc.mediaItemCount > 0) {
                mc.seekTo(target)
            } else {
                uiState.currentTrack?.let { loadAndPlay(it, seekMs = target) }
            }
            persistCurrentState()
        }
    }

    fun seekToMs(targetMs: Long) {
        val mc = controller ?: return
        val safe = targetMs.coerceAtLeast(0L)
        uiState.positionMs = safe
        if (uiState.durationMs > 0L) {
            uiState.progress = (safe.toFloat() / uiState.durationMs.toFloat()).coerceIn(0f, 1f)
        }
        if (mc.mediaItemCount > 0) {
            mc.seekTo(safe)
        } else {
            uiState.currentTrack?.let { loadAndPlay(it, seekMs = safe) }
        }
        persistCurrentState()
    }

    fun changeQuality(quality: AudioQuality) {
        if (uiState.selectedQuality == quality) return
        uiState.selectedQuality = quality
        persistCurrentState()
        val cur = uiState.currentTrack ?: return
        val pos = controller?.currentPosition?.takeIf { controller?.mediaItemCount ?: 0 > 0 }?.coerceAtLeast(0L)
            ?: uiState.positionMs
        loadAndPlay(cur, seekMs = pos, explicitQuality = quality)
    }

    fun changeSpeed(speed: Float) {
        uiState.playbackSpeed = speed
        controller?.playbackParameters = PlaybackParameters(speed)
        persistCurrentState()
    }

    private fun queueGaplessItemOnMain(
        nextTrack: DemoTrack,
        uriStr: String,
        cacheKey: String?,
        streamInfo: com.shizi.cirrusmusic.data.netease.StreamUrlInfo?,
    ) {
        val mc = controller ?: return
        if (loadingTrackId != null || mc.mediaItemCount == 0) return
        // Trim any previously queued-ahead item before adding the fresh next item
        val curIdx = mc.currentMediaItemIndex
        while (mc.mediaItemCount > curIdx + 1) {
            mc.removeMediaItem(mc.mediaItemCount - 1)
        }
        val metadata = MediaMetadata.Builder()
            .setTitle(nextTrack.title)
            .setArtist(nextTrack.artist)
            .setAlbumTitle(nextTrack.album)
            .apply {
                if (nextTrack.coverUrl.isNotBlank()) {
                    setArtworkUri(Uri.parse(nextTrack.coverUrl))
                }
            }
            .build()
        val builder = MediaItem.Builder()
            .setMediaId(nextTrack.id)
            .setUri(Uri.parse(uriStr))
            .setMediaMetadata(metadata)
        if (!cacheKey.isNullOrBlank()) {
            builder.setCustomCacheKey(cacheKey)
        }
        mc.addMediaItem(builder.build())
        gaplessQueuedTrackId = nextTrack.id
        gaplessQueuedInfo = streamInfo
    }

    fun invalidateGaplessNext() {
        gaplessQueuedTrackId = null
        gaplessQueuedInfo = null
        preloadedNextForSessionKey = ""
        val mc = controller ?: return
        val curIdx = mc.currentMediaItemIndex
        while (mc.mediaItemCount > curIdx + 1 && curIdx >= 0) {
            mc.removeMediaItem(mc.mediaItemCount - 1)
        }
    }

    fun setSleepTimer(minutes: Int) {
        sleepTimerJob?.cancel()
        uiState.sleepTimerMinutes = minutes
        if (minutes == -1) invalidateGaplessNext()
        if (minutes > 0) {
            val deadline = SystemClock.elapsedRealtime() + minutes * 60_000L
            uiState.sleepTimerDeadlineMs = deadline
            sleepTimerJob = scope.launch {
                while (isActive) {
                    val remainingMs = deadline - SystemClock.elapsedRealtime()
                    if (remainingMs <= 0L) {
                        uiState.sleepTimerMinutes = 0
                        uiState.sleepTimerDeadlineMs = 0L
                        controller?.pause()
                        break
                    }
                    delay(remainingMs.coerceAtMost(30_000L))
                }
            }
        } else {
            uiState.sleepTimerDeadlineMs = 0L
        }
    }

    fun toggleLike(trackId: String) {
        val currentlyLiked = trackId in uiState.likedTrackIds
        val targetLike = !currentlyLiked
        // Optimistic update
        uiState.likedTrackIds = if (targetLike) uiState.likedTrackIds + trackId else uiState.likedTrackIds - trackId
        syncWidget()
        scope.launch {
            val ok = repository.setTrackLiked(trackId, targetLike)
            if (!ok) {
                // Revert if API failed
                uiState.likedTrackIds = if (currentlyLiked) uiState.likedTrackIds + trackId else uiState.likedTrackIds - trackId
                syncWidget()
            }
        }
    }

    private fun maybeRefillPersonalFm() {
        if (!uiState.isPersonalFmMode || isRefillingFm) return
        val remaining = uiState.queue.size - 1 - uiState.currentIndex
        if (remaining > 1) return
        isRefillingFm = true
        scope.launch {
            try {
                val more = repository.loadPersonalFm()
                if (more.isNotEmpty() && uiState.isPersonalFmMode) {
                    uiState.appendPersonalFmTracks(more)
                    persistCurrentState()
                }
            } finally {
                isRefillingFm = false
            }
        }
    }

    fun activateHeartbeatMode() {
        val cur = uiState.currentTrack ?: return
        val likedPlId = uiState.userPlaylists.firstOrNull()?.id ?: return
        if (cur.isLocal) return
        scope.launch {
            val tracks = repository.loadIntelligenceList(cur.id, likedPlId)
            if (uiState.repeatMode != RepeatPlayMode.Heartbeat) return@launch
            if (tracks.isEmpty()) {
                android.widget.Toast.makeText(appContext, "暂未获取到心动推荐列表", android.widget.Toast.LENGTH_SHORT).show()
                return@launch
            }
            val dedup = tracks.filterNot { it.id == cur.id }
            uiState.queue.clear()
            uiState.queue.add(cur)
            uiState.queue.addAll(dedup)
            uiState.currentIndex = 0
            persistCurrentState()
            syncWidget()
            android.widget.Toast.makeText(appContext, "已开启心动模式（${uiState.queue.size} 首）", android.widget.Toast.LENGTH_SHORT).show()
        }
    }

    fun syncWidget(
        trackOverride: DemoTrack? = null,
    ) {
        val t = trackOverride ?: uiState.currentTrack
        val liked = t != null && !t.isLocal && t.id in uiState.likedTrackIds
        CirrusPlaybackService.updateCustomButtons(liked = liked, repeatMode = uiState.repeatMode)
    }

    fun release() {
        CirrusSessionBridge.handler = null
        persistCurrentState(immediate = true)
        loadJob?.cancel()
        tickerJob?.cancel()
        sleepTimerJob?.cancel()
        saveStateJob?.cancel()
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        scope.cancel()
    }

    companion object {
        private const val PRELOAD_STREAM_TTL_MS = 10 * 60_000L
    }
}
