package com.shizi.cirrusmusic.data.netease

import androidx.compose.runtime.Immutable

@Immutable
data class AccountProfile(
    val userId: Long,
    val nickname: String,
    val avatarUrl: String,
    val vipType: Int,
)

@Immutable
data class NeteaseTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationSec: Int,
    val coverUrl: String,
    val fee: Int = 0,
    val qualityBadge: String = "SQ",
)

@Immutable
data class NeteasePlaylist(
    val id: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String,
    val trackCount: Int,
    val playCount: Long = 0L,
    val creatorName: String = "",
    val tag: String = "歌单",
)

data class NeteasePlaylistDetail(
    val playlist: NeteasePlaylist,
    val tracks: List<NeteaseTrack>,
)

@Immutable
data class HotSearchItem(
    val keyword: String,
    val content: String,
    val score: Long,
)

enum class QrPollState {
    WaitingScan,    // 801
    WaitingConfirm, // 802
    Success,        // 803
    Expired,        // 800
    Error,
}

data class QrPollResult(
    val state: QrPollState,
    val code: Int,
    val message: String,
    val nickname: String = "",
    val avatarUrl: String = "",
)

enum class AudioQuality(val apiLevel: String, val label: String, val shortBadge: String) {
    Standard("standard", "标准音质 (128k)", "标准"),
    Higher("higher", "较高音质 (192k)", "较高"),
    Exhigh("exhigh", "极高音质 (320k)", "HQ"),
    Lossless("lossless", "无损音质 (FLAC)", "SQ"),
    Hires("hires", "Hi-Res 高解析", "Hi-Res"),
    Sky("sky", "沉浸环绕声", "环绕"),
}

@Immutable
data class StreamUrlInfo(
    val url: String?,
    val actualLevel: String,
    val type: String,
    val sizeBytes: Long,
    val bitrate: Long,
    val isFreeTrial: Boolean,
    val message: String = "",
)

enum class CommentSortMode(val label: String, val sortType: Int) {
    Hot("最热", 2),
    Latest("最新", 3),
}

@Immutable
data class NeteaseComment(
    val id: String,
    val authorName: String,
    val avatarUrl: String,
    val content: String,
    val timeMs: Long,
    val timeStr: String,
    val likedCount: Long,
    val replyCount: Int = 0,
    val ipLocation: String = "",
    val repliedAuthor: String = "",
    val repliedContent: String = "",
)

data class CommentPage(
    val comments: List<NeteaseComment>,
    val totalCount: Long,
    val hasMore: Boolean,
    val nextCursor: Long,
)

data class CommentFloorPage(
    val ownerComment: NeteaseComment?,
    val replies: List<NeteaseComment>,
    val totalCount: Long,
    val hasMore: Boolean,
    val nextTime: Long,
)

data class CloudDrivePage(
    val tracks: List<NeteaseTrack>,
    val totalCount: Int,
    val usedBytes: Long,
    val maxBytes: Long,
    val hasMore: Boolean,
)
