package com.shizi.cirrusmusic.player

import android.content.Context
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.shizi.cirrusmusic.ui.state.DemoTrack
import org.json.JSONArray
import org.json.JSONObject

@Immutable
data class HistoryEntry(
    val track: DemoTrack,
    val playedAtMs: Long,
)

/**
 * Local listening history & persistent search keyword history store.
 */
class HistoryStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Volatile
    private var cachedListeningHistory: List<HistoryEntry>? = null

    fun loadListeningHistory(): List<HistoryEntry> {
        cachedListeningHistory?.let { return it }
        val raw = prefs.getString(KEY_PLAY_HISTORY, null) ?: return emptyList<HistoryEntry>().also {
            cachedListeningHistory = it
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    if (id.isBlank()) continue
                    add(
                        HistoryEntry(
                            track = DemoTrack(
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
                            playedAtMs = o.optLong("playedAtMs", 0L),
                        ),
                    )
                }
            }
        }.getOrDefault(emptyList())
        cachedListeningHistory = parsed
        return parsed
    }

    fun recordPlayedTrack(track: DemoTrack): List<HistoryEntry> {
        val existing = loadListeningHistory().filterNot { it.track.id == track.id }
        val updated = (listOf(HistoryEntry(track, System.currentTimeMillis())) + existing).take(MAX_HISTORY)
        cachedListeningHistory = updated
        val arr = JSONArray()
        for (item in updated) {
            val t = item.track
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
                    put("playedAtMs", item.playedAtMs)
                },
            )
        }
        prefs.edit().putString(KEY_PLAY_HISTORY, arr.toString()).apply()
        return updated
    }

    fun clearListeningHistory() {
        cachedListeningHistory = emptyList()
        prefs.edit().remove(KEY_PLAY_HISTORY).apply()
    }

    fun loadSearchHistory(): List<String> {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotEmpty()) add(s)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addSearchKeyword(keyword: String): List<String> {
        val kw = keyword.trim()
        if (kw.isEmpty()) return loadSearchHistory()
        val updated = (listOf(kw) + loadSearchHistory().filterNot { it.equals(kw, ignoreCase = true) }).take(15)
        val arr = JSONArray()
        updated.forEach { arr.put(it) }
        prefs.edit().putString(KEY_SEARCH_HISTORY, arr.toString()).apply()
        return updated
    }

    fun clearSearchHistory() {
        prefs.edit().remove(KEY_SEARCH_HISTORY).apply()
    }

    fun exportListeningHistoryJson(): String = prefs.getString(KEY_PLAY_HISTORY, "[]") ?: "[]"

    fun importListeningHistoryJson(raw: String): List<HistoryEntry> {
        runCatching { JSONArray(raw) }.onSuccess {
            cachedListeningHistory = null
            prefs.edit().putString(KEY_PLAY_HISTORY, it.toString()).apply()
        }
        return loadListeningHistory()
    }

    fun exportSearchHistoryJson(): String = prefs.getString(KEY_SEARCH_HISTORY, "[]") ?: "[]"

    fun importSearchHistoryJson(raw: String): List<String> {
        runCatching { JSONArray(raw) }.onSuccess {
            prefs.edit().putString(KEY_SEARCH_HISTORY, it.toString()).apply()
        }
        return loadSearchHistory()
    }

    companion object {
        private const val PREFS_NAME = "cirrus_history_store"
        private const val KEY_PLAY_HISTORY = "play_history_v1"
        private const val KEY_SEARCH_HISTORY = "search_history_v1"
        private const val MAX_HISTORY = 100
    }
}
