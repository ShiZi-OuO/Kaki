package com.shizi.cirrusmusic.ui.seam

import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf

/**
 * Minimal compatibility shim for porting Yoin's Apache-2.0 Seam dissolve shaders
 * (`SeamDissolve`, `SeamTide`, `SeamHalftone`, `SeamCookie`, `SeamBarField`, `SeamTopStyle`).
 */
enum class MotionProfile {
    Full,
    AdaptiveReduced,
}

val LocalMotionProfile = staticCompositionLocalOf { MotionProfile.Full }

enum class YoinMotionRole {
    Expressive,
    Standard,
}

object YoinMotion {
    // From Yoin's Motion.kt (Apache-2.0): critically damped settle ω = √stiffness (~0.5s)
    const val SeamFlowSettleStiffness: Float = 160f
    const val SeamSettleAtRest: Boolean = true
    const val SeamDisorderSpeed: Float = 200f

    @Composable
    fun <T> defaultEffectsSpec(role: YoinMotionRole = YoinMotionRole.Standard): FiniteAnimationSpec<T> =
        tween(durationMillis = if (role == YoinMotionRole.Expressive) 260 else 200)
}

@Composable
internal fun expressivePageSeamBackground(): SeamBackground {
    val bg = androidx.compose.material3.MaterialTheme.colorScheme.background
    return SeamBackground(listOf(bg, bg))
}
