package com.shizi.cirrusmusic.data.netease

import androidx.compose.runtime.Immutable

@Immutable
data class LyricLine(
    val timeMs: Long,
    val words: List<String>,
    val translation: String? = null,
) {
    val fullText: String = words.joinToString("")
}

/**
 * O(log N) binary search for the active lyric index (`last index where timeMs <= positionMs`),
 * coerced to `0` to match the UI's initial preview behavior.
 */
fun findActiveLyricIndex(lyrics: List<LyricLine>, positionMs: Long): Int {
    if (lyrics.isEmpty()) return 0
    var low = 0
    var high = lyrics.lastIndex
    var ans = 0
    while (low <= high) {
        val mid = (low + high) ushr 1
        if (lyrics[mid].timeMs <= positionMs) {
            ans = mid
            low = mid + 1
        } else {
            high = mid - 1
        }
    }
    return ans
}

/**
 * Parses NetEase word-by-word `yrc` and standard `[mm:ss.xx]` LRC + `tlyric` translation lines.
 */
object LyricParser {
    private val yrcLineRegex = Regex("""^\[(\d+),(\d+)\](.*)$""")
    private val yrcWordRegex = Regex("""\((\d+),(\d+),\d+\)([^(\r\n]*)""")
    private val lrcLineRegex = Regex("""\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\](.*)""")

    fun parse(yrc: String, lrc: String, tlyric: String): List<LyricLine> {
        val translations = parseLrcMap(tlyric)
        val parsed = if (yrc.isNotBlank()) parseYrc(yrc, translations) else emptyList()
        if (parsed.isNotEmpty()) return parsed
        return parseLrc(lrc, translations)
    }

    private fun parseYrc(yrc: String, translations: Map<Long, String>): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        for (raw in yrc.lineSequence()) {
            val trimmed = raw.trim()
            val match = yrcLineRegex.matchEntire(trimmed) ?: continue
            val startMs = match.groupValues[1].toLongOrNull() ?: continue
            val body = match.groupValues[3]
            val tokens = yrcWordRegex.findAll(body).map { it.groupValues[3] }.filter { it.isNotEmpty() }.toList()
            if (tokens.isEmpty()) continue
            val trans = findNearestTranslation(startMs, translations)
            out.add(LyricLine(timeMs = startMs, words = tokens, translation = trans))
        }
        return out.sortedBy { it.timeMs }
    }

    private fun parseLrc(lrc: String, translations: Map<Long, String>): List<LyricLine> {
        val out = mutableListOf<LyricLine>()
        for (raw in lrc.lineSequence()) {
            val match = lrcLineRegex.find(raw.trim()) ?: continue
            val timeMs = parseLrcTimestamp(match)
            val text = match.groupValues[4].trim()
            if (text.isEmpty()) continue
            val trans = findNearestTranslation(timeMs, translations)
            out.add(LyricLine(timeMs = timeMs, words = listOf(text), translation = trans))
        }
        return out.sortedBy { it.timeMs }
    }

    private fun parseLrcMap(lrc: String): Map<Long, String> {
        if (lrc.isBlank()) return emptyMap()
        val map = LinkedHashMap<Long, String>()
        for (raw in lrc.lineSequence()) {
            val match = lrcLineRegex.find(raw.trim()) ?: continue
            val text = match.groupValues[4].trim()
            if (text.isNotEmpty()) {
                map[parseLrcTimestamp(match)] = text
            }
        }
        return map
    }

    private fun parseLrcTimestamp(match: MatchResult): Long {
        val min = match.groupValues[1].toLongOrNull() ?: 0L
        val sec = match.groupValues[2].toLongOrNull() ?: 0L
        val fracStr = match.groupValues[3]
        val ms = when (fracStr.length) {
            1 -> (fracStr.toLongOrNull() ?: 0L) * 100L
            2 -> (fracStr.toLongOrNull() ?: 0L) * 10L
            3 -> fracStr.toLongOrNull() ?: 0L
            else -> 0L
        }
        return min * 60_000L + sec * 1_000L + ms
    }

    private fun findNearestTranslation(timeMs: Long, translations: Map<Long, String>): String? {
        if (translations.isEmpty()) return null
        translations[timeMs]?.let { return it }
        var bestKey = -1L
        var bestDiff = 600L
        for (k in translations.keys) {
            val diff = kotlin.math.abs(k - timeMs)
            if (diff < bestDiff) {
                bestDiff = diff
                bestKey = k
            }
        }
        return if (bestKey >= 0L) translations[bestKey] else null
    }
}
