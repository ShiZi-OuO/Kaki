package com.shizi.cirrusmusic.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.data.repository.NeteaseRepository
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.seam.SeamTop
import com.shizi.cirrusmusic.ui.seam.expressivePageSeamBackground
import com.shizi.cirrusmusic.ui.seam.seamDissolve
import com.shizi.cirrusmusic.ui.seam.seamDissolveViewport
import com.shizi.cirrusmusic.ui.seam.seamFade
import com.shizi.cirrusmusic.ui.seam.seamRemainingPx
import com.shizi.cirrusmusic.ui.seam.seamScrolledPx
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun CloudDriveScreen(
    uiState: CirrusUiState,
    repository: NeteaseRepository,
    listState: LazyListState,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()

    fun refreshCloud() {
        if (uiState.accountProfile == null) return
        scope.launch {
            uiState.isCloudLoading = true
            val page = repository.loadCloudSongs(limit = 200, offset = 0)
            uiState.cloudTracks = page.tracks
            uiState.cloudTotalCount = page.totalCount
            uiState.cloudUsedBytes = page.usedBytes
            uiState.cloudMaxBytes = page.maxBytes
            uiState.isCloudLoading = false
        }
    }

    LaunchedEffect(uiState.accountProfile?.userId) {
        if (uiState.accountProfile != null && uiState.cloudTracks.isEmpty()) {
            refreshCloud()
        }
    }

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
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalIconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                    }
                    Spacer(Modifier.width(12.dp))
                    Text("音乐云盘", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                }
                if (uiState.accountProfile != null) {
                    IconButton(onClick = { refreshCloud() }) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "刷新云盘")
                    }
                }
            }
        }

        if (uiState.accountProfile == null) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Icon(Icons.Rounded.Cloud, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("登录网易云查看云盘", style = MaterialTheme.typography.titleMedium)
                        Text(
                            "登录后即可直接浏览并播放你上传到网易云音乐云盘的全部曲目。",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Button(onClick = { uiState.isQrLoginOpen = true }) {
                            Text("扫码登录")
                        }
                    }
                }
            }
        } else {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth().seamDissolve(),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    text = "${uiState.cloudTotalCount.coerceAtLeast(uiState.cloudTracks.size)} 首云盘曲目",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    fontWeight = FontWeight.Bold,
                                )
                                if (uiState.cloudMaxBytes > 0L) {
                                    Text(
                                        text = "已用 ${formatGb(uiState.cloudUsedBytes)} / ${formatGb(uiState.cloudMaxBytes)}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.8f),
                                    )
                                }
                            }
                            if (uiState.cloudTracks.isNotEmpty()) {
                                FilledTonalButton(
                                    onClick = {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.playTracks(uiState.cloudTracks, 0)
                                    },
                                ) {
                                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("播放全部")
                                }
                            }
                        }
                        if (uiState.cloudMaxBytes > 0L) {
                            val ratio = (uiState.cloudUsedBytes.toFloat() / uiState.cloudMaxBytes.toFloat()).coerceIn(0f, 1f)
                            LinearProgressIndicator(
                                progress = { ratio },
                                modifier = Modifier.fillMaxWidth().height(6.dp).clip(RoundedCornerShape(3.dp)),
                            )
                        }
                    }
                }
            }

            if (uiState.isCloudLoading && uiState.cloudTracks.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
            } else if (uiState.cloudTracks.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("你的音乐云盘里还没有歌曲", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            } else {
                itemsIndexed(
                    items = uiState.cloudTracks,
                    key = { idx, t -> "${t.id}_$idx" },
                    contentType = { _, _ -> "cloud_track" },
                ) { idx, track ->
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .seamDissolve()
                            .clip(MaterialTheme.shapes.medium)
                            .combinedClickable(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.playTracks(uiState.cloudTracks, idx)
                                },
                                onLongClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                                    uiState.actionMenuTrack = track
                                },
                            ),
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        ListItem(
                            headlineContent = {
                                Text(track.title, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            supportingContent = {
                                Text("${track.artist} · ${track.album}", maxLines = 1, overflow = TextOverflow.Ellipsis)
                            },
                            leadingContent = {
                                CirrusArtwork(
                                    coverUrl = track.coverUrl,
                                    fallbackPrimary = track.coverPrimary,
                                    fallbackSecondary = track.coverSecondary,
                                    cornerRadius = 10.dp,
                                    sizeParam = 140,
                                    modifier = Modifier.size(44.dp),
                                )
                            },
                            trailingContent = {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                ) {
                                    Text(
                                        text = track.qualityBadge,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                    )
                                }
                            },
                            colors = ListItemDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                        )
                    }
                }
            }
        }
    }
}

private fun formatGb(bytes: Long): String {
    val gb = bytes / (1024.0 * 1024.0 * 1024.0)
    return if (gb >= 1.0) {
        String.format(Locale.US, "%.2f GB", gb)
    } else {
        String.format(Locale.US, "%.1f MB", bytes / (1024.0 * 1024.0))
    }
}
