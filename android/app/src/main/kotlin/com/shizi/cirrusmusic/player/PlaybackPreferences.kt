package com.shizi.cirrusmusic.player

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.core.content.edit
import com.shizi.cirrusmusic.data.netease.AudioQuality

/**
 * Persists per-network audio quality policy (Wi-Fi vs Cellular) and streaming cache cap.
 */
object PlaybackPreferences {
    private const val PREFS = "cirrus_playback_prefs"
    private const val KEY_WIFI_QUALITY = "wifi_quality"
    private const val KEY_CELL_QUALITY = "cell_quality"
    private const val KEY_CACHE_LIMIT_MB = "cache_limit_mb"
    private const val KEY_LOUDNESS_ENABLED = "loudness_enabled"
    private const val KEY_TABLET_LAYOUT = "tablet_layout_enabled"
    private const val KEY_TABLET_LAYOUT_STYLE = "tablet_layout_style"
    private const val KEY_COMPACT_DOCK_SIDE = "compact_dock_player_side"
    private const val KEY_THEME_MODE = "theme_mode"
    private const val KEY_SEED_SOURCE = "seed_source"
    private const val KEY_CUSTOM_SEED_INDEX = "custom_seed_index"
    private const val KEY_PLAYER_STYLE = "player_style"

    val cacheLimitOptionsMb = listOf(256, 512, 1024, 2048)

    fun getWifiQuality(context: Context): AudioQuality {
        val raw = prefs(context).getString(KEY_WIFI_QUALITY, null)
        return AudioQuality.entries.firstOrNull { it.apiLevel == raw } ?: AudioQuality.Lossless
    }

    fun setWifiQuality(context: Context, quality: AudioQuality) {
        prefs(context).edit { putString(KEY_WIFI_QUALITY, quality.apiLevel) }
    }

    fun getCellularQuality(context: Context): AudioQuality {
        val raw = prefs(context).getString(KEY_CELL_QUALITY, null)
        return AudioQuality.entries.firstOrNull { it.apiLevel == raw } ?: AudioQuality.Exhigh
    }

    fun setCellularQuality(context: Context, quality: AudioQuality) {
        prefs(context).edit { putString(KEY_CELL_QUALITY, quality.apiLevel) }
    }

    fun getCacheLimitMb(context: Context): Int =
        prefs(context).getInt(KEY_CACHE_LIMIT_MB, 512).coerceIn(128, 4096)

    fun setCacheLimitMb(context: Context, mb: Int) {
        prefs(context).edit { putInt(KEY_CACHE_LIMIT_MB, mb.coerceIn(128, 4096)) }
    }

    fun isLoudnessEnabled(context: Context): Boolean =
        prefs(context).getBoolean(KEY_LOUDNESS_ENABLED, false)

    fun setLoudnessEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_LOUDNESS_ENABLED, enabled) }
    }

    fun isDeviceTablet(context: Context): Boolean =
        context.resources.configuration.smallestScreenWidthDp >= 600

    fun isTabletLayoutEnabled(context: Context): Boolean {
        val p = prefs(context)
        return if (p.contains(KEY_TABLET_LAYOUT)) {
            p.getBoolean(KEY_TABLET_LAYOUT, false)
        } else {
            isDeviceTablet(context)
        }
    }

    fun setTabletLayoutEnabled(context: Context, enabled: Boolean) {
        prefs(context).edit { putBoolean(KEY_TABLET_LAYOUT, enabled) }
    }

    fun getTabletLayoutStyle(context: Context): com.shizi.cirrusmusic.ui.state.TabletLayoutStyle {
        val raw = prefs(context).getString(KEY_TABLET_LAYOUT_STYLE, null)
        return com.shizi.cirrusmusic.ui.state.TabletLayoutStyle.entries.firstOrNull { it.name == raw }
            ?: com.shizi.cirrusmusic.ui.state.TabletLayoutStyle.ThreePane
    }

    fun setTabletLayoutStyle(context: Context, style: com.shizi.cirrusmusic.ui.state.TabletLayoutStyle) {
        prefs(context).edit { putString(KEY_TABLET_LAYOUT_STYLE, style.name) }
    }

    fun getCompactDockPlayerSide(context: Context): com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide {
        val raw = prefs(context).getString(KEY_COMPACT_DOCK_SIDE, null)
        return com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.entries.firstOrNull { it.name == raw }
            ?: com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.Right
    }

    fun setCompactDockPlayerSide(context: Context, side: com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide) {
        prefs(context).edit { putString(KEY_COMPACT_DOCK_SIDE, side.name) }
    }

    fun getThemeMode(context: Context): com.shizi.cirrusmusic.ui.theme.ThemeMode {
        val raw = prefs(context).getString(KEY_THEME_MODE, null)
        return com.shizi.cirrusmusic.ui.theme.ThemeMode.entries.firstOrNull { it.name == raw }
            ?: com.shizi.cirrusmusic.ui.theme.ThemeMode.System
    }

    fun setThemeMode(context: Context, mode: com.shizi.cirrusmusic.ui.theme.ThemeMode) {
        prefs(context).edit { putString(KEY_THEME_MODE, mode.name) }
    }

    fun getSeedSource(context: Context): com.shizi.cirrusmusic.ui.theme.ColorSeedSource {
        val raw = prefs(context).getString(KEY_SEED_SOURCE, null)
        return com.shizi.cirrusmusic.ui.theme.ColorSeedSource.entries.firstOrNull { it.name == raw }
            ?: com.shizi.cirrusmusic.ui.theme.ColorSeedSource.Cover
    }

    fun setSeedSource(context: Context, source: com.shizi.cirrusmusic.ui.theme.ColorSeedSource) {
        prefs(context).edit { putString(KEY_SEED_SOURCE, source.name) }
    }

    fun getCustomSeedIndex(context: Context): Int =
        prefs(context).getInt(KEY_CUSTOM_SEED_INDEX, 0).coerceAtLeast(0)

    fun setCustomSeedIndex(context: Context, index: Int) {
        prefs(context).edit { putInt(KEY_CUSTOM_SEED_INDEX, index.coerceAtLeast(0)) }
    }

    fun getPlayerStyle(context: Context): com.shizi.cirrusmusic.ui.state.PlayerVisualStyle {
        val raw = prefs(context).getString(KEY_PLAYER_STYLE, null)
        return com.shizi.cirrusmusic.ui.state.PlayerVisualStyle.entries.firstOrNull { it.name == raw }
            ?: com.shizi.cirrusmusic.ui.state.PlayerVisualStyle.Fluid
    }

    fun setPlayerStyle(context: Context, style: com.shizi.cirrusmusic.ui.state.PlayerVisualStyle) {
        prefs(context).edit { putString(KEY_PLAYER_STYLE, style.name) }
    }

    fun isOnWifi(context: Context): Boolean {
        val cm = context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val net = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(net) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    fun effectiveQuality(context: Context): AudioQuality =
        if (isOnWifi(context)) getWifiQuality(context) else getCellularQuality(context)

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
