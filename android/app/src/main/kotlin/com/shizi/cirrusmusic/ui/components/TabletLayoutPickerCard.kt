package com.shizi.cirrusmusic.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.shizi.cirrusmusic.ui.state.TabletLayoutStyle
import kotlin.math.PI
import kotlin.math.sin

@Composable
fun TabletLayoutPickerCard(
    selected: TabletLayoutStyle,
    onSelect: (TabletLayoutStyle) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptic = LocalHapticFeedback.current
    val infinite = rememberInfiniteTransition(label = "tabletLayoutDemo")
    val phase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "tabletLayoutPhase",
    )

    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            TabletLayoutStyle.entries.forEach { style ->
                val isSelected = style == selected
                val borderColor by animateColorAsState(
                    targetValue = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    },
                    animationSpec = tween(220),
                    label = "tabletStyleBorder",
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
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1.42f)
                            .clip(RoundedCornerShape(18.dp))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = borderColor,
                                shape = RoundedCornerShape(18.dp),
                            ),
                    ) {
                        TabletLayoutMiniatureCanvas(
                            style = style,
                            phase = phase,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = style.label,
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                        color = if (isSelected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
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

@Composable
private fun TabletLayoutMiniatureCanvas(
    style: TabletLayoutStyle,
    phase: Float,
    modifier: Modifier = Modifier,
) {
    val bgColor = MaterialTheme.colorScheme.surface
    val railColor = MaterialTheme.colorScheme.surfaceContainerLow
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHigh
    val subtleCard = MaterialTheme.colorScheme.surfaceContainer
    val primary = MaterialTheme.colorScheme.primary
    val primaryContainer = MaterialTheme.colorScheme.primaryContainer
    val secondaryContainer = MaterialTheme.colorScheme.secondaryContainer
    val onSurface = MaterialTheme.colorScheme.onSurface
    val onPrimary = MaterialTheme.colorScheme.onPrimary

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        val pad = w * 0.045f
        val activeTab = ((phase * 4f).toInt()) % 4
        val scrollDrift = sin(phase * 2.0 * PI).toFloat() * h * 0.035f
        val eqPulse = 0.65f + 0.35f * sin(phase * 6.0 * PI).toFloat()
        val progress = (0.22f + phase * 0.62f).coerceIn(0.15f, 0.92f)

        // Tablet background
        drawRect(color = bgColor)

        when (style) {
            TabletLayoutStyle.ThreePane -> {
                val railW = w * 0.135f
                val playerW = w * 0.315f
                val gap = w * 0.028f

                // Left NavigationRail
                drawRect(color = railColor, topLeft = Offset.Zero, size = Size(railW, h))
                val itemStartY = h * 0.18f
                val itemStep = h * 0.165f
                for (i in 0 until 4) {
                    val cy = itemStartY + i * itemStep
                    val isAct = i == activeTab
                    if (isAct) {
                        drawRoundRect(
                            color = secondaryContainer,
                            topLeft = Offset(railW * 0.18f, cy - h * 0.045f),
                            size = Size(railW * 0.64f, h * 0.09f),
                            cornerRadius = CornerRadius(h * 0.045f),
                        )
                    }
                    drawCircle(
                        color = if (isAct) primary else onSurface.copy(alpha = 0.28f),
                        radius = railW * 0.15f,
                        center = Offset(railW * 0.5f, cy),
                    )
                }

                // Center Browse Pane
                val centerLeft = railW + gap
                val centerW = w - railW - playerW - gap * 3f
                clipRect(left = centerLeft, top = pad, right = centerLeft + centerW, bottom = h - pad) {
                    val y0 = pad + scrollDrift
                    // Hero banner
                    drawRoundRect(
                        color = primaryContainer.copy(alpha = 0.55f),
                        topLeft = Offset(centerLeft, y0),
                        size = Size(centerW * 0.58f, h * 0.22f),
                        cornerRadius = CornerRadius(w * 0.03f),
                    )
                    drawRoundRect(
                        color = subtleCard,
                        topLeft = Offset(centerLeft + centerW * 0.62f, y0),
                        size = Size(centerW * 0.38f, h * 0.10f),
                        cornerRadius = CornerRadius(w * 0.022f),
                    )
                    drawRoundRect(
                        color = subtleCard,
                        topLeft = Offset(centerLeft + centerW * 0.62f, y0 + h * 0.12f),
                        size = Size(centerW * 0.38f, h * 0.10f),
                        cornerRadius = CornerRadius(w * 0.022f),
                    )

                    // 3 square playlist cards
                    val sqY = y0 + h * 0.28f
                    val sqGap = centerW * 0.04f
                    val sqW = (centerW - sqGap * 2f) / 3f
                    for (i in 0 until 3) {
                        drawRoundRect(
                            color = if (i == 0) primary.copy(alpha = 0.28f) else cardColor,
                            topLeft = Offset(centerLeft + i * (sqW + sqGap), sqY),
                            size = Size(sqW, sqW * 0.92f),
                            cornerRadius = CornerRadius(w * 0.024f),
                        )
                    }

                    // Song rows
                    val rowY = sqY + sqW * 0.92f + h * 0.06f
                    for (r in 0 until 3) {
                        drawRoundRect(
                            color = subtleCard,
                            topLeft = Offset(centerLeft, rowY + r * h * 0.125f),
                            size = Size(centerW, h * 0.095f),
                            cornerRadius = CornerRadius(w * 0.022f),
                        )
                    }
                }

                // Right Docked Now-Playing Pane
                val paneLeft = w - playerW - gap
                val paneTop = pad
                val paneH = h - pad * 2f
                drawRoundRect(
                    color = cardColor,
                    topLeft = Offset(paneLeft, paneTop),
                    size = Size(playerW, paneH),
                    cornerRadius = CornerRadius(w * 0.042f),
                )

                // Cover art inside right pane
                val coverPad = playerW * 0.13f
                val coverSize = playerW - coverPad * 2f
                val coverTop = paneTop + paneH * 0.12f
                drawRoundRect(
                    brush = Brush.linearGradient(
                        colors = listOf(primary.copy(alpha = 0.85f), primaryContainer),
                        start = Offset(paneLeft + coverPad, coverTop),
                        end = Offset(paneLeft + coverPad + coverSize, coverTop + coverSize),
                    ),
                    topLeft = Offset(paneLeft + coverPad, coverTop),
                    size = Size(coverSize, coverSize),
                    cornerRadius = CornerRadius(w * 0.032f),
                )

                // Title line & progress bar
                val metaY = coverTop + coverSize + paneH * 0.07f
                drawRoundRect(
                    color = onSurface.copy(alpha = 0.72f),
                    topLeft = Offset(paneLeft + coverPad, metaY),
                    size = Size(coverSize * 0.65f, h * 0.026f),
                    cornerRadius = CornerRadius(h * 0.013f),
                )
                val barY = metaY + paneH * 0.09f
                drawRoundRect(
                    color = onSurface.copy(alpha = 0.14f),
                    topLeft = Offset(paneLeft + coverPad, barY),
                    size = Size(coverSize, h * 0.018f),
                    cornerRadius = CornerRadius(h * 0.009f),
                )
                drawRoundRect(
                    color = primary,
                    topLeft = Offset(paneLeft + coverPad, barY),
                    size = Size(coverSize * progress, h * 0.018f),
                    cornerRadius = CornerRadius(h * 0.009f),
                )

                // Play button circle with breathing pulse
                val playCy = paneTop + paneH * 0.86f
                drawCircle(
                    color = primary,
                    radius = playerW * 0.125f * (0.94f + 0.06f * eqPulse),
                    center = Offset(paneLeft + playerW * 0.5f, playCy),
                )
                drawCircle(
                    color = onPrimary,
                    radius = playerW * 0.04f,
                    center = Offset(paneLeft + playerW * 0.5f, playCy),
                )
            }

            TabletLayoutStyle.CompactFloating -> {
                val contentW = w - pad * 2f
                // Full-width browse area
                clipRect(left = pad, top = pad, right = w - pad, bottom = h - pad) {
                    val y0 = pad + scrollDrift
                    // Wider hero cards
                    drawRoundRect(
                        color = primaryContainer.copy(alpha = 0.55f),
                        topLeft = Offset(pad, y0),
                        size = Size(contentW * 0.52f, h * 0.21f),
                        cornerRadius = CornerRadius(w * 0.03f),
                    )
                    drawRoundRect(
                        color = subtleCard,
                        topLeft = Offset(pad + contentW * 0.55f, y0),
                        size = Size(contentW * 0.45f, h * 0.095f),
                        cornerRadius = CornerRadius(w * 0.022f),
                    )
                    drawRoundRect(
                        color = subtleCard,
                        topLeft = Offset(pad + contentW * 0.55f, y0 + h * 0.115f),
                        size = Size(contentW * 0.45f, h * 0.095f),
                        cornerRadius = CornerRadius(w * 0.022f),
                    )

                    // 4 wide square cards
                    val sqY = y0 + h * 0.26f
                    val sqGap = contentW * 0.03f
                    val sqW = (contentW - sqGap * 3f) / 4f
                    for (i in 0 until 4) {
                        drawRoundRect(
                            color = if (i == 0) primary.copy(alpha = 0.28f) else cardColor,
                            topLeft = Offset(pad + i * (sqW + sqGap), sqY),
                            size = Size(sqW, sqW * 0.85f),
                            cornerRadius = CornerRadius(w * 0.024f),
                        )
                    }

                    // 2-column song rows
                    val rowY = sqY + sqW * 0.85f + h * 0.055f
                    val colW = (contentW - sqGap) * 0.5f
                    for (r in 0 until 2) {
                        drawRoundRect(
                            color = subtleCard,
                            topLeft = Offset(pad, rowY + r * h * 0.115f),
                            size = Size(colW, h * 0.088f),
                            cornerRadius = CornerRadius(w * 0.022f),
                        )
                        drawRoundRect(
                            color = subtleCard,
                            topLeft = Offset(pad + colW + sqGap, rowY + r * h * 0.115f),
                            size = Size(colW, h * 0.088f),
                            cornerRadius = CornerRadius(w * 0.022f),
                        )
                    }
                }

                // Centered Single-Row Side-by-Side Floating Capsules (Nav + MiniPlayer)
                val dockTotalW = w * 0.74f
                val dockH = h * 0.155f
                val dockLeft = (w - dockTotalW) * 0.5f
                val dockTop = h - pad - dockH
                val capsuleGap = w * 0.024f
                val navW = (dockTotalW - capsuleGap) * 0.46f
                val playerCapsuleW = (dockTotalW - capsuleGap) * 0.54f

                // Left Nav Capsule
                drawRoundRect(
                    color = cardColor,
                    topLeft = Offset(dockLeft, dockTop),
                    size = Size(navW, dockH),
                    cornerRadius = CornerRadius(dockH * 0.5f),
                )
                val tabStep = navW / 4f
                for (i in 0 until 4) {
                    val cx = dockLeft + tabStep * (i + 0.5f)
                    val cy = dockTop + dockH * 0.5f
                    val isAct = i == activeTab
                    if (isAct) {
                        drawRoundRect(
                            color = secondaryContainer,
                            topLeft = Offset(dockLeft + tabStep * i + navW * 0.03f, dockTop + dockH * 0.16f),
                            size = Size(tabStep - navW * 0.06f, dockH * 0.68f),
                            cornerRadius = CornerRadius(dockH * 0.34f),
                        )
                    }
                    drawCircle(
                        color = if (isAct) primary else onSurface.copy(alpha = 0.30f),
                        radius = dockH * 0.17f,
                        center = Offset(cx, cy),
                    )
                }

                // Right MiniPlayer Capsule
                val mpLeft = dockLeft + navW + capsuleGap
                drawRoundRect(
                    color = primaryContainer,
                    topLeft = Offset(mpLeft, dockTop),
                    size = Size(playerCapsuleW, dockH),
                    cornerRadius = CornerRadius(dockH * 0.5f),
                )
                // Animated progress wash inside mini capsule
                clipRect(left = mpLeft, top = dockTop, right = mpLeft + playerCapsuleW * progress, bottom = dockTop + dockH) {
                    drawRoundRect(
                        color = primary.copy(alpha = 0.18f),
                        topLeft = Offset(mpLeft, dockTop),
                        size = Size(playerCapsuleW, dockH),
                        cornerRadius = CornerRadius(dockH * 0.5f),
                    )
                }
                // Mini cover dot
                val miniCoverSize = dockH * 0.66f
                drawRoundRect(
                    brush = Brush.linearGradient(listOf(primary, primary.copy(alpha = 0.55f))),
                    topLeft = Offset(mpLeft + dockH * 0.17f, dockTop + dockH * 0.17f),
                    size = Size(miniCoverSize, miniCoverSize),
                    cornerRadius = CornerRadius(dockH * 0.26f),
                )
                // Mini title lines
                val textLeft = mpLeft + dockH * 0.96f
                drawRoundRect(
                    color = onSurface.copy(alpha = 0.72f),
                    topLeft = Offset(textLeft, dockTop + dockH * 0.32f),
                    size = Size(playerCapsuleW * 0.34f, dockH * 0.14f),
                    cornerRadius = CornerRadius(dockH * 0.07f),
                )
                drawRoundRect(
                    color = onSurface.copy(alpha = 0.35f),
                    topLeft = Offset(textLeft, dockTop + dockH * 0.56f),
                    size = Size(playerCapsuleW * 0.22f, dockH * 0.11f),
                    cornerRadius = CornerRadius(dockH * 0.055f),
                )
                // Mini play button
                drawCircle(
                    color = primary,
                    radius = dockH * 0.28f * (0.94f + 0.06f * eqPulse),
                    center = Offset(mpLeft + playerCapsuleW - dockH * 0.48f, dockTop + dockH * 0.5f),
                )
            }
        }
    }
}
