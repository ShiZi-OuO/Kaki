package com.shizi.cirrusmusic.ui.player

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.AnimatedVisibilityScope
import androidx.compose.animation.ExperimentalSharedTransitionApi
import androidx.compose.animation.SharedTransitionScope
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.ui.components.CirrusArtwork
import com.shizi.cirrusmusic.ui.components.CoverPromotingLyricStage
import com.shizi.cirrusmusic.ui.components.preloadArtworks
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.theme.CirrusMotion
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlin.math.abs

/**
 * Reusable 3-layer Z-stacked swipeable album cover deck:
 * - Bottom layer: Next track revealed underneath when dragging LEFT
 * - Middle layer: Current track peeling left / receding in place + optional feathered bottom lyrics
 * - Top layer: Previous track sliding in from left over current card when dragging RIGHT
 */
@OptIn(ExperimentalSharedTransitionApi::class)
@Composable
fun SwipeableCoverDeck(
    uiState: CirrusUiState,
    sharedTransitionScope: SharedTransitionScope,
    animatedVisibilityScope: AnimatedVisibilityScope,
    cornerRadius: Dp = 28.dp,
    showBottomLyrics: Boolean = true,
    onCoverClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val track = uiState.currentTrack ?: return
    val context = LocalContext.current
    val haptic = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(uiState.currentIndex, uiState.queue.size) {
        val size = uiState.queue.size
        if (size <= 1) return@LaunchedEffect
        val idx = uiState.currentIndex
        val urls = listOf(-2, -1, 0, 1, 2).mapNotNull { offset ->
            val targetIdx = ((idx + offset) % size + size) % size
            uiState.queue.getOrNull(targetIdx)?.coverUrl?.takeIf { it.isNotBlank() }
        }.distinct()
        preloadArtworks(context, urls, sizeParam = 800)
    }

    var cardWidthPx by remember { mutableFloatStateOf(720f) }
    var dragX by remember { mutableFloatStateOf(0f) }
    var settleJob by remember { mutableStateOf<Job?>(null) }

    fun snapBack() {
        settleJob?.cancel()
        val start = dragX
        if (start == 0f) return
        settleJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = 0f,
                animationSpec = CirrusMotion.defaultSpatial(),
            ) { v, _ -> dragX = v }
        }
    }

    fun commitSwipe(direction: Int) {
        settleJob?.cancel()
        val start = dragX
        val target = if (direction < 0) -cardWidthPx * 1.12f else cardWidthPx * 1.05f
        settleJob = scope.launch {
            animate(
                initialValue = start,
                targetValue = target,
                animationSpec = tween(durationMillis = 190, easing = FastOutSlowInEasing),
            ) { v, _ -> dragX = v }
            if (direction < 0) uiState.nextTrack() else uiState.prevTrack()
            dragX = 0f
        }
    }

    BoxWithConstraints(
        modifier = modifier
            .pointerInput(uiState.queue.size) {
                detectHorizontalDragGestures(
                    onDragStart = { settleJob?.cancel() },
                    onDragCancel = { snapBack() },
                    onDragEnd = {
                        val threshold = (cardWidthPx * 0.24f).coerceAtLeast(110f)
                        val canSwitch = uiState.queue.size > 1
                        when {
                            canSwitch && dragX < -threshold -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                commitSwipe(-1)
                            }
                            canSwitch && dragX > threshold -> {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                commitSwipe(1)
                            }
                            else -> snapBack()
                        }
                    },
                ) { change, dragAmount ->
                    change.consume()
                    val maxDrag = cardWidthPx * 1.12f
                    dragX = (dragX + dragAmount).coerceIn(-maxDrag, maxDrag)
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        val density = LocalDensity.current
        val coverSize = minOf(maxWidth * 0.92f, maxHeight * 0.94f)
        val px = with(density) { coverSize.toPx() }.coerceAtLeast(280f)
        SideEffect { cardWidthPx = px }

        val queueSize = uiState.queue.size
        val prevTrack = if (queueSize > 1) uiState.queue[(uiState.currentIndex - 1 + queueSize) % queueSize] else null
        val nextTrack = if (queueSize > 1) uiState.queue[(uiState.currentIndex + 1) % queueSize] else null
        val swipeFraction = (dragX / (px * 0.85f).coerceAtLeast(220f)).coerceIn(-1f, 1f)

        // 1. BOTTOM LAYER: Next track revealed underneath when dragging LEFT
        if (nextTrack != null && dragX < -1f) {
            val reveal = (-dragX / (px * 0.95f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .graphicsLayer {
                        val s = 0.90f + 0.10f * reveal
                        scaleX = s
                        scaleY = s
                        alpha = 0.50f + 0.50f * reveal
                    }
                    .clip(RoundedCornerShape(cornerRadius)),
            ) {
                CirrusArtwork(
                    coverUrl = nextTrack.coverUrl,
                    fallbackPrimary = nextTrack.coverPrimary,
                    fallbackSecondary = nextTrack.coverSecondary,
                    cornerRadius = cornerRadius,
                    sizeParam = 800,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        // 2. MIDDLE LAYER: Current track cover with sharedElement morph + optional feathered bottom lyrics
        with(sharedTransitionScope) {
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .sharedElement(
                        state = rememberSharedContentState(key = "player_cover"),
                        animatedVisibilityScope = animatedVisibilityScope,
                        boundsTransform = { _, _ -> CirrusMotion.defaultSpatial() },
                    )
                    .graphicsLayer {
                        if (dragX < 0f) {
                            translationX = dragX
                            val f = (-dragX / px).coerceIn(0f, 1f)
                            val s = 1f - f * 0.05f
                            scaleX = s
                            scaleY = s
                            rotationZ = -f * 4.5f
                            alpha = (1f - f * 0.35f).coerceIn(0f, 1f)
                        } else if (dragX > 0f) {
                            val f = (dragX / px).coerceIn(0f, 1f)
                            val s = 1f - f * 0.08f
                            scaleX = s
                            scaleY = s
                            alpha = 1f - f * 0.30f
                        }
                    }
                    .clip(RoundedCornerShape(cornerRadius))
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCoverClick()
                    },
                contentAlignment = Alignment.BottomStart,
            ) {
                CirrusArtwork(
                    coverUrl = track.coverUrl,
                    fallbackPrimary = track.coverPrimary,
                    fallbackSecondary = track.coverSecondary,
                    cornerRadius = cornerRadius,
                    sizeParam = 800,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
                val swipeHint = when {
                    swipeFraction < -0.35f -> "松手切下一首 →"
                    swipeFraction > 0.35f -> "← 松手切上一首"
                    else -> null
                }
                AnimatedVisibility(
                    visible = swipeHint != null,
                    enter = fadeIn(tween(150)),
                    exit = fadeOut(tween(130)),
                ) {
                    Surface(
                        modifier = Modifier.padding(14.dp),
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
                val lyrics = uiState.currentLyrics
                val activeIdx = lyrics.indexOfLast { it.timeMs <= uiState.positionMs }.coerceAtLeast(0)
                AnimatedVisibility(
                    visible = showBottomLyrics && swipeHint == null && lyrics.isNotEmpty(),
                    enter = fadeIn(tween(260)) + slideInVertically(tween(260)) { it / 2 },
                    exit = fadeOut(tween(160)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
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
                            .padding(start = 16.dp, end = 16.dp, top = 30.dp, bottom = 14.dp),
                    ) {
                        val lyricTexts = remember(lyrics) { lyrics.map { it.fullText } }
                        CoverPromotingLyricStage(
                            trackKey = track.id,
                            lines = lyricTexts,
                            activeIndex = activeIdx,
                            style = uiState.coverLyricStyle,
                            speed = uiState.coverLyricSpeed,
                            textStyle = MaterialTheme.typography.titleSmall,
                            stageHeight = 44.dp,
                            lineStep = 21.dp,
                        )
                    }
                }
            }
        }

        // 3. TOP LAYER: Previous track sliding in from left over current card when dragging RIGHT
        if (prevTrack != null && dragX > 1f) {
            val reveal = (dragX / (px * 1.05f)).coerceIn(0f, 1f)
            Box(
                modifier = Modifier
                    .size(coverSize)
                    .graphicsLayer {
                        translationX = -px * 1.05f * (1f - reveal)
                        rotationZ = -3.5f * (1f - reveal)
                        val s = 0.95f + 0.05f * reveal
                        scaleX = s
                        scaleY = s
                        shadowElevation = 24f * (1f - abs(reveal - 0.5f) * 1.4f).coerceAtLeast(0f)
                        shape = RoundedCornerShape(cornerRadius)
                        clip = true
                    },
            ) {
                CirrusArtwork(
                    coverUrl = prevTrack.coverUrl,
                    fallbackPrimary = prevTrack.coverPrimary,
                    fallbackSecondary = prevTrack.coverSecondary,
                    cornerRadius = cornerRadius,
                    sizeParam = 800,
                    crossfadeMs = 0,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
    }
}
