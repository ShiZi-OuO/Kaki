package com.shizi.cirrusmusic.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ThumbUp
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.data.netease.CommentSortMode
import com.shizi.cirrusmusic.data.netease.NeteaseComment
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import com.shizi.cirrusmusic.ui.state.DemoTrack
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SongCommentsBottomSheet(
    track: DemoTrack,
    repository: NeteaseRepository,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val scope = rememberCoroutineScope()

    var sortMode by remember(track.id) { mutableStateOf(CommentSortMode.Hot) }
    var comments by remember(track.id, sortMode) { mutableStateOf<List<NeteaseComment>>(emptyList()) }
    var totalCount by remember(track.id) { mutableLongStateOf(0L) }
    var pageNo by remember(track.id, sortMode) { mutableIntStateOf(1) }
    var nextCursor by remember(track.id, sortMode) { mutableLongStateOf(0L) }
    var hasMore by remember(track.id, sortMode) { mutableStateOf(false) }
    var isLoading by remember(track.id, sortMode) { mutableStateOf(true) }

    // Floor reply drill-down state
    var floorParent by remember(track.id) { mutableStateOf<NeteaseComment?>(null) }
    var floorReplies by remember(floorParent?.id) { mutableStateOf<List<NeteaseComment>>(emptyList()) }
    var floorTotal by remember(floorParent?.id) { mutableLongStateOf(0L) }
    var floorNextTime by remember(floorParent?.id) { mutableLongStateOf(-1L) }
    var floorHasMore by remember(floorParent?.id) { mutableStateOf(false) }
    var isFloorLoading by remember(floorParent?.id) { mutableStateOf(false) }

    LaunchedEffect(track.id, sortMode) {
        isLoading = true
        val page = repository.loadSongComments(track.id, sortMode, pageNo = 1, beforeTime = 0L)
        comments = page.comments
        totalCount = page.totalCount
        hasMore = page.hasMore
        nextCursor = page.nextCursor
        pageNo = 1
        isLoading = false
    }

    LaunchedEffect(floorParent?.id) {
        val parent = floorParent ?: return@LaunchedEffect
        isFloorLoading = true
        val floor = repository.loadCommentFloor(track.id, parent.id, time = -1L)
        floorReplies = floor.replies
        floorTotal = floor.totalCount
        floorHasMore = floor.hasMore
        floorNextTime = floor.nextTime
        isFloorLoading = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.84f),
        ) {
            val activeFloor = floorParent
            if (activeFloor == null) {
                // Main comments header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (totalCount > 0) "歌曲评论 (${formatCount(totalCount)})" else "歌曲评论",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "${track.title} · ${track.artist}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CommentSortMode.entries.forEach { mode ->
                            FilterChip(
                                selected = sortMode == mode,
                                onClick = { sortMode = mode },
                                label = { Text(mode.label) },
                            )
                        }
                    }
                }
                HorizontalDivider(modifier = Modifier.padding(top = 8.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                if (isLoading && comments.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                } else if (comments.isEmpty()) {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text("暂无评论", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        items(
                            items = comments,
                            key = { it.id },
                            contentType = { "comment_row" },
                        ) { comment ->
                            CommentRow(
                                comment = comment,
                                onOpenFloor = if (comment.replyCount > 0) {
                                    { floorParent = comment }
                                } else null,
                            )
                        }
                        if (hasMore) {
                            item(key = "load_more") {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    if (isLoading) {
                                        CircularProgressIndicator(modifier = Modifier.size(24.dp), strokeWidth = 2.dp)
                                    } else {
                                        TextButton(
                                            onClick = {
                                                scope.launch {
                                                    isLoading = true
                                                    val nextPage = pageNo + 1
                                                    val page = repository.loadSongComments(
                                                        songId = track.id,
                                                        sortMode = sortMode,
                                                        pageNo = nextPage,
                                                        beforeTime = nextCursor,
                                                    )
                                                    val existing = comments.map { it.id }.toHashSet()
                                                    comments = comments + page.comments.filter { it.id !in existing }
                                                    hasMore = page.hasMore
                                                    nextCursor = page.nextCursor
                                                    pageNo = nextPage
                                                    isLoading = false
                                                }
                                            },
                                        ) {
                                            Text("加载更多评论")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                // Floor replies header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(onClick = { floorParent = null }) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回评论列表")
                    }
                    Text(
                        text = "回复详情 (${floorTotal.coerceAtLeast(activeFloor.replyCount.toLong())})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item(key = "floor_owner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                        ) {
                            Box(modifier = Modifier.padding(12.dp)) {
                                CommentRow(comment = activeFloor, onOpenFloor = null)
                            }
                        }
                    }
                    if (isFloorLoading && floorReplies.isEmpty()) {
                        item(key = "floor_loading") {
                            Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                                CircularProgressIndicator(modifier = Modifier.size(26.dp), strokeWidth = 2.5.dp)
                            }
                        }
                    } else {
                        items(
                            items = floorReplies,
                            key = { it.id },
                            contentType = { "comment_row" },
                        ) { reply ->
                            CommentRow(comment = reply, onOpenFloor = null)
                        }
                        if (floorHasMore) {
                            item(key = "floor_more") {
                                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                                    TextButton(
                                        onClick = {
                                            scope.launch {
                                                isFloorLoading = true
                                                val more = repository.loadCommentFloor(track.id, activeFloor.id, time = floorNextTime)
                                                val existing = floorReplies.map { it.id }.toHashSet()
                                                floorReplies = floorReplies + more.replies.filter { it.id !in existing }
                                                floorHasMore = more.hasMore
                                                floorNextTime = more.nextTime
                                                isFloorLoading = false
                                            }
                                        },
                                    ) {
                                        Text(if (isFloorLoading) "加载中…" else "加载更多回复")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CommentRow(
    comment: NeteaseComment,
    onOpenFloor: (() -> Unit)?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        CirrusArtwork(
            coverUrl = comment.avatarUrl,
            fallbackPrimary = MaterialTheme.colorScheme.primaryContainer,
            fallbackSecondary = MaterialTheme.colorScheme.secondaryContainer,
            cornerRadius = 18.dp,
            sizeParam = 100,
            modifier = Modifier
                .size(36.dp)
                .clip(CircleShape),
        )
        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = comment.authorName,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    val meta = buildString {
                        append(comment.timeStr.ifBlank { formatTimestamp(comment.timeMs) })
                        if (comment.ipLocation.isNotBlank()) {
                            append(" · ")
                            append(comment.ipLocation)
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (comment.likedCount > 0L) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            Icons.Rounded.ThumbUp,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(13.dp),
                        )
                        Text(
                            text = formatCount(comment.likedCount),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = comment.content,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (comment.repliedContent.isNotBlank()) {
                Spacer(Modifier.height(6.dp))
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.7f))
                        .padding(horizontal = 10.dp, vertical = 6.dp),
                ) {
                    Text(
                        text = if (comment.repliedAuthor.isNotBlank()) {
                            "@${comment.repliedAuthor}：${comment.repliedContent}"
                        } else {
                            comment.repliedContent
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (onOpenFloor != null && comment.replyCount > 0) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = "${comment.replyCount} 条回复 ›",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable { onOpenFloor() }
                        .padding(vertical = 2.dp, horizontal = 4.dp),
                )
            }
        }
    }
}

private val COMMENT_DATE_FORMATTER: DateTimeFormatter =
    DateTimeFormatter.ofPattern("yyyy-MM-dd", Locale.US)

private fun formatCount(count: Long): String = when {
    count >= 100_000_000L -> String.format(Locale.US, "%.1f亿", count / 100_000_000.0)
    count >= 10_000L -> String.format(Locale.US, "%.1f万", count / 10_000.0)
    else -> count.toString()
}

private fun formatTimestamp(ms: Long): String {
    if (ms <= 0L) return ""
    return runCatching {
        Instant.ofEpochMilli(ms).atZone(ZoneId.systemDefault()).format(COMMENT_DATE_FORMATTER)
    }.getOrDefault("")
}
