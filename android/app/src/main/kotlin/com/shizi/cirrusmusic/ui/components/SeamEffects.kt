package com.shizi.cirrusmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sin

enum class SeamStyle(
    val label: String,
    val description: String,
) {
    Tide("潮线", "内容沉入两道柔和的波浪之下。"),
    Dots("网点", "内容化作错位半色调网点细腻溶解。"),
    Cookie("曲奇浪口", "内容随圆润的曲奇波浪柔和收束。"),
}

enum class SeamDissolveDirection {
    Down,
    Left,
    Right,
}

private const val TAU = (PI * 2.0).toFloat()

/**
 * Scroll-driven top + bottom Seam overlay ported from Yoin's SeamTide / SeamHalftone / SeamCookie.
 * Drawn directly above full-bleed scrolling LazyColumn content so items visibly sink under
 * two harmonic waves, dissolve through a staggered halftone lattice, or tuck behind scalloped cookie crests.
 */
fun Modifier.scrollSeamOverlay(
    style: SeamStyle,
    pageColor: Color,
    topInset: Dp,
    bottomInset: Dp,
    scrollPxProvider: () -> Float,
): Modifier = drawWithContent {
    drawContent()
    val scrolled = scrollPxProvider().coerceAtLeast(0f)
    val topReveal = (scrolled / 48.dp.toPx()).coerceIn(0f, 1f)
    val phase = scrolled / 180.dp.toPx()

    // Top seam (reveals as soon as user starts scrolling; rides smoothly below status bar)
    if (topReveal > 0.01f) {
        val topBand = topInset.toPx() + 26.dp.toPx() * topReveal
        when (style) {
            SeamStyle.Tide -> drawYoinTopTide(pageColor, topBand, phase, topReveal)
            SeamStyle.Dots -> drawYoinTopDots(pageColor, topInset.toPx() + 38.dp.toPx() * topReveal, topReveal)
            SeamStyle.Cookie -> drawYoinTopCookie(pageColor, topInset.toPx() + 28.dp.toPx() * topReveal, phase, topReveal)
        }
    }

    // Bottom seam (always softly masks scrolling content passing under the floating bottom chrome)
    val bottomBand = bottomInset.toPx() + 36.dp.toPx()
    when (style) {
        SeamStyle.Tide -> drawYoinBottomTide(pageColor, bottomBand, phase)
        SeamStyle.Dots -> drawYoinBottomDots(pageColor, bottomInset.toPx() + 44.dp.toPx())
        SeamStyle.Cookie -> drawYoinBottomCookie(pageColor, bottomInset.toPx() + 34.dp.toPx(), phase)
    }
}

/**
 * Dissolves the MiniPlayer pill using the chosen SeamStyle along the specified direction
 * (Down for phone stacked bar, Left/Right for tablet single-row swappable floating dock).
 */
fun Modifier.seamDissolveOverlay(
    style: SeamStyle,
    progress: Float,
    pageColor: Color,
    phase: Float = 0f,
    direction: SeamDissolveDirection = SeamDissolveDirection.Down,
    transparentErase: Boolean = true,
): Modifier = drawWithContent {
    drawContent()
    val p = progress.coerceIn(0f, 1f)
    if (p <= 0.005f) return@drawWithContent
    val maskColor = if (transparentErase) Color.Black else pageColor
    val mode = if (transparentErase) BlendMode.DstOut else BlendMode.SrcOver
    if (direction == SeamDissolveDirection.Down) {
        when (style) {
            SeamStyle.Tide -> {
                val amp = 7.dp.toPx() * (1f - p * 0.45f)
                val frontY = size.height * (1f - p * 1.2f)
                val backY = frontY - 10.dp.toPx() * (1f - p * 0.5f)
                drawPath(buildHarmonicBottomWave(size.width, size.height, backY, amp * 1.15f, 160.dp.toPx(), 0.37f - phase * 0.7f), maskColor.copy(alpha = 0.48f), blendMode = mode)
                drawPath(buildHarmonicBottomWave(size.width, size.height, frontY, amp, 140.dp.toPx(), phase), maskColor, blendMode = mode)
            }
            SeamStyle.Dots -> {
                val pitch = 10.dp.toPx()
                val rowH = pitch * 0.866f
                val cols = (size.width / pitch).toInt() + 2
                val rows = (size.height / rowH).toInt() + 2
                val frontY = size.height * (1f - p * 1.45f)
                val band = size.height * 0.55f
                for (r in 0..rows) {
                    val y = r * rowH
                    val depth = ((y - frontY) / band).coerceIn(0f, 1f)
                    if (depth <= 0.01f) continue
                    val radius = pitch * 0.78f * depth.pow(0.72f)
                    val xShift = if (r % 2 == 1) pitch * 0.5f else 0f
                    for (c in -1..cols) {
                        drawCircle(color = maskColor, radius = radius, center = Offset(c * pitch + xShift, y), blendMode = mode)
                    }
                }
            }
            SeamStyle.Cookie -> {
                val amp = 10.dp.toPx() * (1f - p * 0.45f)
                val baseY = size.height * (1f - p * 1.22f)
                drawPath(buildCookieBottomWave(size.width, size.height, baseY - 6.dp.toPx(), amp * 0.85f, phase + 0.4f), maskColor.copy(alpha = 0.42f), blendMode = mode)
                drawPath(buildCookieBottomWave(size.width, size.height, baseY, amp, phase), maskColor, blendMode = mode)
            }
        }
    } else {
        val toLeft = direction == SeamDissolveDirection.Left
        when (style) {
            SeamStyle.Tide -> {
                val amp = 8.dp.toPx() * (1f - p * 0.65f)
                val reach = 1.28f
                val frontX = if (toLeft) size.width * (1f - p * reach) else size.width * (p * reach)
                val backShift = (if (toLeft) -11.dp.toPx() else 11.dp.toPx()) * (1f - p * 0.65f)
                drawPath(
                    buildHarmonicHorizontalWave(size.width, size.height, frontX + backShift, amp * 1.15f, 84.dp.toPx(), 0.37f - phase * 0.7f, toLeft),
                    maskColor.copy(alpha = 0.48f),
                    blendMode = mode,
                )
                drawPath(
                    buildHarmonicHorizontalWave(size.width, size.height, frontX, amp, 70.dp.toPx(), phase, toLeft),
                    maskColor,
                    blendMode = mode,
                )
            }
            SeamStyle.Dots -> {
                val pitch = 10.dp.toPx()
                val colW = pitch * 0.866f
                val cols = (size.width / colW).toInt() + 2
                val rows = (size.height / pitch).toInt() + 2
                val band = size.width * 0.52f
                val frontX = if (toLeft) size.width * (1f - p * 1.65f) else size.width * (p * 1.65f)
                for (c in -1..cols) {
                    val x = c * colW
                    val depth = if (toLeft) {
                        ((x - frontX) / band).coerceIn(0f, 1f)
                    } else {
                        ((frontX - x) / band).coerceIn(0f, 1f)
                    }
                    if (depth <= 0.01f) continue
                    val radius = pitch * 0.78f * depth.pow(0.72f)
                    val yShift = if (c % 2 == 1) pitch * 0.5f else 0f
                    for (r in -1..rows) {
                        drawCircle(color = maskColor, radius = radius, center = Offset(x, r * pitch + yShift), blendMode = mode)
                    }
                }
            }
            SeamStyle.Cookie -> {
                val amp = 10.dp.toPx() * (1f - p * 0.65f)
                val reach = 1.30f
                val baseX = if (toLeft) size.width * (1f - p * reach) else size.width * (p * reach)
                val backShift = (if (toLeft) -7.dp.toPx() else 7.dp.toPx()) * (1f - p * 0.65f)
                drawPath(
                    buildCookieHorizontalWave(size.width, size.height, baseX + backShift, amp * 0.85f, phase + 0.4f, toLeft),
                    maskColor.copy(alpha = 0.42f),
                    blendMode = mode,
                )
                drawPath(
                    buildCookieHorizontalWave(size.width, size.height, baseX, amp, phase, toLeft),
                    maskColor,
                    blendMode = mode,
                )
            }
        }
    }
}

private fun buildHarmonicHorizontalWave(
    width: Float,
    height: Float,
    frontX: Float,
    amp: Float,
    wavelength: Float,
    phase: Float,
    fillRight: Boolean,
): Path = Path().apply {
    val margin = 20f
    val edgeX = if (fillRight) width + margin else -margin
    moveTo(edgeX, -margin)
    var y = -margin
    while (y <= height + margin) {
        val x = frontX + amp * (
            sin(((y / wavelength) + phase) * TAU) +
                0.34f * sin(((y / (wavelength * 0.5f)) - phase * 1.7f + 0.3f) * TAU)
            )
        lineTo(x, y)
        y += 5f
    }
    lineTo(edgeX, height + margin)
    close()
}

private fun buildCookieHorizontalWave(
    width: Float,
    height: Float,
    baseX: Float,
    amp: Float,
    phase: Float,
    fillRight: Boolean,
): Path = Path().apply {
    val edgeX = if (fillRight) width + 10f else -10f
    moveTo(edgeX, 0f)
    val lobes = 5f
    var y = 0f
    while (y <= height) {
        val s = sin((y / height) * lobes * PI + phase * 1.5f).toFloat()
        val crown = abs(s).pow(0.55f)
        val x = if (fillRight) baseX - crown * amp else baseX + crown * amp
        lineTo(x, y)
        y += 4f
    }
    lineTo(edgeX, height)
    close()
}

private fun DrawScope.drawYoinTopTide(color: Color, base: Float, phase: Float, reveal: Float) {
    val amp = 5.5.dp.toPx() * reveal
    val backDrop = 10.dp.toPx() * reveal
    drawPath(
        buildHarmonicTopWave(size.width, base + backDrop, amp * 1.15f, 190.dp.toPx(), 0.37f - phase * 0.7f),
        color.copy(alpha = 0.48f),
    )
    drawPath(
        buildHarmonicTopWave(size.width, base, amp, 155.dp.toPx(), phase),
        color,
    )
}

private fun DrawScope.drawYoinBottomTide(color: Color, bandH: Float, phase: Float) {
    val amp = 5.5.dp.toPx()
    val frontY = size.height - bandH * 0.72f
    val backY = frontY - 11.dp.toPx()
    drawPath(
        buildHarmonicBottomWave(size.width, size.height, backY, amp * 1.15f, 190.dp.toPx(), 0.37f - phase * 0.7f),
        color.copy(alpha = 0.48f),
    )
    drawPath(
        buildHarmonicBottomWave(size.width, size.height, frontY, amp, 155.dp.toPx(), phase),
        color,
    )
}

private fun DrawScope.drawYoinTopDots(color: Color, bandH: Float, reveal: Float) {
    val pitch = 7.5.dp.toPx()
    val rowH = pitch * 0.866f
    val cols = (size.width / pitch).toInt() + 2
    val rows = (bandH / rowH).toInt() + 2
    for (r in 0..rows) {
        val y = r * rowH
        val t = (1f - (y / bandH)).coerceIn(0f, 1f) * reveal
        if (t <= 0.02f) continue
        val radius = pitch * 0.66f * t.pow(0.82f)
        val xShift = if (r % 2 == 1) pitch * 0.5f else 0f
        for (c in -1..cols) {
            drawCircle(color = color, radius = radius, center = Offset(c * pitch + xShift, y))
        }
    }
}

private fun DrawScope.drawYoinBottomDots(color: Color, bandH: Float) {
    val pitch = 7.5.dp.toPx()
    val rowH = pitch * 0.866f
    val cols = (size.width / pitch).toInt() + 2
    val rows = (bandH / rowH).toInt() + 2
    val startY = size.height - bandH
    for (r in 0..rows) {
        val y = startY + r * rowH
        val t = ((y - startY) / bandH).coerceIn(0f, 1f)
        if (t <= 0.02f) continue
        val radius = pitch * 0.68f * t.pow(0.8f)
        val xShift = if (r % 2 == 1) pitch * 0.5f else 0f
        for (c in -1..cols) {
            drawCircle(color = color, radius = radius, center = Offset(c * pitch + xShift, y))
        }
    }
}

private fun DrawScope.drawYoinTopCookie(color: Color, bandH: Float, phase: Float, reveal: Float) {
    val amp = 7.5.dp.toPx() * reveal
    drawPath(buildCookieTopWave(size.width, bandH + 5.dp.toPx() * reveal, amp * 0.85f, phase + 0.35f), color.copy(alpha = 0.42f))
    drawPath(buildCookieTopWave(size.width, bandH, amp, phase), color)
}

private fun DrawScope.drawYoinBottomCookie(color: Color, bandH: Float, phase: Float) {
    val amp = 7.5.dp.toPx()
    val baseY = size.height - bandH * 0.72f
    drawPath(buildCookieBottomWave(size.width, size.height, baseY - 6.dp.toPx(), amp * 0.85f, phase + 0.35f), color.copy(alpha = 0.42f))
    drawPath(buildCookieBottomWave(size.width, size.height, baseY, amp, phase), color)
}

/** Exact Yoin dual-harmonic top tide wave (`SeamTide.kt` lines 189-192). */
private fun buildHarmonicTopWave(width: Float, baseY: Float, amp: Float, wavelength: Float, phase: Float): Path =
    Path().apply {
        val margin = 20f
        moveTo(-margin, -margin)
        var x = -margin
        while (x <= width + margin) {
            val y = baseY + amp * (
                sin(((x / wavelength) + phase) * TAU) +
                    0.34f * sin(((x / (wavelength * 0.5f)) - phase * 1.7f + 0.3f) * TAU)
                )
            lineTo(x, y)
            x += 6f
        }
        lineTo(width + margin, -margin)
        close()
    }

private fun buildHarmonicBottomWave(width: Float, height: Float, baseY: Float, amp: Float, wavelength: Float, phase: Float): Path =
    Path().apply {
        val margin = 20f
        moveTo(-margin, height + margin)
        var x = -margin
        while (x <= width + margin) {
            val y = baseY + amp * (
                sin(((x / wavelength) + phase) * TAU) +
                    0.34f * sin(((x / (wavelength * 0.5f)) - phase * 1.7f + 0.3f) * TAU)
                )
            lineTo(x, y)
            x += 6f
        }
        lineTo(width + margin, height + margin)
        close()
    }

private fun buildCookieTopWave(width: Float, baseY: Float, amp: Float, phase: Float): Path =
    Path().apply {
        moveTo(0f, 0f)
        lineTo(0f, baseY)
        val lobes = 9f
        var x = 0f
        while (x <= width) {
            val s = sin((x / width) * lobes * PI + phase * 1.5f).toFloat()
            val crown = abs(s).pow(0.55f)
            lineTo(x, baseY + crown * amp)
            x += 4f
        }
        lineTo(width, 0f)
        close()
    }

private fun buildCookieBottomWave(width: Float, height: Float, baseY: Float, amp: Float, phase: Float): Path =
    Path().apply {
        moveTo(0f, height)
        lineTo(0f, baseY)
        val lobes = 9f
        var x = 0f
        while (x <= width) {
            val s = sin((x / width) * lobes * PI + phase * 1.5f).toFloat()
            val crown = abs(s).pow(0.55f)
            lineTo(x, baseY - crown * amp)
            x += 4f
        }
        lineTo(width, height)
        close()
    }

@Composable
fun SeamStylePickerCard(
    selected: SeamStyle,
    onSelect: (SeamStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "seamPickerWave")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 3600, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "seamPickerPhase",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            SeamStyle.entries.forEach { style ->
                val isSelected = style == selected
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    animationSpec = tween(220),
                    label = "seamBorder",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onSelect(style)
                        },
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val mappedStyle = when (style) {
                        SeamStyle.Tide -> com.shizi.cirrusmusic.ui.seam.SeamTopStyle.Tide
                        SeamStyle.Dots -> com.shizi.cirrusmusic.ui.seam.SeamTopStyle.Dots
                        SeamStyle.Cookie -> com.shizi.cirrusmusic.ui.seam.SeamTopStyle.Cookie
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(0.76f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(18.dp),
                            ),
                    ) {
                        com.shizi.cirrusmusic.ui.seam.ScrollEdgePreview(
                            style = mappedStyle,
                            playing = true,
                            modifier = Modifier.fillMaxSize(),
                        )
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
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            Text(
                text = buildAnnotatedString {
                    withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
                        append(selected.label)
                        append("  ")
                    }
                    withStyle(SpanStyle(color = MaterialTheme.colorScheme.onSurfaceVariant)) {
                        append(selected.description)
                    }
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            )
        }
    }
}
