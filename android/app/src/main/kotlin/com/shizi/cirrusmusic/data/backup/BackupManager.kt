package com.shizi.cirrusmusic.data.backup

import android.content.Context
import android.net.Uri
import com.shizi.cirrusmusic.data.netease.AudioQuality
import com.shizi.cirrusmusic.player.CirrusAudioCache
import com.shizi.cirrusmusic.player.CirrusPlaybackService
import com.shizi.cirrusmusic.player.HistoryStore
import com.shizi.cirrusmusic.player.PlaybackPreferences
import com.shizi.cirrusmusic.ui.components.CoverLyricPreference
import com.shizi.cirrusmusic.ui.components.CoverLyricSpeed
import com.shizi.cirrusmusic.ui.components.CoverLyricStyle
import com.shizi.cirrusmusic.ui.components.SeamStyle
import com.shizi.cirrusmusic.ui.seam.SeamTopPreference
import com.shizi.cirrusmusic.ui.seam.SeamTopStyle
import com.shizi.cirrusmusic.ui.state.CirrusUiState
import com.shizi.cirrusmusic.ui.state.PlayerVisualStyle
import com.shizi.cirrusmusic.ui.theme.ColorSeedSource
import com.shizi.cirrusmusic.ui.theme.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

/**
 * Local data backup & restore (`cirrus-backup.zip`) using Android SAF.
 * Explicitly EXCLUDES login cookies & Keystore secrets for account safety.
 */
object BackupManager {
    private const val ENTRY_NAME = "backup.json"

    suspend fun exportBackupZip(context: Context, uri: Uri, uiState: CirrusUiState): Boolean =
        withContext(Dispatchers.IO) {
            runCatching {
                val historyStore = HistoryStore(context)
                val root = JSONObject().apply {
                    put("schemaVersion", 1)
                    put("exportedAtMs", System.currentTimeMillis())
                    put(
                        "playback",
                        JSONObject().apply {
                            put("wifiQuality", uiState.wifiQuality.apiLevel)
                            put("cellularQuality", uiState.cellularQuality.apiLevel)
                            put("cacheLimitMb", uiState.cacheLimitMb)
                            put("loudnessNormalized", uiState.loudnessNormalized)
                        },
                    )
                    put(
                        "appearance",
                        JSONObject().apply {
                            put("themeMode", uiState.themeMode.name)
                            put("seedSource", uiState.seedSource.name)
                            put("customSeedIndex", uiState.customSeedIndex)
                            put("playerStyle", uiState.playerStyle.name)
                            put("tabletLayoutEnabled", uiState.tabletLayoutEnabled)
                            put("tabletLayoutStyle", uiState.tabletLayoutStyle.name)
                            put("compactDockPlayerSide", uiState.compactDockPlayerSide.name)
                            put("seamStyle", uiState.seamStyle.name)
                            put("coverLyricStyle", uiState.coverLyricStyle.name)
                            put("coverLyricSpeed", uiState.coverLyricSpeed.name)
                        },
                    )
                    put("listeningHistory", JSONArray(historyStore.exportListeningHistoryJson()))
                    put("searchHistory", JSONArray(historyStore.exportSearchHistoryJson()))
                }
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    ZipOutputStream(BufferedOutputStream(out)).use { zos ->
                        zos.putNextEntry(ZipEntry(ENTRY_NAME))
                        zos.write(root.toString(2).toByteArray(Charsets.UTF_8))
                        zos.closeEntry()
                    }
                } ?: return@withContext false
                true
            }.getOrDefault(false)
        }

    suspend fun importBackupZip(context: Context, uri: Uri, uiState: CirrusUiState): Boolean =
        withContext(Dispatchers.IO) {
            val jsonText = runCatching {
                var found: String? = null
                context.contentResolver.openInputStream(uri)?.use { input ->
                    ZipInputStream(BufferedInputStream(input)).use { zis ->
                        while (true) {
                            val entry = zis.nextEntry ?: break
                            if (entry.name == ENTRY_NAME) {
                                found = zis.readBytes().toString(Charsets.UTF_8)
                                break
                            }
                        }
                    }
                }
                found
            }.getOrNull() ?: return@withContext false

            val root = runCatching { JSONObject(jsonText) }.getOrNull() ?: return@withContext false
            val historyStore = HistoryStore(context)
            val restoredHistory = root.optJSONArray("listeningHistory")?.let {
                historyStore.importListeningHistoryJson(it.toString())
            }
            val restoredSearch = root.optJSONArray("searchHistory")?.let {
                historyStore.importSearchHistoryJson(it.toString())
            }

            val playbackJson = root.optJSONObject("playback")
            val restoredCapMb = playbackJson?.optInt("cacheLimitMb", -1)?.takeIf { it > 0 }
            if (restoredCapMb != null) {
                CirrusAudioCache.updateCacheLimitMb(context, restoredCapMb)
            }

            withContext(Dispatchers.Main) {
                playbackJson?.let { pb ->
                    AudioQuality.entries.firstOrNull { it.apiLevel == pb.optString("wifiQuality") }?.let {
                        uiState.wifiQuality = it
                        PlaybackPreferences.setWifiQuality(context, it)
                    }
                    AudioQuality.entries.firstOrNull { it.apiLevel == pb.optString("cellularQuality") }?.let {
                        uiState.cellularQuality = it
                        PlaybackPreferences.setCellularQuality(context, it)
                    }
                    if (restoredCapMb != null) {
                        uiState.cacheLimitMb = restoredCapMb
                    }
                    val loud = pb.optBoolean("loudnessNormalized", uiState.loudnessNormalized)
                    uiState.loudnessNormalized = loud
                    CirrusPlaybackService.setLoudnessEnabled(context, loud)
                }
                root.optJSONObject("appearance")?.let { ap ->
                    ThemeMode.entries.firstOrNull { it.name == ap.optString("themeMode") }?.let {
                        uiState.themeMode = it
                        PlaybackPreferences.setThemeMode(context, it)
                    }
                    ColorSeedSource.entries.firstOrNull { it.name == ap.optString("seedSource") }?.let {
                        uiState.seedSource = it
                        PlaybackPreferences.setSeedSource(context, it)
                    }
                    val cIdx = ap.optInt("customSeedIndex", uiState.customSeedIndex)
                    uiState.customSeedIndex = cIdx
                    PlaybackPreferences.setCustomSeedIndex(context, cIdx)
                    PlayerVisualStyle.entries.firstOrNull { it.name == ap.optString("playerStyle") }?.let {
                        uiState.playerStyle = it
                        PlaybackPreferences.setPlayerStyle(context, it)
                    }
                    if (ap.has("tabletLayoutEnabled")) {
                        val tEnabled = ap.optBoolean("tabletLayoutEnabled", uiState.tabletLayoutEnabled)
                        uiState.tabletLayoutEnabled = tEnabled
                        PlaybackPreferences.setTabletLayoutEnabled(context, tEnabled)
                    }
                    com.shizi.cirrusmusic.ui.state.TabletLayoutStyle.entries.firstOrNull {
                        it.name == ap.optString("tabletLayoutStyle")
                    }?.let {
                        uiState.tabletLayoutStyle = it
                        PlaybackPreferences.setTabletLayoutStyle(context, it)
                    }
                    com.shizi.cirrusmusic.ui.state.CompactDockPlayerSide.entries.firstOrNull {
                        it.name == ap.optString("compactDockPlayerSide")
                    }?.let {
                        uiState.compactDockPlayerSide = it
                        PlaybackPreferences.setCompactDockPlayerSide(context, it)
                    }
                    SeamStyle.entries.firstOrNull { it.name == ap.optString("seamStyle") }?.let { st ->
                        uiState.seamStyle = st
                        SeamTopPreference.select(
                            context,
                            when (st) {
                                SeamStyle.Tide -> SeamTopStyle.Tide
                                SeamStyle.Dots -> SeamTopStyle.Dots
                                SeamStyle.Cookie -> SeamTopStyle.Cookie
                            },
                        )
                    }
                    CoverLyricStyle.entries.firstOrNull { it.name == ap.optString("coverLyricStyle") }?.let {
                        uiState.coverLyricStyle = it
                        CoverLyricPreference.saveStyle(context, it)
                    }
                    CoverLyricSpeed.entries.firstOrNull { it.name == ap.optString("coverLyricSpeed") }?.let {
                        uiState.coverLyricSpeed = it
                        CoverLyricPreference.saveSpeed(context, it)
                    }
                }
                if (restoredHistory != null) uiState.listeningHistory = restoredHistory
                if (restoredSearch != null) uiState.searchHistory = restoredSearch
            }
            true
        }
}
