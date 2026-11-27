package com.shizi.cirrusmusic.data.repository

import android.content.Context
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * Clean Repository layer decoupling Compose UI from NeteaseGateway & SessionStore.
 */
class NeteaseRepository(context: Context) {
    private val sessionStore = SessionStore(context.applicationContext)
    private val gateway = NeteaseGateway(sessionStore)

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

    suspend fun refreshAccountProfile(): AccountProfile? = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchAccountProfile() }.getOrNull()
    }

    fun logout() {
        sessionStore.clearSession()
    }

    suspend fun createQrUnikey(): String? = withContext(Dispatchers.IO) {
        runCatching { gateway.createQrUnikey() }.getOrNull()
    }

    suspend fun pollQrLogin(unikey: String): QrPollResult = withContext(Dispatchers.IO) {
        runCatching { gateway.pollQrLogin(unikey) }.getOrElse {
            QrPollResult(
                state = com.shizi.cirrusmusic.data.netease.QrPollState.Error,
                code = -1,
                message = it.message ?: "网络错误",
            )
        }
    }

    suspend fun loadPersonalizedPlaylists(limit: Int = 12): List<DemoPlaylist> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchPersonalizedPlaylists(limit).map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadToplists(): List<DemoPlaylist> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchToplists().map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadDailyRecommendSongs(): List<DemoTrack> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchDailyRecommendSongs().map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadPersonalFm(): List<DemoTrack> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchPersonalFm().map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadHotSearch(): List<HotSearchItem> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchHotSearch() }.getOrDefault(emptyList())
    }

    suspend fun searchTracks(keywords: String): List<DemoTrack> = withContext(Dispatchers.IO) {
        runCatching { gateway.searchTracks(keywords, limit = 30).map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun searchPlaylists(keywords: String): List<DemoPlaylist> = withContext(Dispatchers.IO) {
        runCatching { gateway.searchPlaylists(keywords, limit = 20).map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadPlaylistTracks(playlistId: String): List<DemoTrack> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchPlaylistDetail(playlistId)?.tracks?.map { it.toUi() } ?: emptyList() }
            .getOrDefault(emptyList())
    }

    suspend fun loadUserPlaylists(userId: Long): List<DemoPlaylist> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchUserPlaylists(userId).map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadStreamUrl(songId: String, level: String): com.shizi.cirrusmusic.data.netease.StreamUrlInfo =
        withContext(Dispatchers.IO) {
            runCatching { gateway.fetchSongStreamUrl(songId, level) }.getOrElse {
                com.shizi.cirrusmusic.data.netease.StreamUrlInfo(
                    url = null,
                    actualLevel = "",
                    type = "",
                    sizeBytes = 0L,
                    bitrate = 0L,
                    isFreeTrial = false,
                    message = it.message ?: "获取音源失败",
                )
            }
        }

    private val lyricCache = java.util.concurrent.ConcurrentHashMap<String, List<com.shizi.cirrusmusic.data.netease.LyricLine>>()

    suspend fun loadSongLyrics(songId: String): List<com.shizi.cirrusmusic.data.netease.LyricLine> {
        lyricCache[songId]?.let { return it }
        return withContext(Dispatchers.IO) {
            val loaded = runCatching { gateway.fetchSongLyrics(songId) }.getOrDefault(emptyList())
            if (loaded.isNotEmpty()) lyricCache[songId] = loaded
            loaded
        }
    }

    fun getCachedLyrics(songId: String): List<com.shizi.cirrusmusic.data.netease.LyricLine>? = lyricCache[songId]

    suspend fun preloadLyrics(songIds: List<String>) = withContext(Dispatchers.IO) {
        for (id in songIds) {
            if (id.isBlank() || lyricCache.containsKey(id)) continue
            runCatching { gateway.fetchSongLyrics(id) }.getOrNull()?.let { loaded ->
                if (loaded.isNotEmpty()) lyricCache[id] = loaded
            }
        }
    }

    suspend fun loadLikedIds(userId: Long): Set<String> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchLikedSongIds(userId) }.getOrDefault(emptySet())
    }

    suspend fun setTrackLiked(songId: String, like: Boolean): Boolean = withContext(Dispatchers.IO) {
        runCatching { gateway.likeSong(songId, like) }.getOrDefault(false)
    }

    suspend fun reportScrobble(songId: String, playedSec: Int): Boolean = withContext(Dispatchers.IO) {
        runCatching { gateway.scrobbleTrack(songId, playedSec) }.getOrDefault(false)
    }

    suspend fun createPlaylist(name: String, isPrivate: Boolean = false): DemoPlaylist? = withContext(Dispatchers.IO) {
        runCatching { gateway.createPlaylist(name, isPrivate)?.toUi() }.getOrNull()
    }

    suspend fun addTrackToPlaylist(playlistId: String, songId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { gateway.manipulatePlaylistTrack(playlistId, songId, add = true) }.getOrDefault(false)
    }

    suspend fun removeTrackFromPlaylist(playlistId: String, songId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { gateway.manipulatePlaylistTrack(playlistId, songId, add = false) }.getOrDefault(false)
    }

    suspend fun deletePlaylist(playlistId: String): Boolean = withContext(Dispatchers.IO) {
        runCatching { gateway.deletePlaylist(playlistId) }.getOrDefault(false)
    }

    suspend fun loadIntelligenceList(songId: String, playlistId: String): List<DemoTrack> = withContext(Dispatchers.IO) {
        runCatching { gateway.fetchIntelligenceList(songId, playlistId).map { it.toUi() } }.getOrDefault(emptyList())
    }

    suspend fun loadSongComments(
        songId: String,
        sortMode: com.shizi.cirrusmusic.data.netease.CommentSortMode,
        pageNo: Int = 1,
        beforeTime: Long = 0L,
    ): com.shizi.cirrusmusic.data.netease.CommentPage = withContext(Dispatchers.IO) {
        runCatching {
            gateway.fetchSongComments(
                songId = songId,
                sortMode = sortMode,
                pageNo = pageNo,
                pageSize = 20,
                beforeTime = beforeTime,
            )
        }.getOrElse {
            com.shizi.cirrusmusic.data.netease.CommentPage(emptyList(), 0L, false, 0L)
        }
    }

    suspend fun loadCommentFloor(
        songId: String,
        parentCommentId: String,
        time: Long = -1L,
    ): com.shizi.cirrusmusic.data.netease.CommentFloorPage = withContext(Dispatchers.IO) {
        runCatching {
            gateway.fetchCommentFloor(songId = songId, parentCommentId = parentCommentId, time = time, limit = 20)
        }.getOrElse {
            com.shizi.cirrusmusic.data.netease.CommentFloorPage(null, emptyList(), 0L, false, -1L)
        }
    }

    data class CloudDriveUiPage(
        val tracks: List<DemoTrack>,
        val totalCount: Int,
        val usedBytes: Long,
        val maxBytes: Long,
        val hasMore: Boolean,
    )

    suspend fun loadCloudSongs(limit: Int = 100, offset: Int = 0): CloudDriveUiPage = withContext(Dispatchers.IO) {
        runCatching {
            val page = gateway.fetchCloudSongs(limit = limit, offset = offset)
            CloudDriveUiPage(
                tracks = page.tracks.map { it.toUi() },
                totalCount = page.totalCount,
                usedBytes = page.usedBytes,
                maxBytes = page.maxBytes,
                hasMore = page.hasMore,
            )
        }.getOrElse {
            CloudDriveUiPage(emptyList(), 0, 0L, 0L, false)
        }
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
        val palettes = listOf(
            Color(0xFF3A5F8A) to Color(0xFF8FAFD1),
            Color(0xFF9C3D4A) to Color(0xFFD98A6C),
            Color(0xFF3A7060) to Color(0xFF93C4A8),
            Color(0xFF5D4682) to Color(0xFFB093D1),
            Color(0xFF8C6239) to Color(0xFFD9B282),
            Color(0xFF283593) to Color(0xFF7986CB),
            Color(0xFF00695C) to Color(0xFF80CBC4),
            Color(0xFFAD1457) to Color(0xFFF48FB1),
        )
        return palettes[abs(key.hashCode()) % palettes.size]
    }
}
