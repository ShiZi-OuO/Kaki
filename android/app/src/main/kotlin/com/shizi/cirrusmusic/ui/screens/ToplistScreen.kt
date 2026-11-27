package com.shizi.cirrusmusic.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing

@Composable
fun ToplistScreen(
    uiState: CirrusUiState,
    listState: LazyListState,
    onBack: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val screenW = androidx.compose.ui.platform.LocalConfiguration.current.screenWidthDp
    val gridCols = when {
        screenW >= 900 -> 3
        screenW >= 600 -> 4
        else -> 2
    }
    val allCharts = uiState.toplistPlaylists
    val officialCharts = allCharts.take(4)
    val moreCharts = allCharts.drop(4)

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
            ) {
                FilledTonalIconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "返回")
                }
                Spacer(Modifier.width(12.dp))
                Text("排行榜", style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            }
        }

        if (allCharts.isEmpty()) {
            item {
                Box(modifier = Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                    if (uiState.isDiscoverLoading) {
                        CircularProgressIndicator()
                    } else {
                        Text("暂无榜单数据", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        } else {
            item {
                Text(
                    text = "官方榜",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.seamFade(),
                )
            }

            items(officialCharts, key = { "official_${it.id}" }) { chart ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .seamDissolve()
                        .clip(MaterialTheme.shapes.large)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            uiState.openedPlaylist = chart
                        },
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        CirrusArtwork(
                            coverUrl = chart.coverUrl,
                            fallbackPrimary = chart.coverPrimary,
                            fallbackSecondary = chart.coverSecondary,
                            cornerRadius = 14.dp,
                            sizeParam = 260,
                            modifier = Modifier.size(68.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chart.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = chart.subtitle.ifBlank { "${chart.trackCount} 首" },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        Icon(
                            Icons.Rounded.ChevronRight,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }

            if (moreCharts.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "全球与精选榜",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.seamFade(),
                    )
                }

                items(moreCharts.chunked(gridCols), key = { row -> row.joinToString("_") { it.id } }) { rowCharts ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(CirrusSpacing.md),
                    ) {
                        rowCharts.forEach { chart ->
                            Card(
                                modifier = Modifier
                                    .weight(1f)
                                    .seamDissolve(),
                                shape = MaterialTheme.shapes.medium,
                                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow),
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.openedPlaylist = chart
                                },
                            ) {
                                Column(modifier = Modifier.padding(10.dp)) {
                                    CirrusArtwork(
                                        coverUrl = chart.coverUrl,
                                        fallbackPrimary = chart.coverPrimary,
                                        fallbackSecondary = chart.coverSecondary,
                                        cornerRadius = 12.dp,
                                        sizeParam = 320,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .aspectRatio(1f),
                                    )
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        text = chart.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = chart.subtitle,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        repeat(gridCols - rowCharts.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
    }
}
