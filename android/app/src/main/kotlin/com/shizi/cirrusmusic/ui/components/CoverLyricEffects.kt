package com.shizi.cirrusmusic.ui.components

import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.content.edit
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

enum class CoverLyricStyle(
    val key: String,
    val label: String,
    val description: String,
) {
    FlyOut("fly", "专辑飞字", "新句字符从封面中心带轻微弧线与弹性飞出，下句上推无缝晋升为主行。"),
    TideWave("wave", "潮线浪涌", "新句字符随潮水波纹从左向右轻盈托起，下句上推无缝晋升为主行。"),
}

enum class CoverLyricSpeed(
    val key: String,
    val label: String,
    val multiplier: Float,
) {
    Fast("fast", "疾速", 0.68f),
    Standard("standard", "标准", 1.0f),
    Relaxed("relaxed", "舒缓", 1.38f),
}

object CoverLyricPreference {
    private const val PREFS = "cirrus_ui_prefs"
    private const val KEY_STYLE = "cover_lyric_style"
    private const val KEY_SPEED = "cover_lyric_speed"

    fun loadStyle(context: Context): CoverLyricStyle {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_STYLE, null)
        return CoverLyricStyle.entries.firstOrNull { it.key == raw } ?: CoverLyricStyle.FlyOut
    }

    fun loadSpeed(context: Context): CoverLyricSpeed {
        val raw = context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(KEY_SPEED, null)
        return CoverLyricSpeed.entries.firstOrNull { it.key == raw } ?: CoverLyricSpeed.Standard
    }

    fun saveStyle(context: Context, style: CoverLyricStyle) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(KEY_STYLE, style.key) }
    }

    fun saveSpeed(context: Context, speed: CoverLyricSpeed) {
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .edit { putString(KEY_SPEED, speed.key) }
    }
}

/**
 * Seamless 2-line promoting lyric stage for the cover bottom edge:
 * - Exiting line (activeIdx - 1): glides upward & fades out
 * - Active line (activeIdx): smoothly promotes from bottom preview slot -> top slot (scale 0.84 -> 1.0, alpha 0.66 -> 1.0) WITHOUT re-animating characters
 * - Incoming next line (activeIdx + 1): plays [CoverLyricStyle.FlyOut] or [CoverLyricStyle.TideWave] once upon mounting
 * - On track switch (new [trackKey]): both initial lines mount fresh and enter together.
 */
@Composable
fun CoverPromotingLyricStage(
    trackKey: Any,
    lines: List<String>,
    activeIndex: Int,
    style: CoverLyricStyle,
    speed: CoverLyricSpeed,
    textStyle: TextStyle,
    modifier: Modifier = Modifier,
    stageHeight: Dp = 46.dp,
    lineStep: Dp = 21.dp,
) {
    if (lines.isEmpty()) return
    val density = LocalDensity.current
    val stepPx = with(density) { lineStep.toPx() }
    val promoteDurationMs = (320 * speed.multiplier).toInt().coerceIn(180, 480)

    // Render 3 slots around activeIndex: exiting (-1), active (0), incoming preview (+1)
    val visibleIndices = remember(activeIndex, lines.size) {
        listOf(activeIndex - 1, activeIndex, activeIndex + 1).filter { it in lines.indices }
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(stageHeight),
    ) {
        visibleIndices.forEach { idx ->
            // Stable key per (trackKey, lineIndex, style, speed) so promoting from +1 -> 0 NEVER recreates the composable!
            key(trackKey, idx, style, speed) {
                val slot = idx - activeIndex // -1 = exiting, 0 = active top, +1 = incoming bottom
                val targetY = when {
                    slot < 0 -> -stepPx * 0.95f
                    slot == 0 -> 0f
                    else -> stepPx
                }
                val targetScale = if (slot == 0) 1f else 0.84f
                val targetAlpha = when {
                    slot < 0 -> 0f
                    slot == 0 -> 1f
                    else -> 0.68f
                }

                val animY by animateFloatAsState(
                    targetValue = targetY,
                    animationSpec = tween(durationMillis = promoteDurationMs),
                    label = "lyricPromoteY",
                )
                val animScale by animateFloatAsState(
                    targetValue = targetScale,
                    animationSpec = tween(durationMillis = promoteDurationMs),
                    label = "lyricPromoteScale",
                )
                val animAlpha by animateFloatAsState(
                    targetValue = targetAlpha,
                    animationSpec = tween(durationMillis = (promoteDurationMs * 0.85f).toInt()),
                    label = "lyricPromoteAlpha",
                )

                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            translationY = animY
                            scaleX = animScale
                            scaleY = animScale
                            alpha = animAlpha.coerceIn(0f, 1f)
                            transformOrigin = TransformOrigin(0f, 0.5f)
                        },
                ) {
                    CoverAnimatedLyricText(
                        text = lines[idx],
                        style = style,
                        speed = speed,
                        textStyle = textStyle,
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        isSubLine = slot > 0,
                    )
                }
            }
        }
    }
}

/**
 * Pure graphicsLayer per-character lyric entrance animation (runs ONCE on initial mount of this line).
 */
@Composable
fun CoverAnimatedLyricText(
    text: String,
    style: CoverLyricStyle,
    speed: CoverLyricSpeed,
    textStyle: TextStyle,
    color: Color,
    fontWeight: FontWeight = FontWeight.Bold,
    isSubLine: Boolean = false,
    modifier: Modifier = Modifier,
) {
    val clipped = remember(text) {
        if (text.length > 22) text.take(21) + "…" else text
    }
    val chars = remember(clipped) { clipped.toList() }
    val density = LocalDensity.current

    val mul = speed.multiplier
    val stepDelayMs = ((if (isSubLine) 10 else 14) * mul).toLong().coerceAtLeast(5L)
    val baseDelayMs = if (isSubLine) (40 * mul).toLong() else 0L
    val flyStiffness = when (speed) {
        CoverLyricSpeed.Fast -> 580f
        CoverLyricSpeed.Standard -> 380f
        CoverLyricSpeed.Relaxed -> 230f
    }
    val waveDurationMs = ((if (isSubLine) 220 else 270) * mul).toInt().coerceAtLeast(120)
    val alphaDurationMs = (160 * mul).toInt().coerceAtLeast(90)

    Row(modifier = modifier) {
        val mid = chars.size / 2f
        chars.forEachIndexed { idx, ch ->
            val progress = remember { Animatable(0f) }
            val alphaAnim = remember { Animatable(0f) }
            LaunchedEffect(Unit) {
                val totalDelay = baseDelayMs + idx * stepDelayMs
                if (totalDelay > 0L) delay(totalDelay)
                launch {
                    alphaAnim.animateTo(1f, tween(durationMillis = alphaDurationMs))
                }
                when (style) {
                    CoverLyricStyle.FlyOut -> {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = spring(
                                dampingRatio = 0.72f,
                                stiffness = flyStiffness,
                            ),
                        )
                    }
                    CoverLyricStyle.TideWave -> {
                        progress.animateTo(
                            targetValue = 1f,
                            animationSpec = tween(durationMillis = waveDurationMs),
                        )
                    }
                }
            }

            val fromX = with(density) { ((mid - idx) * 9.5f + ((idx % 3) - 1) * 6f).dp.toPx() }
            val fromY = with(density) {
                if (style == CoverLyricStyle.FlyOut) {
                    -(40f + (idx % 4) * 10f).dp.toPx()
                } else {
                    14.dp.toPx()
                }
            }
            val fromRot = if (style == CoverLyricStyle.FlyOut) {
                ((if (idx % 2 == 0) -1f else 1f) * (9f + (idx % 3) * 4f))
            } else {
                0f
            }

            Text(
                text = ch.toString(),
                style = textStyle,
                fontWeight = fontWeight,
                color = color,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.graphicsLayer {
                    val p = progress.value
                    val inv = 1f - p
                    alpha = alphaAnim.value.coerceIn(0f, 1f)
                    if (style == CoverLyricStyle.FlyOut) {
                        translationX = fromX * inv
                        translationY = fromY * inv
                        val s = 0.48f + 0.52f * p
                        scaleX = s
                        scaleY = s
                        rotationZ = fromRot * inv
                    } else {
                        val eased = 1f - inv * inv * inv
                        translationY = fromY * (1f - eased)
                        val s = 0.90f + 0.10f * eased
                        scaleX = s
                        scaleY = s
                    }
                },
            )
        }
    }
}

/**
 * Settings picker for Cover Lyric Entrance Style (2 live-animated preview cards with seamless promotion)
 * + 3-tier speed selector (疾速 / 标准 / 舒缓).
 */
@Composable
fun LyricEntrancePickerCard(
    selectedStyle: CoverLyricStyle,
    selectedSpeed: CoverLyricSpeed,
    onSelectStyle: (CoverLyricStyle) -> Unit,
    onSelectSpeed: (CoverLyricSpeed) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val previewLines = remember {
        listOf(
            "塞北胡琴南国木柯",
            "穿上夹袄棉花还新",
            "回鹘箭囊都说不错",
            "擦亮冷盔也很帅气",
            "江南烟雨画在扇面",
            "展开微凉满目清风",
        )
    }
    var step by remember { mutableIntStateOf(0) }
    var resetEpoch by remember { mutableIntStateOf(0) }
    LaunchedEffect(selectedSpeed, resetEpoch) {
        while (true) {
            delay((2100 * selectedSpeed.multiplier).toLong().coerceIn(1450L, 3100L))
            step = (step + 1) % previewLines.size
            if (step == 0) resetEpoch++
        }
    }

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            CoverLyricStyle.entries.forEach { style ->
                val isSelected = style == selectedStyle
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    animationSpec = tween(220),
                    label = "lyricStyleBorder",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelectStyle(style)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val coverGradient = if (style == CoverLyricStyle.FlyOut) {
                        Brush.linearGradient(listOf(Color(0xFF8E3824), Color(0xFF4A1911)))
                    } else {
                        Brush.linearGradient(listOf(Color(0xFF3A5F8A), Color(0xFF1D324D)))
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.08f)
                            .clip(RoundedCornerShape(20.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(20.dp),
                            )
                            .background(coverGradient),
                        contentAlignment = Alignment.BottomStart,
                    ) {
                        Box(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .size(54.dp)
                                .border(2.dp, Color.White.copy(alpha = 0.22f), CircleShape),
                            contentAlignment = Alignment.Center,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(16.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.26f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(
                                    Brush.verticalGradient(
                                        0f to Color.Transparent,
                                        0.35f to Color.Black.copy(alpha = 0.45f),
                                        1f to Color.Black.copy(alpha = 0.84f),
                                    ),
                                )
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                        ) {
                            CoverPromotingLyricStage(
                                trackKey = "preview_$resetEpoch",
                                lines = previewLines,
                                activeIndex = step,
                                style = style,
                                speed = selectedSpeed,
                                textStyle = MaterialTheme.typography.labelMedium,
                                stageHeight = 36.dp,
                                lineStep = 17.dp,
                            )
                        }
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                        append(selectedStyle.label)
                        append("  ")
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append(selectedStyle.description)
                    }
                },
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 14.dp, vertical = 11.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        Text("歌词入场节奏", style = MaterialTheme.typography.labelLarge)
        Spacer(Modifier.height(6.dp))
        M3EConnectedSegmentedBar(
            items = CoverLyricSpeed.entries,
            selected = selectedSpeed,
            labelOf = { it.label },
            onSelect = {
                onSelectSpeed(it)
                step = 0
                resetEpoch++
            },
        )
    }
}
