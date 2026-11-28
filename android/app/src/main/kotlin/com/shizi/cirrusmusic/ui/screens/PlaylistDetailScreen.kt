package com.shizi.cirrusmusic.ui.screens

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.seam.SeamTop
import com.shizi.cirrusmusic.ui.seam.expressivePageSeamBackground
import com.shizi.cirrusmusic.ui.seam.seamDissolve
import com.shizi.cirrusmusic.ui.seam.seamDissolveViewport
import com.shizi.cirrusmusic.ui.seam.seamFade
import com.shizi.cirrusmusic.ui.seam.seamRemainingPx
import com.shizi.cirrusmusic.ui.seam.seamScrolledPx
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.DemoPlaylist
import com.shizi.cirrusmusic.ui.state.RepeatPlayMode
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun PlaylistDetailScreen(
    playlist: DemoPlaylist,
    uiState: CirrusUiState,
    listState: LazyListState = rememberLazyListState(),
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    onBack: () -> Unit,
    onDeletePlaylist: ((DemoPlaylist) -> Unit)? = null,
) {
    val haptic = LocalHapticFeedback.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val pageBg = MaterialTheme.colorScheme.background
    val heroTint = playlist.coverPrimary.copy(alpha = 0.22f)
    val currentTrackId = uiState.currentTrack?.id
    var showDeleteConfirm by remember(playlist.id) { mutableStateOf(false) }

    with(sharedTransitionScope) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "playlist_card_${playlist.id}"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                )
                .background(
                    Brush.verticalGradient(
                        0f to heroTint,
                        0.42f to pageBg,
                        1f to pageBg,
                    ),
                ),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .seamDissolveViewport(
                        top = SeamTop.Chrome,
                        topInset = statusTop,
                        background = expressivePageSeamBackground(),
                        remainingPx = { listState.seamRemainingPx() },
                    ) { listState.seamScrolledPx() },
                contentPadding = PaddingValues(
                    start = CirrusSpacing.lg,
                    end = CirrusSpacing.lg,
                    top = statusTop + CirrusSpacing.md,
                    bottom = 172.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
            ) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().seamFade(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        FilledTonalIconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBack()
                            },
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                        }
                        val ctx = androidx.compose.ui.platform.LocalContext.current
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f),
                            ) {
                                Text(
                                    text = "${playlist.tag} · ${playlist.trackCount} 首",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                )
                            }
                            FilledTonalIconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    com.shizi.cirrusmusic.ui.components.ShareHelper.sharePlaylist(ctx, playlist)
                                },
                            ) {
                                Icon(Icons.Rounded.Share, contentDescription = "分享歌单", modifier = Modifier.size(18.dp))
                            }
                            if (playlist.tag == "自建歌单" && onDeletePlaylist != null) {
                                FilledTonalIconButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        showDeleteConfirm = true
                                    },
                                ) {
                                    Icon(
                                        Icons.Rounded.DeleteOutline,
                                        contentDescription = "删除歌单",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                // Shared-element Hero Card
                item {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(CirrusSpacing.lg),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CirrusArtwork(
                            coverUrl = playlist.coverUrl,
                            fallbackPrimary = playlist.coverPrimary,
                            fallbackSecondary = playlist.coverSecondary,
                            cornerRadius = 24.dp,
                            sizeParam = 500,
                            modifier = Modifier
                                .size(136.dp)
                                .aspectRatio(1f)
                                .sharedElement(
                                    state = rememberSharedContentState(key = "playlist_cover_${playlist.id}"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                )
                                .seamDissolve(),
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = playlist.title,
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "playlist_title_${playlist.id}"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    )
                                    .seamFade(),
                            )
                            Text(
                                text = playlist.subtitle,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.seamFade(),
                            )
                        }
                    }
                }

                val tracks = uiState.openedPlaylistTracks

                // M3E Action Row
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().seamDissolve(),
                        horizontalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
                    ) {
                        Button(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.playTracks(tracks, 0)
                                }
                            },
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.weight(1.3f).height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("播放全部", style = MaterialTheme.typography.labelLarge)
                        }
                        FilledTonalButton(
                            onClick = {
                                if (tracks.isNotEmpty()) {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.repeatMode = RepeatPlayMode.Shuffle
                                    uiState.playTracks(tracks, (tracks.indices).random())
                                }
                            },
                            enabled = tracks.isNotEmpty(),
                            modifier = Modifier.weight(1f).height(48.dp),
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Icon(Icons.Rounded.Shuffle, contentDescription = null)
                            Spacer(Modifier.width(6.dp))
                            Text("随机播放", style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }

                item {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 4.dp).seamFade(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text(
                            text = if (uiState.isPlaylistLoading) "正在加载歌单曲目..." else "歌曲列表 (${tracks.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        if (uiState.isPlaylistLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                        }
                    }
                }

                itemsIndexed(
                    items = tracks,
                    key = { idx, t -> "${playlist.id}_${t.id}_$idx" },
                    contentType = { _, _ -> "track_row" },
                ) { idx, track ->
                    TrackRowCard(
                        track = track,
                        isCurrent = currentTrackId == track.id,
                        onClick = { uiState.playTracks(tracks, idx) },
                        onLongClick = { uiState.actionMenuTrack = track },
                    )
                }
            }
        }
    }

    if (showDeleteConfirm && onDeletePlaylist != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("删除歌单") },
            text = { Text("确定要删除自建歌单「${playlist.title}」吗？此操作将同步删除网易云端歌单且不可撤销。") },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeletePlaylist(playlist)
                    },
                ) { Text("确认删除") }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) { Text("取消") }
            },
        )
    }
}
