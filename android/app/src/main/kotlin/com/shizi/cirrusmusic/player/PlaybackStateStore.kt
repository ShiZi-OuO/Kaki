package com.shizi.cirrusmusic.player

import android.content.Context
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.shizi.cirrusmusic.data.netease.AudioQuality
import com.shizi.cirrusmusic.ui.state.DemoTrack
import com.shizi.cirrusmusic.ui.state.RepeatPlayMode
import org.json.JSONArray
import org.json.JSONObject

/**
 * Persists playback queue, current track index, exact playback position,
 * repeat mode, audio quality, and playback speed across process death / recents clear.
 */
class PlaybackStateStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    data class SavedPlaybackState(
        val queue: List<DemoTrack>,
        val currentIndex: Int,
        val positionMs: Long,
        val durationMs: Long,
        val repeatMode: RepeatPlayMode,
        val quality: AudioQuality,
        val speed: Float,
    )

    fun save(state: SavedPlaybackState) {
        if (state.queue.isEmpty() || state.currentIndex !in state.queue.indices) return
        val cappedQueue = if (state.queue.size > MAX_SAVED_TRACKS) {
            val start = (state.currentIndex - MAX_SAVED_TRACKS / 2).coerceIn(0, state.queue.size - MAX_SAVED_TRACKS)
            val sub = state.queue.subList(start, start + MAX_SAVED_TRACKS)
            sub to (state.currentIndex - start)
        } else {
            state.queue to state.currentIndex
        }
        val arr = JSONArray()
        for (t in cappedQueue.first) {
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("artist", t.artist)
                    put("album", t.album)
                    put("durationSec", t.durationSec)
                    put("qualityBadge", t.qualityBadge)
                    put("coverPrimary", t.coverPrimary.toArgb())
                    put("coverSecondary", t.coverSecondary.toArgb())
                    put("coverUrl", t.coverUrl)
                    if (t.localUri.isNotBlank()) put("localUri", t.localUri)
                },
            )
        }
        val root = JSONObject().apply {
            put("queue", arr)
            put("currentIndex", cappedQueue.second)
            put("positionMs", state.positionMs.coerceAtLeast(0L))
            put("durationMs", state.durationMs.coerceAtLeast(0L))
            put("repeatMode", state.repeatMode.name)
            put("quality", state.quality.apiLevel)
            put("speed", state.speed.toDouble())
        }
        prefs.edit().putString(KEY_STATE_JSON, root.toString()).apply()
    }

    fun load(): SavedPlaybackState? {
        val raw = prefs.getString(KEY_STATE_JSON, null) ?: return null
        return runCatching {
            val root = JSONObject(raw)
            val arr = root.optJSONArray("queue") ?: return null
            val tracks = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    if (id.isBlank()) continue
                    add(
                        DemoTrack(
                            id = id,
                            title = o.optString("title", ""),
                            artist = o.optString("artist", ""),
                            album = o.optString("album", ""),
                            durationSec = o.optInt("durationSec", 1).coerceAtLeast(1),
                            qualityBadge = o.optString("qualityBadge", "SQ"),
                            coverPrimary = Color(o.optInt("coverPrimary", 0xFF3A5F8A.toInt())),
                            coverSecondary = Color(o.optInt("coverSecondary", 0xFF8FAFD1.toInt())),
                            coverUrl = o.optString("coverUrl", ""),
                            localUri = o.optString("localUri", ""),
                        ),
                    )
                }
            }
            if (tracks.isEmpty()) return null
            val idx = root.optInt("currentIndex", 0).coerceIn(0, tracks.lastIndex)
            val posMs = root.optLong("positionMs", 0L).coerceAtLeast(0L)
            val durMs = root.optLong("durationMs", tracks[idx].durationSec * 1000L).coerceAtLeast(1000L)
            val repeat = RepeatPlayMode.entries.firstOrNull { it.name == root.optString("repeatMode") }
                ?: RepeatPlayMode.Sequence
            val quality = AudioQuality.entries.firstOrNull { it.apiLevel == root.optString("quality") }
                ?: AudioQuality.Lossless
            val speed = root.optDouble("speed", 1.0).toFloat().coerceIn(0.5f, 2.5f)
            SavedPlaybackState(
                queue = tracks,
                currentIndex = idx,
                positionMs = posMs.coerceAtMost(durMs),
                durationMs = durMs,
                repeatMode = repeat,
                quality = quality,
                speed = speed,
            )
        }.getOrNull()
    }

    companion object {
        private const val PREFS_NAME = "cirrus_playback_state"
        private const val KEY_STATE_JSON = "last_playback_v1"
        private const val MAX_SAVED_TRACKS = 100
    }
}
