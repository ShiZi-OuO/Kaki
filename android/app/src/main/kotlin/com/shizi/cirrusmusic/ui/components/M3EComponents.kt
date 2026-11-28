package com.shizi.cirrusmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import kotlin.math.PI
import kotlin.math.sin

/**
 * Material 3 Expressive connected segmented button group:
 * outer ends have large pill radii, inner gaps have tight radii, and the selected
 * segment morphs smoothly into a full pill with spring physics (inspired by YoinButtonGroup).
 */
@Composable
fun <T> M3EConnectedSegmentedBar(
    items: List<T>,
    selected: T,
    labelOf: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(3.dp),
    ) {
        items.forEachIndexed { idx, item ->
            val isSelected = item == selected
            val interactionSource = remember { MutableInteractionSource() }
            val pressed by interactionSource.collectIsPressedAsState()

            val startRadius by animateDpAsState(
                targetValue = when {
                    isSelected -> 24.dp
                    idx == 0 -> 20.dp
                    else -> 8.dp
                },
                animationSpec = CirrusMotion.fastSpatial(),
                label = "segStartR",
            )
            val endRadius by animateDpAsState(
                targetValue = when {
                    isSelected -> 24.dp
                    idx == items.lastIndex -> 20.dp
                    else -> 8.dp
                },
                animationSpec = CirrusMotion.fastSpatial(),
                label = "segEndR",
            )
            val scale by animateFloatAsState(
                targetValue = if (pressed) 0.95f else 1f,
                animationSpec = CirrusMotion.fastSpatial(),
                label = "segScale",
            )
            val bgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.primaryContainer
                } else {
                    MaterialTheme.colorScheme.surfaceContainerHigh
                },
                animationSpec = CirrusMotion.defaultEffects(),
                label = "segBg",
            )
            val fgColor by animateColorAsState(
                targetValue = if (isSelected) {
                    MaterialTheme.colorScheme.onPrimaryContainer
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                },
                animationSpec = CirrusMotion.defaultEffects(),
                label = "segFg",
            )
            val shape = RoundedCornerShape(
                topStart = startRadius,
                bottomStart = startRadius,
                topEnd = endRadius,
                bottomEnd = endRadius,
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(42.dp)
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                    }
                    .clip(shape)
                    .background(bgColor)
                    .clickable(interactionSource = interactionSource, indication = null) {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onSelect(item)
                    },
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = labelOf(item),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = fgColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

/**
 * M3 Expressive shape-morphing Play/Pause button:
 * - Playing: expressive rounded squircle (20dp)
 * - Paused: full circle (36dp)
 * - Pressed: compresses radius + spring scale + haptic tick
 */
@Composable
fun M3EMorphingPlayButton(
    isPlaying: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    containerColor: Color = MaterialTheme.colorScheme.primary,
    contentColor: Color = MaterialTheme.colorScheme.onPrimary,
) {
    val haptic = LocalHapticFeedback.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()

    val corner by animateDpAsState(
        targetValue = when {
            pressed -> 14.dp
            isPlaying -> 22.dp
            else -> size / 2
        },
        animationSpec = CirrusMotion.fastSpatial(),
        label = "playCorner",
    )
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.90f else 1f,
        animationSpec = CirrusMotion.fastSpatial(),
        label = "playScale",
    )

    Surface(
        modifier = modifier
            .size(size)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = RoundedCornerShape(corner),
        color = containerColor,
        contentColor = contentColor,
        onClick = {
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            onClick()
        },
        interactionSource = interactionSource,
    ) {
        Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize()) {
            Icon(
                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                contentDescription = if (isPlaying) "暂停" else "播放",
                modifier = Modifier.size(size * 0.5f),
            )
        }
    }
}

/**
 * M3 Expressive Wavy Scrubber (inspired by Yoin's WaveProgressBar):
 * - Animated travelling sine wave when playing
 * - Smoothly flattens to a straight bar when paused
 * - Interactive tap/drag scrubbing with tactile thumb pill
 */
@Composable
fun M3EWaveScrubber(
    progress: Float,
    isPlaying: Boolean,
    onSeek: (Float) -> Unit,
    activeColor: Color,
    trackColor: Color,
    modifier: Modifier = Modifier,
) {
    var widthPx by remember { mutableFloatStateOf(1f) }
    var isDragging by remember { mutableStateOf(false) }
    var dragFraction by remember { mutableFloatStateOf(progress) }

    val displayedProgress = if (isDragging) dragFraction else progress.coerceIn(0f, 1f)

    val amplitudeFactorState = animateFloatAsState(
        targetValue = if (isPlaying && !isDragging) 1f else 0f,
        animationSpec = tween(durationMillis = 420),
        label = "waveAmp",
    )
    val thumbHeightScaleState = animateFloatAsState(
        targetValue = if (isDragging) 1.35f else 1f,
        animationSpec = CirrusMotion.fastSpatial(),
        label = "thumbScale",
    )

    val phaseState = remember { mutableFloatStateOf(0f) }
    val waveRunning = isPlaying && !isDragging
    LaunchedEffect(waveRunning) {
        val twoPi = (2.0 * PI).toFloat()
        var lastNanos = -1L
        val settleBudgetNanos = if (waveRunning) Long.MAX_VALUE else 450_000_000L
        var elapsedSettleNanos = 0L
        while (waveRunning || elapsedSettleNanos < settleBudgetNanos) {
            withFrameNanos { now ->
                if (lastNanos >= 0L) {
                    val dtNanos = (now - lastNanos).coerceAtLeast(0L)
                    if (!waveRunning) elapsedSettleNanos += dtNanos
                    val dtSec = (dtNanos / 1e9f).coerceAtMost(0.1f)
                    phaseState.floatValue = (phaseState.floatValue + dtSec * (twoPi / 1.5f)) % twoPi
                }
                lastNanos = now
            }
        }
    }

    val wavePath = remember { Path() }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(34.dp)
            .onSizeChanged { widthPx = it.width.toFloat().coerceAtLeast(1f) }
            .pointerInput(Unit) {
                detectTapGestures { offset ->
                    val f = (offset.x / widthPx).coerceIn(0f, 1f)
                    onSeek(f)
                }
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { offset ->
                        isDragging = true
                        dragFraction = (offset.x / widthPx).coerceIn(0f, 1f)
                        onSeek(dragFraction)
                    },
                    onDragEnd = { isDragging = false },
                    onDragCancel = { isDragging = false },
                    onHorizontalDrag = { change, _ ->
                        change.consume()
                        dragFraction = (change.position.x / widthPx).coerceIn(0f, 1f)
                        onSeek(dragFraction)
                    },
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(26.dp)
                .padding(horizontal = 4.dp),
        ) {
            val cy = size.height / 2f
            val strokePx = 4.dp.toPx()
            val ampFactor = amplitudeFactorState.value
            val maxAmp = 4.2.dp.toPx() * ampFactor
            val wavelength = 24.dp.toPx()
            val splitX = (size.width * displayedProgress).coerceIn(0f, size.width)
            val gap = 7.dp.toPx()

            // Inactive straight track on the right
            val rightStart = (splitX + gap).coerceAtMost(size.width)
            if (rightStart < size.width) {
                drawLine(
                    color = trackColor,
                    start = Offset(rightStart, cy),
                    end = Offset(size.width, cy),
                    strokeWidth = strokePx,
                    cap = StrokeCap.Round,
                )
            }

            // Active wavy track on the left
            val leftEnd = (splitX - gap).coerceAtLeast(0f)
            if (leftEnd > 0f) {
                if (maxAmp <= 0.02f) {
                    drawLine(
                        color = activeColor,
                        start = Offset(0f, cy),
                        end = Offset(leftEnd, cy),
                        strokeWidth = strokePx,
                        cap = StrokeCap.Round,
                    )
                } else {
                    val phase = phaseState.floatValue
                    wavePath.rewind()
                    val step = 3f
                    var x = 0f
                    var first = true
                    while (x <= leftEnd) {
                        // Taper smoothly near edges so stroke caps sit cleanly
                        val edgeFade = ((leftEnd - x) / (wavelength * 0.5f)).coerceIn(0f, 1f)
                        val y = cy + sin((x / wavelength) * 2.0 * PI - phase).toFloat() * maxAmp * edgeFade
                        if (first) {
                            wavePath.moveTo(x, y)
                            first = false
                        } else {
                            wavePath.lineTo(x, y)
                        }
                        x += step
                    }
                    wavePath.lineTo(leftEnd, cy)
                    drawPath(
                        path = wavePath,
                        color = activeColor,
                        style = Stroke(width = strokePx, cap = StrokeCap.Round),
                    )
                }
            }

            // M3E vertical pill handle
            val handleHalfH = 8.5.dp.toPx() * thumbHeightScaleState.value
            drawLine(
                color = activeColor,
                start = Offset(splitX, cy - handleHalfH),
                end = Offset(splitX, cy + handleHalfH),
                strokeWidth = 4.5.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
