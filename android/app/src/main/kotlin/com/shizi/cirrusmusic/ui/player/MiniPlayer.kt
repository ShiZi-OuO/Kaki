package com.shizi.cirrusmusic.ui.player

import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.components.SeamDissolveDirection
import com.shizi.cirrusmusic.ui.components.preloadNeighborArtworks
import com.shizi.cirrusmusic.ui.components.seamDissolveOverlay
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import kotlin.math.PI
import kotlin.math.sin

@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun MiniPlayerBar(
    uiState: CirrusUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    modifier: Modifier = Modifier,
    dissolveDirection: SeamDissolveDirection = SeamDissolveDirection.Down,
    externalDissolveProgress: Float? = null,
    enableVerticalSwipeDown: Boolean = true,
) {
    val haptic = LocalHapticFeedback.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val track = uiState.currentTrack ?: return

    // Preload current + ±2 neighbor covers at full-player resolution even before expanding
    LaunchedEffect(uiState.currentIndex, uiState.queue.size) {
        preloadNeighborArtworks(context, uiState.queue, uiState.currentIndex, includeThumbnail = true)
    }
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val pillScaleState = animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = CirrusMotion.fastSpatial(),
        label = "miniScale",
    )
    val playBtnCorner by animateDpAsState(
        targetValue = if (uiState.isPlaying) 14.dp else 22.dp,
        animationSpec = CirrusMotion.fastSpatial(),
        label = "miniPlayCorner",
    )

    // Seam dissolve progress: 0f = visible, 1f = dissolved via chosen SeamStyle (Tide / Dots / Cookie)
    val internalDissolveProgress by animateFloatAsState(
        targetValue = if (uiState.isMiniPlayerHidden) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "miniDissolve",
    )
    val dissolveProgress = externalDissolveProgress ?: internalDissolveProgress
    // Collapse completely to 0.dp when hidden in stacked phone mode; horizontal tablet mode keeps 64.dp
    val containerHeight by animateDpAsState(
        targetValue = if (externalDissolveProgress == null && uiState.isMiniPlayerHidden && dissolveProgress > 0.85f) 0.dp else 64.dp,
        animationSpec = CirrusMotion.defaultSpatial(),
        label = "miniHeight",
    )

    val pushOffset = remember { Animatable(0f) }
    var shownTrack by remember { mutableStateOf(track) }
    LaunchedEffect(track.id) {
        if (shownTrack.id != track.id) {
            pushOffset.snapTo(0f)
            pushOffset.animateTo(-1f, tween(durationMillis = 85, easing = LinearEasing))
            shownTrack = track
            pushOffset.snapTo(1f)
            pushOffset.animateTo(0f, CirrusMotion.defaultSpatial())
        }
    }

    val waveAmpFactorState = animateFloatAsState(
        targetValue = if (uiState.isPlaying) 1f else 0f,
        animationSpec = tween(400),
        label = "pillWaveAmp",
    )
    val wavePhaseState = remember { mutableFloatStateOf(0f) }
    val isActivelyDissolving = dissolveProgress > 0.005f && dissolveProgress < 0.995f
    val keepWaveRunning = uiState.isPlaying || isActivelyDissolving
    LaunchedEffect(keepWaveRunning) {
        val twoPi = (2.0 * PI).toFloat()
        var lastNanos = -1L
        val settleBudgetNanos = if (keepWaveRunning) Long.MAX_VALUE else 450_000_000L
        var elapsedSettleNanos = 0L
        while (keepWaveRunning || elapsedSettleNanos < settleBudgetNanos) {
            withFrameNanos { now ->
                if (lastNanos >= 0L) {
                    val dtNanos = (now - lastNanos).coerceAtLeast(0L)
                    if (!keepWaveRunning) elapsedSettleNanos += dtNanos
                    val dtSec = (dtNanos / 1e9f).coerceAtMost(0.1f)
                    wavePhaseState.floatValue = (wavePhaseState.floatValue + dtSec * (twoPi / 2.2f)) % twoPi
                }
                lastNanos = now
            }
        }
    }

    val washPath = remember { Path() }
    val pageColor = MaterialTheme.colorScheme.background
    val washColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f)
    // Solid opaque primaryContainer prevents underlying list divider lines from bleeding through
    val containerColor = MaterialTheme.colorScheme.primaryContainer
    val contentColor = MaterialTheme.colorScheme.onPrimaryContainer

    if (containerHeight <= 1.dp) return

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(containerHeight),
        contentAlignment = Alignment.Center,
    ) {
        with(sharedTransitionScope) {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .sharedBounds(
                            sharedContentState = rememberSharedContentState(key = "player_container"),
                            animatedVisibilityScope = animatedVisibilityScope,
                            boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                            clipInOverlayDuringTransition = OverlayClip(RoundedCornerShape(30.dp)),
                        )
                        .graphicsLayer {
                            val scale = pillScaleState.value
                            compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen
                            scaleX = scale
                            scaleY = scale
                            translationY = if (dissolveDirection == SeamDissolveDirection.Down) dissolveProgress * 18f else 0f
                        }
                        .pointerInput(enableVerticalSwipeDown) {
                            detectVerticalDragGestures { _, dragAmount ->
                                when {
                                    dragAmount < -16f -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.isFullPlayerOpen = true
                                    }
                                    enableVerticalSwipeDown && dragAmount > 18f -> {
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                        uiState.isMiniPlayerHidden = true
                                    }
                                }
                            }
                        }
                        .clip(RoundedCornerShape(30.dp))
                        .seamDissolveOverlay(
                            style = uiState.seamStyle,
                            progressProvider = { dissolveProgress },
                            pageColor = pageColor,
                            phaseProvider = { wavePhaseState.floatValue },
                            direction = dissolveDirection,
                            transparentErase = true,
                        )
                        .clickable(
                            enabled = dissolveProgress < 0.5f && !uiState.isMiniPlayerHidden,
                            interactionSource = interactionSource,
                            indication = null,
                        ) {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            uiState.isFullPlayerOpen = true
                        },
                    shape = RoundedCornerShape(30.dp),
                    color = containerColor,
                    tonalElevation = 0.dp,
                    shadowElevation = if (dissolveProgress < 0.02f) 4.dp else 0.dp,
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .drawBehind {
                                val fillX = (size.width * uiState.progress.coerceIn(0f, 1f))
                                if (fillX > 1f) {
                                    val ampFactor = waveAmpFactorState.value
                                    val amp = 4.dp.toPx() * ampFactor
                                    val phase = if (ampFactor > 0.001f) wavePhaseState.floatValue else 0f
                                    washPath.rewind()
                                    washPath.moveTo(0f, 0f)
                                    washPath.lineTo(fillX, 0f)
                                    val steps = 16
                                    for (i in 0..steps) {
                                        val y = (size.height * i) / steps
                                        val dx = if (amp > 0.01f) {
                                            sin((y / size.height) * 2.0 * PI + phase).toFloat() * amp
                                        } else {
                                            0f
                                        }
                                        washPath.lineTo((fillX + dx).coerceIn(0f, size.width), y)
                                    }
                                    washPath.lineTo(0f, size.height)
                                    washPath.close()
                                    drawPath(path = washPath, color = washColor)
                                }
                            },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            CirrusArtwork(
                                coverUrl = shownTrack.coverUrl,
                                fallbackPrimary = shownTrack.coverPrimary,
                                fallbackSecondary = shownTrack.coverSecondary,
                                cornerRadius = 15.dp,
                                sizeParam = 180,
                                modifier = Modifier
                                    .size(46.dp)
                                    .sharedElement(
                                        state = rememberSharedContentState(key = "player_cover"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    )
                                    .graphicsLayer {
                                        translationX = pushOffset.value * 28f
                                        alpha = 1f - kotlin.math.abs(pushOffset.value) * 0.65f
                                    },
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .graphicsLayer {
                                        translationX = pushOffset.value * 36f
                                        alpha = 1f - kotlin.math.abs(pushOffset.value) * 0.7f
                                    },
                            ) {
                                Text(
                                    text = shownTrack.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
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
                                    text = "${shownTrack.artist} · ${shownTrack.qualityBadge}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = contentColor.copy(alpha = 0.78f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "player_artist"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    ),
                                )
                            }
                            Surface(
                                modifier = Modifier
                                    .size(40.dp)
                                    .sharedBounds(
                                        sharedContentState = rememberSharedContentState(key = "player_play_btn"),
                                        animatedVisibilityScope = animatedVisibilityScope,
                                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                                    ),
                                shape = RoundedCornerShape(playBtnCorner),
                                color = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    uiState.togglePlayPause()
                                },
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = if (uiState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                        contentDescription = if (uiState.isPlaying) "暂停" else "播放",
                                        modifier = Modifier.size(22.dp),
                                    )
                                }
                            }
                            IconButton(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uiState.nextTrack()
                            }) {
                                Icon(Icons.Rounded.SkipNext, contentDescription = "下一首", tint = contentColor)
                            }
                            IconButton(onClick = {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                uiState.isQueueSheetOpen = true
                            }) {
                                Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = "播放队列", tint = contentColor)
                            }
                        }
                    }
                }
            }
    }
}
