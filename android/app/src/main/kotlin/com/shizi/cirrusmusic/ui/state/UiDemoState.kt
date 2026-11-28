package com.shizi.cirrusmusic.ui.state

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.shizi.cirrusmusic.data.netease.AccountProfile
import com.shizi.cirrusmusic.data.netease.AudioQuality
import com.shizi.cirrusmusic.data.netease.LyricLine
import com.shizi.cirrusmusic.data.netease.StreamUrlInfo
import com.shizi.cirrusmusic.player.HistoryEntry
import com.shizi.cirrusmusic.ui.components.CoverLyricSpeed
import com.shizi.cirrusmusic.ui.components.CoverLyricStyle
import com.shizi.cirrusmusic.ui.components.SeamStyle
import com.shizi.cirrusmusic.ui.theme.CirrusSeedPresets
import com.shizi.cirrusmusic.ui.theme.ColorSeedSource
import com.shizi.cirrusmusic.ui.theme.ThemeMode

enum class PlayerVisualStyle(val label: String) {
    Material("Material 播放页"),
    Fluid("流光背景播放页"),
}

enum class TabletLayoutStyle(
    val label: String,
    val description: String,
) {
    ThreePane("三栏常驻", "左侧导航栏、中间浏览区与右侧常驻播放卡并排呈现，切歌与看词互不打断。"),
    CompactFloating("紧凑悬浮底栏", "保持全宽浏览视野，底部将导航胶囊与播放条单排并列居中收拢，兼顾大屏与熟悉手感。"),
}

enum class CompactDockPlayerSide(val label: String) {
    Left("导航栏左侧"),
    Right("导航栏右侧"),
}

enum class RepeatPlayMode(val label: String) {
    Sequence("列表循环"),
    Shuffle("随机播放"),
    RepeatOne("单曲循环"),
    Heartbeat("心动模式"),
}

enum class SettingsSection(val title: String) {
    Appearance("外观与动效"),
    Audio("音质与缓存"),
    General("备份与关于"),
}

@Immutable
data class DemoTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val qualityBadge: String,
    val coverPrimary: Color,
    val coverSecondary: Color,
    val coverUrl: String = "",
    val localUri: String = "",
) {
    val isLocal: Boolean get() = localUri.isNotBlank()
}

@Immutable
data class DemoPlaylist(
    val id: String,
    val title: String,
    val subtitle: String,
    val tag: String,
    val coverPrimary: Color,
    val coverSecondary: Color,
    val trackCount: Int,
    val coverUrl: String = "",
)

/**
 * Single UI state holder for CirrusMusic (Phase 2/3 live NetEase + Media3 playback).
 * Zero hardcoded demo songs or fake playlists — all content comes from NeteaseRepository.
 */
@Stable
class CirrusUiState {
    var themeMode by mutableStateOf(ThemeMode.System)
    var seedSource by mutableStateOf(ColorSeedSource.Cover)
    var customSeedIndex by mutableIntStateOf(0)
    var playerStyle by mutableStateOf(PlayerVisualStyle.Fluid)
    var seamStyle by mutableStateOf(SeamStyle.Tide)
    var coverLyricStyle by mutableStateOf(CoverLyricStyle.FlyOut)
    var coverLyricSpeed by mutableStateOf(CoverLyricSpeed.Standard)
    var isMiniPlayerHidden by mutableStateOf(false)

    // Real playback queue & engine state
    val queue = mutableStateListOf<DemoTrack>()
    private var baseQueue: List<DemoTrack> = emptyList()
    private var heartbeatAnchorIndex: Int = 0
    var currentIndex by mutableIntStateOf(-1)
    var isPlaying by mutableStateOf(false)
    var isBuffering by mutableStateOf(false)
    var progress by mutableFloatStateOf(0f)
    var positionMs by mutableLongStateOf(0L)
    var durationMs by mutableLongStateOf(0L)
    var playbackError by mutableStateOf<String?>(null)
    var repeatMode by mutableStateOf(RepeatPlayMode.Sequence)
    var selectedQuality by mutableStateOf(AudioQuality.Lossless)
    var wifiQuality by mutableStateOf(AudioQuality.Lossless)
    var cellularQuality by mutableStateOf(AudioQuality.Exhigh)
    var cacheLimitMb by mutableIntStateOf(512)
    var loudnessNormalized by mutableStateOf(false)
    var tabletLayoutEnabled by mutableStateOf(false)
    var tabletLayoutStyle by mutableStateOf(TabletLayoutStyle.ThreePane)
    var compactDockPlayerSide by mutableStateOf(CompactDockPlayerSide.Right)
    var currentStreamInfo by mutableStateOf<StreamUrlInfo?>(null)
    var playbackSpeed by mutableFloatStateOf(1.0f)
    var sleepTimerMinutes by mutableIntStateOf(0) // 0=off, -1=after current track, >0=minutes
    var sleepTimerDeadlineMs by mutableLongStateOf(0L)
    var currentLyrics by mutableStateOf<List<LyricLine>>(emptyList())
    var showLyricTranslation by mutableStateOf(true)
    var likedTrackIds by mutableStateOf<Set<String>>(emptySet())
    var listeningHistory by mutableStateOf<List<HistoryEntry>>(emptyList())
    var searchHistory by mutableStateOf<List<String>>(emptyList())

    // Navigation & overlays
    var isFullPlayerOpen by mutableStateOf(false)
    var isQueueSheetOpen by mutableStateOf(false)
    var isHistorySheetOpen by mutableStateOf(false)
    var openedSettingsSection by mutableStateOf<SettingsSection?>(null)
    val isSettingsOpen: Boolean get() = openedSettingsSection != null
    var isQrLoginOpen by mutableStateOf(false)
    var isCloudDriveOpen by mutableStateOf(false)
    var isLocalMusicOpen by mutableStateOf(false)
    var isToplistOpen by mutableStateOf(false)
    var isCommentsSheetOpen by mutableStateOf(false)
    var isPersonalFmMode by mutableStateOf(false)
    var openedPlaylist by mutableStateOf<DemoPlaylist?>(null)
    var actionMenuTrack by mutableStateOf<DemoTrack?>(null)

    // P1 Cloud Drive & Local Music state
    var cloudTracks by mutableStateOf<List<DemoTrack>>(emptyList())
    var cloudTotalCount by mutableIntStateOf(0)
    var cloudUsedBytes by mutableLongStateOf(0L)
    var cloudMaxBytes by mutableLongStateOf(0L)
    var isCloudLoading by mutableStateOf(false)
    var localTracks by mutableStateOf<List<DemoTrack>>(emptyList())
    var isLocalScanning by mutableStateOf(false)

    // Live NetEase data state
    var accountProfile by mutableStateOf<AccountProfile?>(null)
    var isDiscoverLoading by mutableStateOf(true)
    var isPlaylistLoading by mutableStateOf(false)
    var discoverPlaylists by mutableStateOf<List<DemoPlaylist>>(emptyList())
    var toplistPlaylists by mutableStateOf<List<DemoPlaylist>>(emptyList())
    var dailySongs by mutableStateOf<List<DemoTrack>>(emptyList())
    var userPlaylists by mutableStateOf<List<DemoPlaylist>>(emptyList())
    var hotSearchKeywords by mutableStateOf<List<String>>(emptyList())
    var openedPlaylistTracks by mutableStateOf<List<DemoTrack>>(emptyList())

    // Controller hooks bound by CirrusApp
    internal var onRequestPlayTrack: ((DemoTrack) -> Unit)? = null
    internal var onRequestTogglePlayPause: (() -> Unit)? = null
    internal var onRequestSeekFraction: ((Float) -> Unit)? = null
    internal var onRequestSeekMs: ((Long) -> Unit)? = null
    internal var onRequestChangeQuality: ((AudioQuality) -> Unit)? = null
    internal var onRequestChangeSpeed: ((Float) -> Unit)? = null
    internal var onRequestSetSleepTimer: ((Int) -> Unit)? = null
    internal var onRequestToggleLike: ((String) -> Unit)? = null
    internal var onRequestActivateHeartbeat: (() -> Unit)? = null
    internal var onRequestSyncSession: (() -> Unit)? = null
    internal var onRequestInvalidateGapless: (() -> Unit)? = null

    val currentTrack: DemoTrack?
        get() = queue.getOrNull(currentIndex)

    val customSeedColor: Color
        get() = CirrusSeedPresets.getOrElse(customSeedIndex) { CirrusSeedPresets.first() }.color

    fun isTrackLiked(trackId: String): Boolean = trackId in likedTrackIds

    fun togglePlayPause() {
        onRequestTogglePlayPause?.invoke()
    }

    fun seekToFraction(fraction: Float) {
        onRequestSeekFraction?.invoke(fraction)
    }

    fun seekToMs(ms: Long) {
        onRequestSeekMs?.invoke(ms)
    }

    fun changeQuality(quality: AudioQuality) {
        onRequestChangeQuality?.invoke(quality)
    }

    fun changeSpeed(speed: Float) {
        onRequestChangeSpeed?.invoke(speed)
    }

    fun setSleepTimer(minutes: Int) {
        onRequestSetSleepTimer?.invoke(minutes)
    }

    fun toggleLikeCurrent() {
        val id = currentTrack?.id ?: return
        onRequestToggleLike?.invoke(id)
    }

    fun syncBaseQueueFromCurrent() {
        if (repeatMode != RepeatPlayMode.Shuffle && repeatMode != RepeatPlayMode.Heartbeat) {
            baseQueue = queue.toList()
        } else if (baseQueue.isEmpty()) {
            baseQueue = queue.toList()
        }
    }

    private fun restoreBaseQueueKeepingCurrent() {
        val cur = currentTrack
        if (baseQueue.isEmpty()) return
        queue.clear()
        if (cur != null) {
            val foundIdx = baseQueue.indexOfFirst { it.id == cur.id }
            if (foundIdx >= 0) {
                queue.addAll(baseQueue)
                currentIndex = foundIdx
            } else {
                // Current track was a Heartbeat recommendation not in baseQueue:
                // place it right after the anchor song where Heartbeat started,
                // so Next continues directly with the track AFTER the anchor song!
                val insertPos = (heartbeatAnchorIndex + 1).coerceIn(0, baseQueue.size)
                queue.addAll(baseQueue.subList(0, insertPos))
                queue.add(cur)
                queue.addAll(baseQueue.subList(insertPos, baseQueue.size))
                currentIndex = insertPos
            }
        } else {
            queue.addAll(baseQueue)
            currentIndex = 0.coerceAtMost(queue.lastIndex)
        }
    }

    private fun applyShuffledQueueKeepingCurrent() {
        val source = baseQueue.ifEmpty { queue.toList() }
        if (source.size <= 1) return
        val cur = currentTrack
        val rest = if (cur != null) source.filterNot { it.id == cur.id }.shuffled() else source.shuffled()
        queue.clear()
        if (cur != null) {
            queue.add(cur)
            queue.addAll(rest)
            currentIndex = 0
        } else {
            queue.addAll(rest)
            currentIndex = 0
        }
    }

    fun playTracks(tracks: List<DemoTrack>, startIndex: Int = 0) {
        if (tracks.isEmpty()) return
        isPersonalFmMode = false
        baseQueue = tracks.toList()
        if (repeatMode == RepeatPlayMode.Heartbeat) {
            repeatMode = RepeatPlayMode.Sequence
        }
        val safeStart = startIndex.coerceIn(0, tracks.lastIndex)
        queue.clear()
        if (repeatMode == RepeatPlayMode.Shuffle && tracks.size > 1) {
            val picked = tracks[safeStart]
            val rest = tracks.filterIndexed { idx, _ -> idx != safeStart }.shuffled()
            queue.add(picked)
            queue.addAll(rest)
            currentIndex = 0
        } else {
            queue.addAll(tracks)
            currentIndex = safeStart
        }
        isMiniPlayerHidden = false
        currentTrack?.let { onRequestPlayTrack?.invoke(it) }
    }

    fun startPersonalFm(tracks: List<DemoTrack>) {
        if (tracks.isEmpty()) return
        repeatMode = RepeatPlayMode.Sequence
        playTracks(tracks, 0)
        isPersonalFmMode = true
    }

    fun appendPersonalFmTracks(more: List<DemoTrack>) {
        if (!isPersonalFmMode || more.isEmpty()) return
        val existing = queue.map { it.id }.toHashSet()
        val fresh = more.filter { it.id !in existing }
        if (fresh.isNotEmpty()) {
            queue.addAll(fresh)
            baseQueue = queue.toList()
        }
    }

    fun selectTrack(track: DemoTrack) {
        val idx = queue.indexOfFirst { it.id == track.id }
        if (idx >= 0) {
            currentIndex = idx
        } else {
            queue.add(0, track)
            currentIndex = 0
            if (repeatMode != RepeatPlayMode.Heartbeat && baseQueue.none { it.id == track.id }) {
                baseQueue = listOf(track) + baseQueue
            }
        }
        isMiniPlayerHidden = false
        onRequestPlayTrack?.invoke(track)
    }

    fun playNext(track: DemoTrack) {
        if (queue.isEmpty() || currentIndex !in queue.indices) {
            selectTrack(track)
            return
        }
        val existing = queue.indexOfFirst { it.id == track.id }
        if (existing == currentIndex) return
        if (existing >= 0) {
            queue.removeAt(existing)
            if (existing < currentIndex) currentIndex--
        }
        val insertIdx = (currentIndex + 1).coerceAtMost(queue.size)
        queue.add(insertIdx, track)
        if (repeatMode != RepeatPlayMode.Shuffle && repeatMode != RepeatPlayMode.Heartbeat) {
            baseQueue = queue.toList()
        }
        onRequestInvalidateGapless?.invoke()
    }

    fun removeFromQueue(index: Int) {
        if (index !in queue.indices || index == currentIndex) return
        val removed = queue.removeAt(index)
        if (index < currentIndex) currentIndex--
        if (repeatMode != RepeatPlayMode.Heartbeat) {
            baseQueue = baseQueue.filterNot { it.id == removed.id }
        }
        onRequestInvalidateGapless?.invoke()
    }

    fun nextTrack() {
        if (queue.isEmpty()) return
        currentIndex = (currentIndex + 1) % queue.size
        currentTrack?.let { onRequestPlayTrack?.invoke(it) }
    }

    fun prevTrack() {
        if (queue.isEmpty()) return
        currentIndex = if (currentIndex <= 0) queue.lastIndex else currentIndex - 1
        currentTrack?.let { onRequestPlayTrack?.invoke(it) }
    }

    fun cycleRepeatMode() {
        val cur = currentTrack
        val likedPlaylistId = userPlaylists.firstOrNull()?.id
        val canHeartbeat = accountProfile != null &&
            likedPlaylistId != null &&
            cur != null &&
            !cur.isLocal &&
            (cur.id in likedTrackIds || openedPlaylist?.id == likedPlaylistId)

        val prevMode = repeatMode
        if (prevMode == RepeatPlayMode.Sequence || prevMode == RepeatPlayMode.RepeatOne) {
            baseQueue = queue.toList()
        }

        val nextMode = when (prevMode) {
            RepeatPlayMode.Sequence -> RepeatPlayMode.Shuffle
            RepeatPlayMode.Shuffle -> RepeatPlayMode.RepeatOne
            RepeatPlayMode.RepeatOne -> if (canHeartbeat) RepeatPlayMode.Heartbeat else RepeatPlayMode.Sequence
            RepeatPlayMode.Heartbeat -> RepeatPlayMode.Sequence
        }
        repeatMode = nextMode

        when {
            nextMode == RepeatPlayMode.Shuffle -> applyShuffledQueueKeepingCurrent()
            nextMode == RepeatPlayMode.Heartbeat -> {
                heartbeatAnchorIndex = if (cur != null) {
                    baseQueue.indexOfFirst { it.id == cur.id }.takeIf { it >= 0 } ?: currentIndex.coerceAtLeast(0)
                } else {
                    currentIndex.coerceAtLeast(0)
                }
                onRequestActivateHeartbeat?.invoke()
            }
            prevMode == RepeatPlayMode.Shuffle || prevMode == RepeatPlayMode.Heartbeat -> restoreBaseQueueKeepingCurrent()
        }
        onRequestInvalidateGapless?.invoke()
        onRequestSyncSession?.invoke()
    }
}
