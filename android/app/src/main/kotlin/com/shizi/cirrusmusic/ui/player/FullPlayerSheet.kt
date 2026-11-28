package com.shizi.cirrusmusic.ui.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import kotlin.math.abs
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.animation.core.animate
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import kotlinx.coroutines.Job
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Slider
import androidx.compose.ui.platform.LocalContext
import com.shizi.cirrusmusic.data.netease.AudioQuality
import com.shizi.cirrusmusic.data.netease.findActiveLyricIndex
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.components.CoverPromotingLyricStage
import com.shizi.cirrusmusic.ui.components.preloadNeighborArtworks
import com.shizi.cirrusmusic.ui.components.M3EMorphingPlayButton
import com.shizi.cirrusmusic.ui.components.M3EWaveScrubber
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.PlayerVisualStyle
import com.shizi.cirrusmusic.ui.state.RepeatPlayMode
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import com.shizi.cirrusmusic.ui.theme.CirrusSpacing
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class, ExperimentalSharedTransitionApi::class, ExperimentalMaterial3Api::class)
@Composable
fun FullPlayerOverlay(
    uiState: CirrusUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
) {
    val track = uiState.currentTrack ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    var showLyrics by rememberSaveable { mutableStateOf(false) }
    var showQualitySheet by remember { mutableStateOf(false) }
    var showToolsSheet by remember { mutableStateOf(false) }

    // Preload covers for current track and ±2 neighboring tracks into Coil memory cache
    LaunchedEffect(uiState.currentIndex, uiState.queue.size) {
        if (uiState.queue.size > 1) {
            preloadNeighborArtworks(context, uiState.queue, uiState.currentIndex, includeThumbnail = true)
        }
    }

    var dragOffsetY by remember { mutableFloatStateOf(0f) }
    var settleYJob by remember { mutableStateOf<Job?>(null) }
    val dragProgress = (dragOffsetY / 420f).coerceIn(0f, 1f)

    var coverCardWidthPx by remember { mutableFloatStateOf(900f) }
    var coverDragX by remember { mutableFloatStateOf(0f) }
    var settleXJob by remember { mutableStateOf<Job?>(null) }
    val coverSwipeFraction = (coverDragX / (coverCardWidthPx * 0.85f).coerceAtLeast(240f)).coerceIn(-1f, 1f)

    fun animateDragYToZero() {
        settleYJob?.cancel()
        val start = dragOffsetY
        if (start == 0f) return
        settleYJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = CirrusMotion.defaultSpatial(),
            ) { value, _ -> dragOffsetY = value }
        }
    }

    fun animateCoverXToZero(from: Float = coverDragX) {
        settleXJob?.cancel()
        coverDragX = from
        settleXJob = scope.launch {
            animate(
                initialValue = from,
                targetValue = 0f,
                animationSpec = CirrusMotion.defaultSpatial(),
            ) { value, _ -> coverDragX = value }
        }
    }

    fun commitCoverSwipe(direction: Int) {
        settleXJob?.cancel()
        val start = coverDragX
        val target = if (direction < 0) -coverCardWidthPx * 1.12f else coverCardWidthPx * 1.05f
        settleXJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = tween(durationMillis = 190, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            ) { value, _ -> coverDragX = value }
            if (direction < 0) uiState.nextTrack() else uiState.prevTrack()
            coverDragX = 0f
        }
    }

    val isFluid = uiState.playerStyle == PlayerVisualStyle.Fluid
    val topBg by animateColorAsState(
        targetValue = if (isFluid) lerp(track.coverPrimary, Color.Black, 0.22f) else MaterialTheme.colorScheme.surface,
        animationSpec = tween(420),
        label = "playerTopBg",
    )
    val midBg by animateColorAsState(
        targetValue = if (isFluid) lerp(track.coverSecondary, Color.Black, 0.48f) else MaterialTheme.colorScheme.surfaceContainerLow,
        animationSpec = tween(420),
        label = "playerMidBg",
    )
    val bottomBg by animateColorAsState(
        targetValue = if (isFluid) lerp(track.coverPrimary, Color.Black, 0.72f) else MaterialTheme.colorScheme.surfaceContainer,
        animationSpec = tween(420),
        label = "playerBottomBg",
    )
    val contentColor = if (isFluid) Color(0xFFF6F7FB) else MaterialTheme.colorScheme.onSurface
    val subContentColor = if (isFluid) Color(0xCCDFE3EE) else MaterialTheme.colorScheme.onSurfaceVariant
    val accentColor = if (isFluid) Color(0xFFFFFFFF) else MaterialTheme.colorScheme.primary
    val accentContentColor = if (isFluid) lerp(track.coverPrimary, Color.Black, 0.55f) else MaterialTheme.colorScheme.onPrimary

    with(sharedTransitionScope) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .sharedBounds(
                    sharedContentState = rememberSharedContentState(key = "player_container"),
                    animatedVisibilityScope = animatedVisibilityScope,
                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                )
                .graphicsLayer {
                    val scale = 1f - dragProgress * 0.14f
                    scaleX = scale
                    scaleY = scale
                    translationY = dragOffsetY * 0.72f
                    alpha = 1f - dragProgress * 0.32f
                    shape = RoundedCornerShape((dragProgress * 36f).dp)
                    clip = dragProgress > 0.01f
                }
                .background(Brush.verticalGradient(listOf(topBg, midBg, bottomBg)))
                .pointerInput(showLyrics) {
                    val slop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val vTracker = VelocityTracker()
                        vTracker.addPosition(down.uptimeMillis, down.position)
                        var totalDx = 0f
                        var totalDy = 0f
                        // 0 = undecided, 1 = horizontal (switch track), 2 = vertical (dismiss player)
                        var axis = 0
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.isConsumed) break
                            val delta = change.positionChange()
                            if (delta.x == 0f && delta.y == 0f) continue
                            totalDx += delta.x
                            totalDy += delta.y
                            if (axis == 0) {
                                if (abs(totalDx) > slop || abs(totalDy) > slop) {
                                    // Require clearly steep downward swipe (dy > 1.45 * |dx|) to dismiss;
                                    // horizontal or diagonal swipes lock to track switching (when not in lyrics mode).
                                    axis = when {
                                        totalDy > 0f && totalDy > abs(totalDx) * 1.45f -> {
                                            settleYJob?.cancel()
                                            2
                                        }
                                        !showLyrics && abs(totalDx) >= abs(totalDy) * 0.7f -> {
                                            settleXJob?.cancel()
                                            1
                                        }
                                        else -> -1
                                    }
                                }
                            }
                            if (axis == 1) {
                                change.consume()
                                vTracker.addPosition(change.uptimeMillis, change.position)
                                val maxDrag = coverCardWidthPx * 1.12f
                                coverDragX = (coverDragX + delta.x).coerceIn(-maxDrag, maxDrag)
                            } else if (axis == 2) {
                                change.consume()
                                vTracker.addPosition(change.uptimeMillis, change.position)
                                dragOffsetY = (dragOffsetY + delta.y).coerceAtLeast(0f)
                            }
                        }
                        if (axis == 1) {
                            val vx = vTracker.calculateVelocity().x
                            val threshold = (coverCardWidthPx * 0.24f).coerceAtLeast(130f)
                            val canSwitch = uiState.queue.size > 1
                            when {
                                canSwitch && (coverDragX < -threshold || vx < -900f) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    commitCoverSwipe(-1)
                                }
                                canSwitch && (coverDragX > threshold || vx > 900f) -> {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    commitCoverSwipe(1)
                                }
                                else -> animateCoverXToZero()
                            }
                        } else if (axis == 2) {
                            val vy = vTracker.calculateVelocity().y
                            if (dragOffsetY > 155f || vy > 950f) {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                dragOffsetY = 0f
                                uiState.isFullPlayerOpen = false
                            } else {
                                animateDragYToZero()
                            }
                        }
                    }
                }
                .statusBarsPadding()
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = CirrusSpacing.xl, vertical = CirrusSpacing.sm),
                verticalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    FilledTonalIconButton(
                        onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            uiState.isFullPlayerOpen = false
                        },
                    ) {
                        Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "收起播放器")
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = contentColor.copy(alpha = 0.14f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                com.shizi.cirrusmusic.ui.components.ShareHelper.shareTrack(context, track)
                            },
                        ) {
                            Box(modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) {
                                Icon(Icons.Rounded.Share, contentDescription = "分享歌曲", tint = contentColor, modifier = Modifier.size(16.dp))
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = contentColor.copy(alpha = 0.14f),
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                val nextStyle = if (isFluid) PlayerVisualStyle.Material else PlayerVisualStyle.Fluid
                                uiState.playerStyle = nextStyle
                                com.shizi.cirrusmusic.player.PlaybackPreferences.setPlayerStyle(context, nextStyle)
                            },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Rounded.Palette, contentDescription = null, tint = contentColor, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text(if (isFluid) "流光" else "Material", style = MaterialTheme.typography.labelLarge, color = contentColor)
                            }
                        }
                    }
                }

                val cfg = androidx.compose.ui.platform.LocalConfiguration.current
                val isLandscapeTablet = uiState.tabletLayoutEnabled && cfg.screenWidthDp >= 640 && cfg.screenWidthDp > cfg.screenHeightDp

                if (isLandscapeTablet) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.spacedBy(44.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        // Left Pane: Cover + Track Info + Pills + Scrubber + Transport (with sharedElement morph!)
                        Column(
                            modifier = Modifier
                                .weight(0.45f)
                                .fillMaxHeight(),
                            verticalArrangement = Arrangement.SpaceBetween,
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            SwipeableCoverDeck(
                                uiState = uiState,
                                sharedTransitionScope = sharedTransitionScope,
                                animatedVisibilityScope = animatedVisibilityScope,
                                cornerRadius = 32.dp,
                                showBottomLyrics = false,
                                onCoverClick = { uiState.isFullPlayerOpen = false },
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .padding(vertical = 8.dp),
                            )
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.headlineSmall,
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
                                            style = MaterialTheme.typography.bodyMedium,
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
                                Spacer(Modifier.height(8.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    if (!track.isLocal) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = contentColor.copy(alpha = 0.14f),
                                            onClick = { showQualitySheet = true },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(uiState.selectedQuality.shortBadge, style = MaterialTheme.typography.labelMedium, color = contentColor)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = contentColor.copy(alpha = 0.14f),
                                            onClick = { uiState.isCommentsSheetOpen = true },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.Rounded.ChatBubbleOutline, contentDescription = null, tint = contentColor, modifier = Modifier.size(14.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("评论", style = MaterialTheme.typography.labelMedium, color = contentColor)
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = contentColor.copy(alpha = 0.14f),
                                        onClick = { showToolsSheet = true },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("音量/倍速/定时", style = MaterialTheme.typography.labelMedium, color = contentColor)
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                FullPlayerScrubberSection(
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
                                                painter = androidx.compose.ui.res.painterResource(com.shizi.cirrusmusic.R.drawable.ic_notif_heartbeat),
                                                contentDescription = uiState.repeatMode.label,
                                                tint = Color(0xFFFF5A79),
                                                modifier = Modifier.size(24.dp),
                                            )
                                        } else {
                                            val icon = when (uiState.repeatMode) {
                                                RepeatPlayMode.Sequence -> Icons.Rounded.Repeat
                                                RepeatPlayMode.Shuffle -> Icons.Rounded.Shuffle
                                                RepeatPlayMode.RepeatOne -> Icons.Rounded.RepeatOne
                                                RepeatPlayMode.Heartbeat -> Icons.Rounded.Repeat
                                            }
                                            Icon(icon, contentDescription = uiState.repeatMode.label, tint = contentColor)
                                        }
                                    }
                                    IconButton(onClick = { uiState.prevTrack() }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = contentColor, modifier = Modifier.size(34.dp))
                                    }
                                    M3EMorphingPlayButton(
                                        isPlaying = uiState.isPlaying,
                                        onClick = { uiState.togglePlayPause() },
                                        size = 68.dp,
                                        containerColor = accentColor,
                                        contentColor = accentContentColor,
                                        modifier = Modifier.sharedBounds(
                                            sharedContentState = rememberSharedContentState(key = "player_play_btn"),
                                            animatedVisibilityScope = animatedVisibilityScope,
                                            boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                        ),
                                    )
                                    IconButton(onClick = { uiState.nextTrack() }, modifier = Modifier.size(48.dp)) {
                                        Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = contentColor, modifier = Modifier.size(34.dp))
                                    }
                                    IconButton(onClick = { uiState.isQueueSheetOpen = true }) {
                                        Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = contentColor)
                                    }
                                }
                            }
                        }

                        // Right Pane: Always-visible Full Synced Lyrics
                        Column(
                            modifier = Modifier
                                .weight(0.55f)
                                .fillMaxHeight(),
                        ) {
                            val lyrics = uiState.currentLyrics
                            val activeLineIdx by remember(lyrics) {
                                derivedStateOf { findActiveLyricIndex(lyrics, uiState.positionMs) }
                            }
                            val lyricListState = rememberLazyListState()
                            LaunchedEffect(activeLineIdx, lyrics.size) {
                                if (lyrics.isNotEmpty() && activeLineIdx in lyrics.indices) {
                                    lyricListState.animateScrollToItem((activeLineIdx - 2).coerceAtLeast(0))
                                }
                            }
                            if (lyrics.isEmpty()) {
                                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                    Text("暂无歌词", style = MaterialTheme.typography.titleMedium, color = subContentColor)
                                }
                            } else {
                                LazyColumn(
                                    state = lyricListState,
                                    modifier = Modifier.fillMaxSize(),
                                    contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 80.dp),
                                    verticalArrangement = Arrangement.spacedBy(18.dp),
                                ) {
                                    itemsIndexed(
                                        items = lyrics,
                                        key = { idx, line -> "${idx}_${line.timeMs}" },
                                        contentType = { _, _ -> "lyric_line" },
                                    ) { idx, line ->
                                        val isActive = idx == activeLineIdx
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .clip(RoundedCornerShape(14.dp))
                                                .clickable { uiState.seekToMs(line.timeMs) }
                                                .padding(vertical = 6.dp, horizontal = 10.dp),
                                        ) {
                                            Text(
                                                text = line.fullText,
                                                style = if (isActive) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleMedium,
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                color = if (isActive) contentColor else subContentColor.copy(alpha = 0.45f),
                                            )
                                            val tr = line.translation
                                            if (uiState.showLyricTranslation && !tr.isNullOrBlank()) {
                                                Spacer(Modifier.height(4.dp))
                                                Text(
                                                    text = tr,
                                                    style = MaterialTheme.typography.bodyLarge,
                                                    color = if (isActive) subContentColor else subContentColor.copy(alpha = 0.35f),
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                } else {
                SharedTransitionLayout(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                ) {
                    val innerSharedScope = this
                    AnimatedContent(
                        targetState = showLyrics,
                        transitionSpec = {
                            (fadeIn(tween(260)) + slideInVertically(CirrusMotion.defaultSpatial()) { it / 8 })
                                .togetherWith(fadeOut(tween(180)) + slideOutVertically(CirrusMotion.fastSpatial()) { -it / 10 })
                        },
                        label = "coverToLyricsMorph",
                    ) { lyricsVisible ->
                        val innerAnimScope = this
                        if (!lyricsVisible) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.Center,
                            ) {
                                BoxWithConstraints(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .weight(1f),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val density = androidx.compose.ui.platform.LocalDensity.current
                                    val cardSize = minOf(maxWidth * 0.84f, maxHeight * 0.94f)
                                    val cardWidthPx = with(density) { cardSize.toPx() }.coerceAtLeast(300f)
                                    androidx.compose.runtime.SideEffect { coverCardWidthPx = cardWidthPx }
                                    val queueSize = uiState.queue.size
                                    val prevTrackItem = if (queueSize > 1) {
                                        uiState.queue[(uiState.currentIndex - 1 + queueSize) % queueSize]
                                    } else null
                                    val nextTrackItem = if (queueSize > 1) {
                                        uiState.queue[(uiState.currentIndex + 1) % queueSize]
                                    } else null

                                    // 1. BOTTOM LAYER: Next track preview sitting underneath current card (revealed when dragging LEFT)
                                    if (nextTrackItem != null && coverDragX < -1f) {
                                        val reveal = (-coverDragX / (cardWidthPx * 0.95f)).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .size(cardSize)
                                                .graphicsLayer {
                                                    val s = 0.90f + 0.10f * reveal
                                                    scaleX = s
                                                    scaleY = s
                                                    alpha = 0.50f + 0.50f * reveal
                                                }
                                                .clip(RoundedCornerShape(32.dp)),
                                        ) {
                                            CirrusArtwork(
                                                coverUrl = nextTrackItem.coverUrl,
                                                fallbackPrimary = nextTrackItem.coverPrimary,
                                                fallbackSecondary = nextTrackItem.coverSecondary,
                                                cornerRadius = 32.dp,
                                                sizeParam = 800,
                                                crossfadeMs = 0,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }

                                    // 2. MIDDLE LAYER: Current track cover (peels left when dragging left; gently recedes when prev slides in over top)
                                    Box(
                                        modifier = Modifier
                                            .size(cardSize)
                                            .sharedElement(
                                                state = rememberSharedContentState(key = "player_cover"),
                                                animatedVisibilityScope = animatedVisibilityScope,
                                                boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                            )
                                            .run {
                                                with(innerSharedScope) {
                                                    sharedElement(
                                                        state = rememberSharedContentState(key = "inner_cover"),
                                                        animatedVisibilityScope = innerAnimScope,
                                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                    )
                                                }
                                            }
                                            .graphicsLayer {
                                                if (coverDragX < 0f) {
                                                    // Peeling current card away to the left to reveal Next underneath
                                                    translationX = coverDragX
                                                    val f = (-coverDragX / cardWidthPx).coerceIn(0f, 1f)
                                                    val s = 1f - f * 0.05f
                                                    scaleX = s
                                                    scaleY = s
                                                    rotationZ = -f * 4.5f
                                                    alpha = (1f - f * 0.35f).coerceIn(0f, 1f)
                                                } else if (coverDragX > 0f) {
                                                    // Gently recede in place while Prev card slides in OVER top
                                                    val f = (coverDragX / cardWidthPx).coerceIn(0f, 1f)
                                                    val s = 1f - f * 0.08f
                                                    scaleX = s
                                                    scaleY = s
                                                    alpha = 1f - f * 0.30f
                                                }
                                            }
                                            .clip(RoundedCornerShape(32.dp))
                                            .clickable {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                showLyrics = true
                                            },
                                        contentAlignment = Alignment.BottomStart,
                                    ) {
                                        CirrusArtwork(
                                            coverUrl = track.coverUrl,
                                            fallbackPrimary = track.coverPrimary,
                                            fallbackSecondary = track.coverSecondary,
                                            cornerRadius = 32.dp,
                                            sizeParam = 800,
                                            crossfadeMs = 0,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                        val coverLyrics = uiState.currentLyrics
                                        val swipeHint = when {
                                            coverSwipeFraction < -0.35f -> "松手切下一首 →"
                                            coverSwipeFraction > 0.35f -> "← 松手切上一首"
                                            else -> null
                                        }
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = swipeHint != null,
                                            enter = fadeIn(tween(160)),
                                            exit = fadeOut(tween(140)),
                                        ) {
                                            Surface(
                                                modifier = Modifier.padding(16.dp),
                                                shape = RoundedCornerShape(14.dp),
                                                color = Color.Black.copy(alpha = 0.48f),
                                            ) {
                                                Text(
                                                    text = swipeHint.orEmpty(),
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                                                )
                                            }
                                        }
                                        androidx.compose.animation.AnimatedVisibility(
                                            visible = swipeHint == null && coverLyrics.isNotEmpty(),
                                            enter = fadeIn(tween(300)) + slideInVertically(tween(300)) { it / 2 },
                                            exit = fadeOut(tween(180)),
                                            modifier = Modifier.fillMaxWidth(),
                                        ) {
                                            val coverActiveIdx by remember(coverLyrics) {
                                                derivedStateOf { findActiveLyricIndex(coverLyrics, uiState.positionMs) }
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .background(
                                                        Brush.verticalGradient(
                                                            0f to Color.Transparent,
                                                            0.38f to Color.Black.copy(alpha = 0.45f),
                                                            1f to Color.Black.copy(alpha = 0.82f),
                                                        ),
                                                    )
                                                    .padding(start = 18.dp, end = 18.dp, top = 36.dp, bottom = 14.dp),
                                            ) {
                                                val lyricTexts = remember(coverLyrics) { coverLyrics.map { it.fullText } }
                                                CoverPromotingLyricStage(
                                                    trackKey = track.id,
                                                    lines = lyricTexts,
                                                    activeIndex = coverActiveIdx,
                                                    style = uiState.coverLyricStyle,
                                                    speed = uiState.coverLyricSpeed,
                                                    textStyle = MaterialTheme.typography.titleSmall,
                                                    stageHeight = 46.dp,
                                                    lineStep = 22.dp,
                                                )
                                            }
                                        }
                                    }

                                    // 3. TOP LAYER: Previous track preview sliding in OVER current card from left (when dragging RIGHT)
                                    // Stays strictly inside the cover Box so it NEVER blocks title/artist/controls below!
                                    if (prevTrackItem != null && coverDragX > 1f) {
                                        val reveal = (coverDragX / (cardWidthPx * 1.05f)).coerceIn(0f, 1f)
                                        Box(
                                            modifier = Modifier
                                                .size(cardSize)
                                                .graphicsLayer {
                                                    translationX = -cardWidthPx * 1.05f * (1f - reveal)
                                                    rotationZ = -3.5f * (1f - reveal)
                                                    val s = 0.95f + 0.05f * reveal
                                                    scaleX = s
                                                    scaleY = s
                                                    shadowElevation = 24f * (1f - abs(reveal - 0.5f) * 1.4f).coerceAtLeast(0f)
                                                    shape = RoundedCornerShape(32.dp)
                                                    clip = true
                                                },
                                        ) {
                                            CirrusArtwork(
                                                coverUrl = prevTrackItem.coverUrl,
                                                fallbackPrimary = prevTrackItem.coverPrimary,
                                                fallbackSecondary = prevTrackItem.coverSecondary,
                                                cornerRadius = 32.dp,
                                                sizeParam = 800,
                                                crossfadeMs = 0,
                                                modifier = Modifier.fillMaxSize(),
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.headlineSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .sharedBounds(
                                                    sharedContentState = rememberSharedContentState(key = "player_title"),
                                                    animatedVisibilityScope = animatedVisibilityScope,
                                                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                )
                                                .run {
                                                    with(innerSharedScope) {
                                                        sharedBounds(
                                                            sharedContentState = rememberSharedContentState(key = "inner_title"),
                                                            animatedVisibilityScope = innerAnimScope,
                                                            boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                        )
                                                    }
                                                },
                                        )
                                        Text(
                                            text = "${track.artist} · ${track.album}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = subContentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier
                                                .sharedBounds(
                                                    sharedContentState = rememberSharedContentState(key = "player_artist"),
                                                    animatedVisibilityScope = animatedVisibilityScope,
                                                    boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                )
                                                .run {
                                                    with(innerSharedScope) {
                                                        sharedBounds(
                                                            sharedContentState = rememberSharedContentState(key = "inner_artist"),
                                                            animatedVisibilityScope = innerAnimScope,
                                                            boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                        )
                                                    }
                                                },
                                        )
                                    }
                                    if (!track.isLocal) {
                                        val liked = uiState.isTrackLiked(track.id)
                                        IconButton(
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                uiState.toggleLikeCurrent()
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                                contentDescription = if (liked) "取消喜欢" else "喜欢",
                                                tint = if (liked) Color(0xFFFF5A79) else contentColor,
                                            )
                                        }
                                    }
                                }
                                Spacer(Modifier.height(6.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (track.isLocal) {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = contentColor.copy(alpha = 0.14f),
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("本地 · ${track.qualityBadge}", style = MaterialTheme.typography.labelMedium, color = contentColor)
                                            }
                                        }
                                    } else {
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = contentColor.copy(alpha = 0.14f),
                                            onClick = { showQualitySheet = true },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(Icons.Rounded.HighQuality, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text(uiState.selectedQuality.shortBadge, style = MaterialTheme.typography.labelMedium, color = contentColor)
                                            }
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(14.dp),
                                            color = contentColor.copy(alpha = 0.14f),
                                            onClick = {
                                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                uiState.isCommentsSheetOpen = true
                                            },
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                            ) {
                                                Icon(
                                                    Icons.Rounded.ChatBubbleOutline,
                                                    contentDescription = null,
                                                    tint = contentColor,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Spacer(Modifier.width(4.dp))
                                                Text("评论", style = MaterialTheme.typography.labelMedium, color = contentColor)
                                            }
                                        }
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = contentColor.copy(alpha = 0.14f),
                                        onClick = { showToolsSheet = true },
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Icon(Icons.Rounded.Tune, contentDescription = null, tint = contentColor, modifier = Modifier.size(15.dp))
                                            Spacer(Modifier.width(4.dp))
                                            val timerSuffix = when {
                                                uiState.sleepTimerMinutes > 0 -> " · ${uiState.sleepTimerMinutes}分"
                                                uiState.sleepTimerMinutes == -1 -> " · 播完停"
                                                else -> ""
                                            }
                                            Text("音量/倍速/定时$timerSuffix", style = MaterialTheme.typography.labelMedium, color = contentColor)
                                        }
                                    }
                                }
                                uiState.playbackError?.let { err ->
                                    Spacer(Modifier.height(6.dp))
                                    Text(
                                        text = err,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFFB4AB),
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        } else {
                            val lyrics = uiState.currentLyrics
                            val activeLineIdx by remember(lyrics) {
                                derivedStateOf { findActiveLyricIndex(lyrics, uiState.positionMs) }
                            }
                            val lyricListState = rememberLazyListState()
                            LaunchedEffect(activeLineIdx, lyrics.size) {
                                if (lyrics.isNotEmpty() && activeLineIdx in lyrics.indices) {
                                    lyricListState.animateScrollToItem((activeLineIdx - 2).coerceAtLeast(0))
                                }
                            }
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 10.dp)
                                        .clickable {
                                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                            showLyrics = false
                                        },
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    CirrusArtwork(
                                        coverUrl = track.coverUrl,
                                        fallbackPrimary = track.coverPrimary,
                                        fallbackSecondary = track.coverSecondary,
                                        cornerRadius = 14.dp,
                                        sizeParam = 180,
                                        modifier = Modifier
                                            .size(52.dp)
                                            .run {
                                                with(innerSharedScope) {
                                                    sharedElement(
                                                        state = rememberSharedContentState(key = "inner_cover"),
                                                        animatedVisibilityScope = innerAnimScope,
                                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                    )
                                                }
                                            },
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = track.title,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = contentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.run {
                                                with(innerSharedScope) {
                                                    sharedBounds(
                                                        sharedContentState = rememberSharedContentState(key = "inner_title"),
                                                        animatedVisibilityScope = innerAnimScope,
                                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                    )
                                                }
                                            },
                                        )
                                        Text(
                                            text = "${track.artist} · ${track.album}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = subContentColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.run {
                                                with(innerSharedScope) {
                                                    sharedBounds(
                                                        sharedContentState = rememberSharedContentState(key = "inner_artist"),
                                                        animatedVisibilityScope = innerAnimScope,
                                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                                    )
                                                }
                                            },
                                        )
                                    }
                                    Surface(
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (uiState.showLyricTranslation) accentColor else contentColor.copy(alpha = 0.14f),
                                        onClick = { uiState.showLyricTranslation = !uiState.showLyricTranslation },
                                    ) {
                                        Text(
                                            text = "译",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (uiState.showLyricTranslation) accentContentColor else contentColor,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        )
                                    }
                                }

                                if (lyrics.isEmpty()) {
                                    Box(
                                        modifier = Modifier.weight(1f).fillMaxWidth(),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("纯音乐或暂无歌词", style = MaterialTheme.typography.bodyLarge, color = subContentColor)
                                    }
                                } else {
                                    LazyColumn(
                                        state = lyricListState,
                                        modifier = Modifier
                                            .weight(1f)
                                            .fillMaxWidth()
                                            .padding(vertical = 6.dp),
                                        verticalArrangement = Arrangement.spacedBy(20.dp),
                                    ) {
                                        itemsIndexed(
                                            items = lyrics,
                                            key = { idx, line -> "${idx}_${line.timeMs}" },
                                        ) { idx, line ->
                                            val isActive = idx == activeLineIdx
                                            val wordColor by animateColorAsState(
                                                targetValue = if (isActive) contentColor else subContentColor.copy(alpha = 0.42f),
                                                animationSpec = tween(220),
                                                label = "wordColor",
                                            )
                                            Column(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(14.dp))
                                                    .clickable {
                                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                                        uiState.seekToMs(line.timeMs)
                                                    }
                                                    .padding(horizontal = 6.dp, vertical = 4.dp),
                                            ) {
                                                FlowRow {
                                                    line.words.forEach { word ->
                                                        Text(
                                                            text = word,
                                                            style = if (isActive) MaterialTheme.typography.headlineSmall else MaterialTheme.typography.titleLarge,
                                                            fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                                                            color = wordColor,
                                                        )
                                                    }
                                                }
                                                if (uiState.showLyricTranslation && !line.translation.isNullOrBlank()) {
                                                    Spacer(Modifier.height(4.dp))
                                                    Text(
                                                        text = line.translation,
                                                        style = MaterialTheme.typography.bodyMedium,
                                                        color = subContentColor.copy(alpha = if (isActive) 0.9f else 0.42f),
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                Column(modifier = Modifier.fillMaxWidth()) {
                    Spacer(Modifier.height(8.dp))
                    FullPlayerScrubberSection(
                        uiState = uiState,
                        fallbackDurationSec = track.durationSec,
                        accentColor = accentColor,
                        contentColor = contentColor,
                        subContentColor = subContentColor,
                    )

                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            uiState.cycleRepeatMode()
                        }) {
                            if (uiState.repeatMode == RepeatPlayMode.Heartbeat) {
                                Icon(
                                    painter = androidx.compose.ui.res.painterResource(com.shizi.cirrusmusic.R.drawable.ic_notif_heartbeat),
                                    contentDescription = uiState.repeatMode.label,
                                    tint = Color(0xFFFF5A79),
                                    modifier = Modifier.size(24.dp),
                                )
                            } else {
                                val icon = when (uiState.repeatMode) {
                                    RepeatPlayMode.Sequence -> Icons.Rounded.Repeat
                                    RepeatPlayMode.Shuffle -> Icons.Rounded.Shuffle
                                    RepeatPlayMode.RepeatOne -> Icons.Rounded.RepeatOne
                                    RepeatPlayMode.Heartbeat -> Icons.Rounded.Repeat
                                }
                                Icon(icon, contentDescription = uiState.repeatMode.label, tint = contentColor)
                            }
                        }
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uiState.prevTrack()
                            },
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "上一首", tint = contentColor, modifier = Modifier.size(36.dp))
                        }
                        M3EMorphingPlayButton(
                            isPlaying = uiState.isPlaying,
                            onClick = { uiState.togglePlayPause() },
                            size = 74.dp,
                            containerColor = accentColor,
                            contentColor = accentContentColor,
                            modifier = Modifier.sharedBounds(
                                sharedContentState = rememberSharedContentState(key = "player_play_btn"),
                                animatedVisibilityScope = animatedVisibilityScope,
                                boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                            ),
                        )
                        IconButton(
                            onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uiState.nextTrack()
                            },
                            modifier = Modifier.size(52.dp),
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = contentColor, modifier = Modifier.size(36.dp))
                        }
                        IconButton(onClick = {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            uiState.isQueueSheetOpen = true
                        }) {
                            Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = contentColor)
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
                }
            }
        }
    }

    if (showQualitySheet) {
        val qualitySheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showQualitySheet = false }, sheetState = qualitySheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text("切换音质", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                val curInfo = uiState.currentStreamInfo
                if (curInfo != null && (curInfo.bitrate > 0L || curInfo.sizeBytes > 0L)) {
                    val parts = buildList {
                        if (curInfo.type.isNotBlank()) add(curInfo.type.uppercase())
                        if (curInfo.bitrate > 0L) add("${curInfo.bitrate / 1000} kbps")
                        if (curInfo.sizeBytes > 0L) add(String.format("%.1f MB", curInfo.sizeBytes / 1_048_576.0))
                    }.joinToString(" · ")
                    Text(
                        text = "当前流：$parts${if (curInfo.isFreeTrial) "（试听片段）" else ""}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                Spacer(Modifier.height(6.dp))
                AudioQuality.entries.forEach { q ->
                    val selected = uiState.selectedQuality == q
                    ListItem(
                        modifier = Modifier
                            .clip(RoundedCornerShape(14.dp))
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uiState.changeQuality(q)
                                showQualitySheet = false
                            },
                        headlineContent = {
                            Text(
                                text = q.label,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        },
                        trailingContent = {
                            if (selected) {
                                Text("当前", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            }
                        },
                    )
                }
            }
        }
    }

    if (showToolsSheet) {
        val ctx = LocalContext.current
        val audioManager = remember(ctx) { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
        val maxVol = remember(audioManager) { audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1) }
        var volFraction by remember {
            mutableFloatStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / maxVol.toFloat())
        }
        val toolsSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(onDismissRequest = { showToolsSheet = false }, sheetState = toolsSheetState) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 22.dp)
                    .padding(bottom = 32.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("播放控制", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)

                // Media Volume Slider
                Column {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.AutoMirrored.Rounded.VolumeUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text("媒体音量 (${(volFraction * 100).toInt()}%)", style = MaterialTheme.typography.titleSmall)
                    }
                    Slider(
                        value = volFraction,
                        onValueChange = { f ->
                            volFraction = f
                            val target = (f * maxVol).toInt().coerceIn(0, maxVol)
                            audioManager.setStreamVolume(AudioManager.STREAM_MUSIC, target, 0)
                        },
                    )
                }

                // Playback Speed
                Column {
                    Text("播放倍速 (${uiState.playbackSpeed}x)", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f).forEach { spd ->
                            FilterChip(
                                selected = uiState.playbackSpeed == spd,
                                onClick = { uiState.changeSpeed(spd) },
                                label = { Text("${spd}x") },
                            )
                        }
                    }
                }

                // Sleep Timer
                Column {
                    Text("睡眠定时", style = MaterialTheme.typography.titleSmall)
                    Spacer(Modifier.height(6.dp))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(
                            0 to "关闭",
                            15 to "15 分钟",
                            30 to "30 分钟",
                            60 to "60 分钟",
                            -1 to "播完本首",
                        ).forEach { (mins, label) ->
                            FilterChip(
                                selected = uiState.sleepTimerMinutes == mins,
                                onClick = { uiState.setSleepTimer(mins) },
                                label = { Text(label) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun QueueBottomSheet(
    uiState: CirrusUiState,
    onDismiss: () -> Unit,
) {
    val queueSheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = queueSheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .fillMaxHeight(0.62f)
                .padding(bottom = 24.dp),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "播放队列 (${uiState.queue.size})",
                    style = MaterialTheme.typography.titleLarge,
                )
                TextButton(onClick = { uiState.cycleRepeatMode() }) {
                    Text(uiState.repeatMode.label)
                }
            }
            LazyColumn {
                itemsIndexed(
                    items = uiState.queue,
                    key = { idx, t -> "${t.id}_$idx" },
                    contentType = { _, _ -> "queue_row" },
                ) { idx, track ->
                    val current = idx == uiState.currentIndex
                    ListItem(
                        modifier = Modifier.clickable {
                            uiState.selectTrack(track)
                        },
                        headlineContent = {
                            Text(
                                text = track.title,
                                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                                fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                            )
                        },
                        supportingContent = { Text("${track.artist} · ${track.qualityBadge}") },
                        trailingContent = {
                            if (!current) {
                                IconButton(onClick = { uiState.removeFromQueue(idx) }) {
                                    Icon(Icons.Rounded.Close, contentDescription = "移出队列", modifier = Modifier.size(18.dp))
                                }
                            } else {
                                Icon(Icons.Rounded.DragHandle, contentDescription = "当前播放")
                            }
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun FullPlayerScrubberSection(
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

internal fun formatDurationSec(sec: Int): String {
    val safe = sec.coerceAtLeast(0)
    val m = safe / 60
    val s = safe % 60
    return if (s < 10) "$m:0$s" else "$m:$s"
}
