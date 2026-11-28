package com.shizi.cirrusmusic.ui.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.R
import com.shizi.cirrusmusic.data.netease.findActiveLyricIndex
import com.shizi.cirrusmusic.ui.components.M3EMorphingPlayButton
import com.shizi.cirrusmusic.ui.components.M3EWaveScrubber
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.PlayerVisualStyle
import com.shizi.cirrusmusic.ui.state.RepeatPlayMode
import com.shizi.cirrusmusic.ui.theme.CirrusMotion

/**
 * Persistent right-hand Now-Playing pane for tablet landscape with full M3E shared-element morph
 * into the 2-column landscape FullPlayerOverlay.
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun TabletNowPlayingPane(
    uiState: CirrusUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
) {
    val track = uiState.currentTrack
    val haptic = LocalHapticFeedback.current
    var showInlineLyrics by remember { mutableStateOf(false) }

    val isFluid = uiState.playerStyle == PlayerVisualStyle.Fluid && track != null
    val topBg by animateColorAsState(
        targetValue = if (isFluid) lerp(track.coverPrimary, Color.Black, 0.26f) else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(420),
        label = "tabletPaneTopBg",
    )
    val bottomBg by animateColorAsState(
        targetValue = if (isFluid) lerp(track.coverSecondary, Color.Black, 0.62f) else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(420),
        label = "tabletPaneBottomBg",
    )
    val contentColor = if (isFluid) Color(0xFFF6F7FB) else MaterialTheme.colorScheme.onSurface
    val subContentColor = if (isFluid) Color(0xCCDFE3EE) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (isFluid) Color.White else MaterialTheme.colorScheme.primary
    val accentContentColor = if (isFluid) lerp(track.coverPrimary, Color.Black, 0.55f) else MaterialTheme.colorScheme.onPrimary

    with(sharedTransitionScope) {
        Box(
            modifier = modifier
                .fillMaxHeight()
                .statusBarsPadding()
                .navigationBarsPadding()
                .padding(top = 12.dp, bottom = 12.dp, end = 16.dp, start = 4.dp)
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "player_container"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                )
                .clip(RoundedCornerShape(30.dp))
                .background(Brush.verticalGradient(listOf(topBg, bottomBg))),
        ) {
            if (track == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Icon(
                        Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary.copy(alpha = 0.5f),
                        modifier = Modifier.size(56.dp),
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = "选择一首歌曲开始播放",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 22.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.SpaceBetween,
                ) {
                    // Top action row
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = contentColor.copy(alpha = 0.12f),
                            onClick = { showInlineLyrics = !showInlineLyrics },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Lyrics, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(5.dp))
                                Text(if (showInlineLyrics) "封面" else "歌词", style = MaterialTheme.typography.labelMedium, color = contentColor)
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (!track.isLocal) {
                                IconButton(
                                    onClick = { uiState.isCommentsSheetOpen = true },
                                    modifier = Modifier.size(38.dp),
                                ) {
                                    Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = "评论", tint = contentColor, modifier = Modifier.size(20.dp))
                                }
                            }
                            IconButton(
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.isFullPlayerOpen = true
                                },
                                modifier = Modifier.size(38.dp),
                            ) {
                                Icon(Icons.Rounded.OpenInFull, contentDescription = "全屏播放器", tint = contentColor, modifier = Modifier.size(20.dp))
                            }
                        }
                    }

                    // Center stage: 3-layer Z-stack swipeable cover (or inline synced lyrics)
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!showInlineLyrics) {
                            SwipeableCoverDeck(
                                uiState = uiState,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                cornerRadius = 28.dp,
                                showBottomLyrics = true,
                                onCoverClick = { uiState.isFullPlayerOpen = true },
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            val lyrics = uiState.currentLyrics
                            val activeIdx by remember(lyrics) {
                                derivedStateOf { findActiveLyricIndex(lyrics, uiState.positionMs) }
                            }
                            val lyricListState = rememberLazyListState()
                            LaunchedEffect(activeIdx, lyrics.size) {
                                if (lyrics.isNotEmpty() && activeIdx in lyrics.indices) {
                                    lyricListState.animateScrollToItem((activeIdx - 2).coerceAtLeast(0))
                                }
                            }
                            if (lyrics.isEmpty()) {
                                Text("暂无歌词", color = subContentColor, style = MaterialTheme.typography.bodyMedium)
                            } else {
                                LazyColumn(
                                    state = lyricListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = PaddingValues(vertical = 24.dp),
                                    verticalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    itemsIndexed(
                                        items = lyrics,
                                        key = { idx, line -> "${idx}_${line.timeMs}" },
                                        contentType = { _, _ -> "lyric_line" },
                                    ) { idx, line ->
                                        val isActive = idx == activeIdx
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(10.dp))
                                                .clickable { uiState.seekToMs(line.timeMs) }
                                                .padding(vertical = 4.dp, horizontal = 6.dp),
                                        ) {
                                            Text(
                                                text = line.fullText,
                                                style = if (isActive) MaterialTheme.typography.titleMedium else MaterialTheme.typography.bodyMedium,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                                                color = if (isActive) contentColor else subContentColor.copy(alpha = 0.55f),
                                            )
                                            val tr = line.translation
                                            if (uiState.showLyricTranslation && !tr.isNullOrBlank()) {
                                                Text(
                                                    text = tr,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isActive) subContentColor else subContentColor.copy(alpha = 0.4f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom metadata + scrubber + transport controls (with sharedBounds for seamless morph!)
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "player_title"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    ),
                                )
                                Text(
                                    text = "${track.artist} · ${track.album}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = subContentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "player_artist"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    ),
                                )
                            }
                            if (!track.isLocal) {
                                val liked = uiState.isTrackLiked(track.id)
                                IconButton(onClick = { uiState.toggleLikeCurrent() }) {
                                    Icon(
                                        imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = if (liked) "取消喜欢" else "喜欢",
                                        tint = if (liked) Color(0xFFFF5A79) else contentColor,
                                    )
                                }
                            }
                        }

                        Spacer(Modifier.height(10.dp))
                        TabletPaneScrubberSection(
                            uiState = uiState,
                            fallbackDurationSec = track.durationSec,
                            accentColor = accentColor,
                            contentColor = contentColor,
                            subContentColor = subContentColor,
                        )

                        Spacer(Modifier.height(10.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(onClick = { uiState.cycleRepeatMode() }) {
                                if (uiState.repeatMode == RepeatPlayMode.Heartbeat) {
                                    Icon(
                                        painter = painterResource(R.drawable.ic_notif_heartbeat),
                                        contentDescription = uiState.repeatMode.label,
                                        tint = Color(0xFFFF5A79),
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    val icon = when (uiState.repeatMode) {
                                        RepeatPlayMode.Sequence -> Icons.Rounded.Repeat
                                        RepeatPlayMode.Shuffle -> Icons.Rounded.Shuffle
                                        RepeatPlayMode.RepeatOne -> Icons.Rounded.RepeatOne
                                        RepeatPlayMode.Heartbeat -> Icons.Rounded.Repeat
                                    }
                                    Icon(icon, contentDescription = uiState.repeatMode.label, tint = contentColor, modifier = Modifier.size(22.dp))
                                }
                            }
                            IconButton(onClick = { uiState.prevTrack() }) {
                                Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = contentColor, modifier = Modifier.size(32.dp))
                            }
                            M3EMorphingPlayButton(
                                isPlaying = uiState.isPlaying,
                                onClick = { uiState.togglePlayPause() },
                                size = 62.dp,
                                containerColor = accentColor,
                                contentColor = accentContentColor,
                                modifier = Modifier.sharedBounds(
                                    sharedContentState = rememberSharedContentState(key = "player_play_btn"),
                                    animatedVisibilityScope = animatedVisibilityScope,
                                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                ),
                            )
                            IconButton(onClick = { uiState.nextTrack() }) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = contentColor, modifier = Modifier.size(32.dp))
                            }
                            IconButton(onClick = { uiState.isQueueSheetOpen = true }) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = contentColor, modifier = Modifier.size(22.dp))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TabletPaneScrubberSection(
    uiState: CirrusUiState,
    fallbackDurationSec: Int,
    accentColor: Color,
    contentColor: Color,
    subContentColor: Color,
) {
    M3EWaveScrubber(
        progress = uiState.progress,
        isPlaying = uiState.isPlaying,
        onSeek = { uiState.seekToFraction(it) },
        activeColor = accentColor,
        trackColor = contentColor.copy(alpha = 0.22f),
    )
    val posSec by remember {
        derivedStateOf { (uiState.positionMs / 1000L).toInt() }
    }
    val durSec by remember(fallbackDurationSec) {
        derivedStateOf { ((uiState.durationMs.takeIf { it > 0L } ?: (fallbackDurationSec * 1000L)) / 1000L).toInt() }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(formatDurationSec(posSec), style = MaterialTheme.typography.labelSmall, color = subContentColor)
        Text(formatDurationSec(durSec), style = MaterialTheme.typography.labelSmall, color = subContentColor)
    }
}
