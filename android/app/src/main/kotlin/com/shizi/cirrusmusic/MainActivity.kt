package com.shizi.cirrusmusic

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.core.view.WindowInsetsControllerCompat
import com.shizi.cirrusmusic.ui.navigation.CirrusApp
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.PlayerVisualStyle
import com.shizi.cirrusmusic.ui.theme.CirrusTheme
import com.shizi.cirrusmusic.ui.theme.ThemeMode

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        setContent {
            val uiState = remember {
                val ctx = this@MainActivity
                com.shizi.cirrusmusic.ui.seam.SeamTopPreference.ensureLoaded(ctx)
                CirrusUiState().apply {
                    themeMode = com.shizi.cirrusmusic.player.PlaybackPreferences.getThemeMode(ctx)
                    seedSource = com.shizi.cirrusmusic.player.PlaybackPreferences.getSeedSource(ctx)
                    customSeedIndex = com.shizi.cirrusmusic.player.PlaybackPreferences.getCustomSeedIndex(ctx)
                    playerStyle = com.shizi.cirrusmusic.player.PlaybackPreferences.getPlayerStyle(ctx)
                    tabletLayoutEnabled = com.shizi.cirrusmusic.player.PlaybackPreferences.isTabletLayoutEnabled(ctx)
                    tabletLayoutStyle = com.shizi.cirrusmusic.player.PlaybackPreferences.getTabletLayoutStyle(ctx)
                    compactDockPlayerSide = com.shizi.cirrusmusic.player.PlaybackPreferences.getCompactDockPlayerSide(ctx)
                    seamStyle = when (com.shizi.cirrusmusic.ui.seam.SeamTopPreference.style) {
                        com.shizi.cirrusmusic.ui.seam.SeamTopStyle.Tide -> com.shizi.cirrusmusic.ui.components.SeamStyle.Tide
                        com.shizi.cirrusmusic.ui.seam.SeamTopStyle.Dots -> com.shizi.cirrusmusic.ui.components.SeamStyle.Dots
                        com.shizi.cirrusmusic.ui.seam.SeamTopStyle.Cookie -> com.shizi.cirrusmusic.ui.components.SeamStyle.Cookie
                    }
                    coverLyricStyle = com.shizi.cirrusmusic.ui.components.CoverLyricPreference.loadStyle(ctx)
                    coverLyricSpeed = com.shizi.cirrusmusic.ui.components.CoverLyricPreference.loadSpeed(ctx)
                }
            }
            val systemDark = isSystemInDarkTheme()
            val appIsDark = when (uiState.themeMode) {
                ThemeMode.System -> systemDark
                ThemeMode.Light -> false
                ThemeMode.Dark -> true
            }
            val effectiveDarkBars = appIsDark ||
                (uiState.isFullPlayerOpen && uiState.playerStyle == PlayerVisualStyle.Fluid)

            SideEffect {
                val controller = WindowInsetsControllerCompat(window, window.decorView)
                controller.isAppearanceLightStatusBars = !effectiveDarkBars
                controller.isAppearanceLightNavigationBars = !effectiveDarkBars
            }

            CirrusTheme(
                themeMode = uiState.themeMode,
                seedSource = uiState.seedSource,
                customSeed = uiState.customSeedColor,
                coverSeed = uiState.currentTrack?.coverPrimary ?: uiState.customSeedColor,
            ) {
                CirrusApp(uiState = uiState)
            }
        }
    }
}
