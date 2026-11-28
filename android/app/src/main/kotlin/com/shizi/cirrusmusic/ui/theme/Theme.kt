package com.shizi.cirrusmusic.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext

enum class ThemeMode(val label: String) {
    System("跟随系统"),
    Light("浅色"),
    Dark("深色"),
}

enum class ColorSeedSource(val label: String) {
    Wallpaper("壁纸动态配色"),
    Cover("封面动态取色"),
    Custom("自定义主题色"),
}

@Immutable
data class CustomSeedPreset(
    val name: String,
    val color: Color,
)

val CirrusSeedPresets = listOf(
    CustomSeedPreset("海盐蓝", Color(0xFF3563A8)),
    CustomSeedPreset("云绯红", Color(0xFFC43B4B)),
    CustomSeedPreset("鼠尾草", Color(0xFF3D7A5A)),
    CustomSeedPreset("暮霭紫", Color(0xFF6B4FA2)),
    CustomSeedPreset("琥珀橙", Color(0xFFB8652B)),
)

/**
 * Generates a harmonious M3 tonal ColorScheme from an arbitrary seed color.
 */
fun seededColorScheme(seed: Color, dark: Boolean): ColorScheme {
    val neutralTint = lerp(Color(0xFF77777A), seed, 0.14f)
    val secondarySeed = lerp(seed, Color(0xFF5D6B82), 0.35f)
    val tertiarySeed = lerp(seed, Color(0xFF8C5A7C), 0.45f)

    return if (dark) {
        val primary = lerp(seed, Color.White, 0.48f)
        val primaryContainer = lerp(seed, Color.Black, 0.42f)
        val bg = lerp(Color(0xFF101114), neutralTint, 0.08f)
        val surface = lerp(Color(0xFF121318), neutralTint, 0.09f)
        val surfaceContainer = lerp(Color(0xFF1B1D24), neutralTint, 0.14f)
        val surfaceContainerHigh = lerp(Color(0xFF242731), neutralTint, 0.18f)
        val surfaceContainerHighest = lerp(Color(0xFF2E3240), neutralTint, 0.22f)
        darkColorScheme(
            primary = primary,
            onPrimary = lerp(seed, Color.Black, 0.72f),
            primaryContainer = primaryContainer,
            onPrimaryContainer = lerp(seed, Color.White, 0.82f),
            secondary = lerp(secondarySeed, Color.White, 0.46f),
            onSecondary = lerp(secondarySeed, Color.Black, 0.72f),
            secondaryContainer = lerp(secondarySeed, Color.Black, 0.48f),
            onSecondaryContainer = lerp(secondarySeed, Color.White, 0.80f),
            tertiary = lerp(tertiarySeed, Color.White, 0.50f),
            onTertiary = lerp(tertiarySeed, Color.Black, 0.72f),
            tertiaryContainer = lerp(tertiarySeed, Color.Black, 0.45f),
            onTertiaryContainer = lerp(tertiarySeed, Color.White, 0.82f),
            background = bg,
            onBackground = Color(0xFFE6E6EC),
            surface = surface,
            onSurface = Color(0xFFE6E6EC),
            surfaceVariant = surfaceContainerHigh,
            onSurfaceVariant = Color(0xFFC2C4CE),
            surfaceContainerLowest = Color(0xFF0C0D10),
            surfaceContainerLow = lerp(surface, surfaceContainer, 0.5f),
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
            outline = Color(0xFF8B8E9B),
            outlineVariant = Color(0xFF3E4250),
        )
    } else {
        val primary = lerp(seed, Color.Black, 0.10f)
        val primaryContainer = lerp(seed, Color.White, 0.78f)
        val bg = lerp(Color(0xFFFAF9FC), neutralTint, 0.04f)
        val surface = bg
        val surfaceContainer = lerp(Color(0xFFF1F0F6), neutralTint, 0.08f)
        val surfaceContainerHigh = lerp(Color(0xFFE9E8F0), neutralTint, 0.11f)
        val surfaceContainerHighest = lerp(Color(0xFFE1E0EA), neutralTint, 0.14f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = primaryContainer,
            onPrimaryContainer = lerp(seed, Color.Black, 0.62f),
            secondary = lerp(secondarySeed, Color.Black, 0.12f),
            onSecondary = Color.White,
            secondaryContainer = lerp(secondarySeed, Color.White, 0.80f),
            onSecondaryContainer = lerp(secondarySeed, Color.Black, 0.62f),
            tertiary = lerp(tertiarySeed, Color.Black, 0.10f),
            onTertiary = Color.White,
            tertiaryContainer = lerp(tertiarySeed, Color.White, 0.80f),
            onTertiaryContainer = lerp(tertiarySeed, Color.Black, 0.62f),
            background = bg,
            onBackground = Color(0xFF1A1B20),
            surface = surface,
            onSurface = Color(0xFF1A1B20),
            surfaceVariant = surfaceContainerHigh,
            onSurfaceVariant = Color(0xFF474954),
            surfaceContainerLowest = Color.White,
            surfaceContainerLow = lerp(surface, surfaceContainer, 0.5f),
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
            outline = Color(0xFF767884),
            outlineVariant = Color(0xFFC8C9D4),
        )
    }
}

@Composable
fun CirrusTheme(
    themeMode: ThemeMode,
    seedSource: ColorSeedSource,
    customSeed: Color,
    coverSeed: Color,
    content: @Composable () -> Unit,
) {
    val isDark = when (themeMode) {
        ThemeMode.System -> isSystemInDarkTheme()
        ThemeMode.Light -> false
        ThemeMode.Dark -> true
    }
    val context = LocalContext.current
    val rawScheme = remember(seedSource, coverSeed, customSeed, isDark, context) {
        when (seedSource) {
            ColorSeedSource.Wallpaper -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                    if (isDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                } else {
                    seededColorScheme(customSeed, isDark)
                }
            }
            ColorSeedSource.Cover -> seededColorScheme(coverSeed, isDark)
            ColorSeedSource.Custom -> seededColorScheme(customSeed, isDark)
        }
    }

    // Smoothly wash colors across the whole app on cover/theme switches (M3E liquid color wash)
    val spec = tween<Color>(durationMillis = 380)
    val animatedScheme = rawScheme.copy(
        primary = animateColorAsState(rawScheme.primary, spec, label = "cPrimary").value,
        onPrimary = animateColorAsState(rawScheme.onPrimary, spec, label = "cOnPrimary").value,
        primaryContainer = animateColorAsState(rawScheme.primaryContainer, spec, label = "cPrimaryCont").value,
        onPrimaryContainer = animateColorAsState(rawScheme.onPrimaryContainer, spec, label = "cOnPrimaryCont").value,
        secondaryContainer = animateColorAsState(rawScheme.secondaryContainer, spec, label = "cSecCont").value,
        onSecondaryContainer = animateColorAsState(rawScheme.onSecondaryContainer, spec, label = "cOnSecCont").value,
        tertiaryContainer = animateColorAsState(rawScheme.tertiaryContainer, spec, label = "cTerCont").value,
        onTertiaryContainer = animateColorAsState(rawScheme.onTertiaryContainer, spec, label = "cOnTerCont").value,
        background = animateColorAsState(rawScheme.background, spec, label = "cBg").value,
        onBackground = animateColorAsState(rawScheme.onBackground, spec, label = "cOnBg").value,
        surface = animateColorAsState(rawScheme.surface, spec, label = "cSurf").value,
        onSurface = animateColorAsState(rawScheme.onSurface, spec, label = "cOnSurf").value,
        surfaceContainer = animateColorAsState(rawScheme.surfaceContainer, spec, label = "cSurfCont").value,
        surfaceContainerLow = animateColorAsState(rawScheme.surfaceContainerLow, spec, label = "cSurfLow").value,
        surfaceContainerHigh = animateColorAsState(rawScheme.surfaceContainerHigh, spec, label = "cSurfHigh").value,
        surfaceContainerHighest = animateColorAsState(rawScheme.surfaceContainerHighest, spec, label = "cSurfHighest").value,
    )

    MaterialTheme(
        colorScheme = animatedScheme,
        typography = CirrusTypography,
        shapes = CirrusShapes,
        content = content,
    )
}
