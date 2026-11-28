package com.shizi.cirrusmusic.data.repository

import android.content.Context
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import com.shizi.cirrusmusic.data.netease.AccountProfile
import com.shizi.cirrusmusic.data.netease.HotSearchItem
import com.shizi.cirrusmusic.data.netease.NeteaseGateway
import com.shizi.cirrusmusic.data.netease.NeteasePlaylist
import com.shizi.cirrusmusic.data.netease.NeteaseTrack
import com.shizi.cirrusmusic.data.netease.QrPollResult
import com.shizi.cirrusmusic.data.netease.SessionStore
import com.shizi.cirrusmusic.ui.state.DemoPlaylist
import com.shizi.cirrusmusic.ui.state.DemoTrack
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Clean Repository layer decoupling Compose UI from NeteaseGateway & SessionStore.
 */
class NeteaseRepository(context: Context) {
    private val sessionStore = SessionStore(context.applicationContext)
    private val gateway = NeteaseGateway(sessionStore)

    private suspend inline fun <T> runIo(
        crossinline fallback: (Throwable) -> T,
        crossinline block: () -> T,
    ): T {
        val callerJob = currentCoroutineContext()[Job]
        return withContext(Dispatchers.IO) {
            ensureActive()
            gateway.activeCoroutineJob.set(callerJob)
            try {
                val result = block()
                ensureActive()
                result
            } catch (ce: CancellationException) {
                throw ce
            } catch (err: Throwable) {
                ensureActive()
                fallback(err)
            } finally {
                gateway.activeCoroutineJob.remove()
            }
        }
    }

    fun cachedProfile(): AccountProfile? {
        val snap = sessionStore.read()
        if (!snap.isLoggedIn) return null
        return AccountProfile(
            userId = snap.userId,
            nickname = snap.nickname.ifBlank { "网易云用户" },
            avatarUrl = snap.avatarUrl,
            vipType = snap.vipType,
        )
    }

    fun hasSavedCookie(): Boolean = sessionStore.read().musicU.isNotBlank()

    /** Reads AndroidKeyStore session off the main thread during cold start. */
    suspend fun loadCachedAuthSnapshot(): Pair<AccountProfile?, Boolean> = withContext(Dispatchers.IO) {
        val snap = sessionStore.read()
        val profile = if (snap.isLoggedIn) {
            AccountProfile(
                userId = snap.userId,
                nickname = snap.nickname.ifBlank { "网易云用户" },
                avatarUrl = snap.avatarUrl,
                vipType = snap.vipType,
            )
        } else {
            null
        }
        profile to snap.musicU.isNotBlank()
    }

    suspend fun refreshAccountProfile(): AccountProfile? = runIo({ null }) {
        gateway.fetchAccountProfile()
    }

    fun logout() {
        sessionStore.clearSession()
    }

    suspend fun createQrUnikey(): String? = runIo({ null }) {
        gateway.createQrUnikey()
    }

    suspend fun pollQrLogin(unikey: String): QrPollResult = runIo({
        QrPollResult(
            state = com.shizi.cirrusmusic.data.netease.QrPollState.Error,
            code = -1,
            message = it.message ?: "网络错误",
        )
    }) {
        gateway.pollQrLogin(unikey)
    }

    suspend fun loadPersonalizedPlaylists(limit: Int = 12): List<DemoPlaylist> = runIo({ emptyList() }) {
        gateway.fetchPersonalizedPlaylists(limit).map { it.toUi() }
    }

    suspend fun loadToplists(): List<DemoPlaylist> = runIo({ emptyList() }) {
        gateway.fetchToplists().map { it.toUi() }
    }

    suspend fun loadDailyRecommendSongs(): List<DemoTrack> = runIo({ emptyList() }) {
        gateway.fetchDailyRecommendSongs().map { it.toUi() }
    }

    suspend fun loadPersonalFm(): List<DemoTrack> = runIo({ emptyList() }) {
        gateway.fetchPersonalFm().map { it.toUi() }
    }

    suspend fun loadHotSearch(): List<HotSearchItem> = runIo({ emptyList() }) {
        gateway.fetchHotSearch()
    }

    suspend fun searchTracks(keywords: String): List<DemoTrack> = runIo({ emptyList() }) {
        gateway.searchTracks(keywords, limit = 30).map { it.toUi() }
    }

    suspend fun searchPlaylists(keywords: String): List<DemoPlaylist> = runIo({ emptyList() }) {
        gateway.searchPlaylists(keywords, limit = 20).map { it.toUi() }
    }

    suspend fun loadPlaylistTracks(playlistId: String): List<DemoTrack> = runIo({ emptyList() }) {
        gateway.fetchPlaylistDetail(playlistId)?.tracks?.map { it.toUi() } ?: emptyList()
    }

    suspend fun loadUserPlaylists(userId: Long): List<DemoPlaylist> = runIo({ emptyList() }) {
        gateway.fetchUserPlaylists(userId).map { it.toUi() }
    }

    suspend fun loadStreamUrl(songId: String, level: String): com.shizi.cirrusmusic.data.netease.StreamUrlInfo =
        runIo({
            com.shizi.cirrusmusic.data.netease.StreamUrlInfo(
                url = null,
                actualLevel = "",
                type = "",
                sizeBytes = 0L,
                bitrate = 0L,
                isFreeTrial = false,
                message = it.message ?: "获取音源失败",
            )
        }) {
            gateway.fetchSongStreamUrl(songId, level)
        }

    private val lyricCache = LruCache<String, List<com.shizi.cirrusmusic.data.netease.LyricLine>>(80)

    suspend fun loadSongLyrics(songId: String): List<com.shizi.cirrusmusic.data.netease.LyricLine> {
        lyricCache.get(songId)?.let { return it }
        val loaded = runIo({ emptyList() }) { gateway.fetchSongLyrics(songId) }
        if (loaded.isNotEmpty()) lyricCache.put(songId, loaded)
        return loaded
    }

    fun getCachedLyrics(songId: String): List<com.shizi.cirrusmusic.data.netease.LyricLine>? = lyricCache.get(songId)

    suspend fun preloadLyrics(songIds: List<String>) {
        val callerJob = currentCoroutineContext()[Job]
        withContext(Dispatchers.IO) {
            gateway.activeCoroutineJob.set(callerJob)
            try {
                for (id in songIds) {
                    ensureActive()
                    if (id.isBlank() || lyricCache.get(id) != null) continue
                    try {
                        val loaded = gateway.fetchSongLyrics(id)
                        if (loaded.isNotEmpty()) lyricCache.put(id, loaded)
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        // Ignore transient preload error
                    }
                }
            } finally {
                gateway.activeCoroutineJob.remove()
            }
        }
    }

    suspend fun loadLikedIds(userId: Long): Set<String> = runIo({ emptySet() }) {
        gateway.fetchLikedSongIds(userId)
    }

    suspend fun setTrackLiked(songId: String, like: Boolean): Boolean = runIo({ false }) {
        gateway.likeSong(songId, like)
    }

    suspend fun reportScrobble(songId: String, playedSec: Int): Boolean = runIo({ false }) {
        gateway.scrobbleTrack(songId, playedSec)
    }

    suspend fun createPlaylist(name: String, isPrivate: Boolean = false): DemoPlaylist? = runIo({ null }) {
        gateway.createPlaylist(name, isPrivate)?.toUi()
    }

    suspend fun addTrackToPlaylist(playlistId: String, songId: String): Boolean = runIo({ false }) {
        gateway.manipulatePlaylistTrack(playlistId, songId, add = true)
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, songId: String): Boolean = runIo({ false }) {
        gateway.manipulatePlaylistTrack(playlistId, songId, add = false)
    }

    suspend fun deletePlaylist(playlistId: String): Boolean = runIo({ false }) {
        gateway.deletePlaylist(playlistId)
    }

    suspend fun loadIntelligenceList(songId: String, playlistId: String): List<DemoTrack> = runIo({ emptyList() }) {
        gateway.fetchIntelligenceList(songId, playlistId).map { it.toUi() }
    }

    suspend fun loadSongComments(
        songId: String,
        sortMode: com.shizi.cirrusmusic.data.netease.CommentSortMode,
        pageNo: Int = 1,
        beforeTime: Long = 0L,
    ): com.shizi.cirrusmusic.data.netease.CommentPage = runIo({
        com.shizi.cirrusmusic.data.netease.CommentPage(emptyList(), 0L, false, 0L)
    }) {
        gateway.fetchSongComments(
            songId = songId,
            sortMode = sortMode,
            pageNo = pageNo,
            pageSize = 20,
            beforeTime = beforeTime,
        )
    }

    suspend fun loadCommentFloor(
        songId: String,
        parentCommentId: String,
        time: Long = -1L,
    ): com.shizi.cirrusmusic.data.netease.CommentFloorPage = runIo({
        com.shizi.cirrusmusic.data.netease.CommentFloorPage(null, emptyList(), 0L, false, -1L)
    }) {
        gateway.fetchCommentFloor(songId = songId, parentCommentId = parentCommentId, time = time, limit = 20)
    }

    data class CloudDriveUiPage(
        val tracks: List<DemoTrack>,
        val totalCount: Int,
        val usedBytes: Long,
        val maxBytes: Long,
        val hasMore: Boolean,
    )

    suspend fun loadCloudSongs(limit: Int = 100, offset: Int = 0): CloudDriveUiPage = runIo({
        CloudDriveUiPage(emptyList(), 0, 0L, 0L, false)
    }) {
        val page = gateway.fetchCloudSongs(limit = limit, offset = offset)
        CloudDriveUiPage(
            tracks = page.tracks.map { it.toUi() },
            totalCount = page.totalCount,
            usedBytes = page.usedBytes,
            maxBytes = page.maxBytes,
            hasMore = page.hasMore,
        )
    }

    private fun NeteaseTrack.toUi(): DemoTrack {
        val (p, s) = paletteForKey(id)
        return DemoTrack(
            id = id,
            title = title,
            artist = artist,
            album = album,
            durationSec = durationSec,
            qualityBadge = qualityBadge,
            coverPrimary = p,
            coverSecondary = s,
            coverUrl = coverUrl,
        )
    }

    private fun NeteasePlaylist.toUi(): DemoPlaylist {
        val (p, s) = paletteForKey(id)
        return DemoPlaylist(
            id = id,
            title = title,
            subtitle = subtitle,
            tag = tag,
            coverPrimary = p,
            coverSecondary = s,
            trackCount = trackCount,
            coverUrl = coverUrl,
        )
    }

    private fun paletteForKey(key: String): Pair<Color, Color> {
        val idx = abs(key.hashCode().toLong() % PALETTES.size).toInt()
        return PALETTES[idx]
    }

    companion object {
        private val PALETTES = arrayOf(
            Color(0xFF3A5F8A) to Color(0xFF8FAFD1),
            Color(0xFF9C3D4A) to Color(0xFFD98A6C),
            Color(0xFF3A7060) to Color(0xFF93C4A8),
            Color(0xFF5D4682) to Color(0xFFB093D1),
            Color(0xFF8C6239) to Color(0xFFD9B282),
            Color(0xFF283593) to Color(0xFF7986CB),
            Color(0xFF00695C) to Color(0xFF80CBC4),
            Color(0xFFAD1457) to Color(0xFFF48FB1),
        )
    }
}
