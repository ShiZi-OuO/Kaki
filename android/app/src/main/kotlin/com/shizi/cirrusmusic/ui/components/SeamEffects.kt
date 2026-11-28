package com.shizi.cirrusmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.InspectorInfo
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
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
 * Dissolves the MiniPlayer pill using the chosen SeamStyle along the specified direction
 * (Down for phone stacked bar, Left/Right for tablet single-row swappable floating dock).
 * Reads [progressProvider] and [phaseProvider] exclusively in the draw phase and reuses
 * pre-allocated [Path] instances to avoid per-frame recompositions and GC allocations.
 */
fun Modifier.seamDissolveOverlay(
    style: SeamStyle,
    progressProvider: () -> Float,
    pageColor: Color,
    phaseProvider: () -> Float = { 0f },
    direction: SeamDissolveDirection = SeamDissolveDirection.Down,
    transparentErase: Boolean = true,
): Modifier = this then SeamDissolveOverlayElement(
    style = style,
    progressProvider = progressProvider,
    pageColor = pageColor,
    phaseProvider = phaseProvider,
    direction = direction,
    transparentErase = transparentErase,
)

private data class SeamDissolveOverlayElement(
    val style: SeamStyle,
    val progressProvider: () -> Float,
    val pageColor: Color,
    val phaseProvider: () -> Float,
    val direction: SeamDissolveDirection,
    val transparentErase: Boolean,
) : ModifierNodeElement<SeamDissolveOverlayNode>() {
    override fun create() = SeamDissolveOverlayNode(
        style = style,
        progressProvider = progressProvider,
        pageColor = pageColor,
        phaseProvider = phaseProvider,
        direction = direction,
        transparentErase = transparentErase,
    )

    override fun update(node: SeamDissolveOverlayNode) {
        node.style = style
        node.progressProvider = progressProvider
        node.pageColor = pageColor
        node.phaseProvider = phaseProvider
        node.direction = direction
        node.transparentErase = transparentErase
    }

    override fun InspectorInfo.inspectableProperties() {
        name = "seamDissolveOverlay"
    }
}

private class SeamDissolveOverlayNode(
    var style: SeamStyle,
    var progressProvider: () -> Float,
    var pageColor: Color,
    var phaseProvider: () -> Float,
    var direction: SeamDissolveDirection,
    var transparentErase: Boolean,
) : Modifier.Node(), DrawModifierNode {
    private val backPath = Path()
    private val frontPath = Path()

    override fun ContentDrawScope.draw() {
        drawContent()
        val p = progressProvider().coerceIn(0f, 1f)
        if (p <= 0.005f) return
        val phase = phaseProvider()
        val maskColor = if (transparentErase) Color.Black else pageColor
        val mode = if (transparentErase) BlendMode.DstOut else BlendMode.SrcOver
        if (direction == SeamDissolveDirection.Down) {
            when (style) {
                SeamStyle.Tide -> {
                    val amp = 7.dp.toPx() * (1f - p * 0.45f)
                    val frontY = size.height * (1f - p * 1.2f)
                    val backY = frontY - 10.dp.toPx() * (1f - p * 0.5f)
                    fillHarmonicBottomWave(backPath, size.width, size.height, backY, amp * 1.15f, 160.dp.toPx(), 0.37f - phase * 0.7f)
                    fillHarmonicBottomWave(frontPath, size.width, size.height, frontY, amp, 140.dp.toPx(), phase)
                    drawPath(backPath, maskColor.copy(alpha = 0.48f), blendMode = mode)
                    drawPath(frontPath, maskColor, blendMode = mode)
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
                    fillCookieBottomWave(backPath, size.width, size.height, baseY - 6.dp.toPx(), amp * 0.85f, phase + 0.4f)
                    fillCookieBottomWave(frontPath, size.width, size.height, baseY, amp, phase)
                    drawPath(backPath, maskColor.copy(alpha = 0.42f), blendMode = mode)
                    drawPath(frontPath, maskColor, blendMode = mode)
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
                    fillHarmonicHorizontalWave(backPath, size.width, size.height, frontX + backShift, amp * 1.15f, 84.dp.toPx(), 0.37f - phase * 0.7f, toLeft)
                    fillHarmonicHorizontalWave(frontPath, size.width, size.height, frontX, amp, 70.dp.toPx(), phase, toLeft)
                    drawPath(backPath, maskColor.copy(alpha = 0.48f), blendMode = mode)
                    drawPath(frontPath, maskColor, blendMode = mode)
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
                    fillCookieHorizontalWave(backPath, size.width, size.height, baseX + backShift, amp * 0.85f, phase + 0.4f, toLeft)
                    fillCookieHorizontalWave(frontPath, size.width, size.height, baseX, amp, phase, toLeft)
                    drawPath(backPath, maskColor.copy(alpha = 0.42f), blendMode = mode)
                    drawPath(frontPath, maskColor, blendMode = mode)
                }
            }
        }
    }
}

private fun fillHarmonicHorizontalWave(
    outPath: Path,
    width: Float,
    height: Float,
    frontX: Float,
    amp: Float,
    wavelength: Float,
    phase: Float,
    fillRight: Boolean,
) = outPath.apply {
    rewind()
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

private fun fillCookieHorizontalWave(
    outPath: Path,
    width: Float,
    height: Float,
    baseX: Float,
    amp: Float,
    phase: Float,
    fillRight: Boolean,
) = outPath.apply {
    rewind()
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

private fun fillHarmonicBottomWave(outPath: Path, width: Float, height: Float, baseY: Float, amp: Float, wavelength: Float, phase: Float) =
    outPath.apply {
        rewind()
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

private fun fillCookieBottomWave(outPath: Path, width: Float, height: Float, baseY: Float, amp: Float, phase: Float) =
    outPath.apply {
        rewind()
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
