package com.shizi.cirrusmusic.data.local

import android.Manifest
import android.content.ContentUris
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.compose.ui.graphics.Color
import androidx.core.content.ContextCompat
import com.shizi.cirrusmusic.ui.state.DemoTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs

/**
 * On-demand MediaStore local audio scanner (P1).
 * Never queries MediaStore until the user explicitly grants audio permission.
 */
object LocalAudioScanner {
    fun requiredPermission(): String =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            Manifest.permission.READ_MEDIA_AUDIO
        } else {
            Manifest.permission.READ_EXTERNAL_STORAGE
        }

    fun hasPermission(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, requiredPermission()) == PackageManager.PERMISSION_GRANTED

    suspend fun scanAudio(context: Context): List<DemoTrack> = withContext(Dispatchers.IO) {
        if (!hasPermission(context)) return@withContext emptyList()
        val resolver = context.contentResolver
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = arrayOf(
            MediaStore.Audio.Media._ID,
            MediaStore.Audio.Media.TITLE,
            MediaStore.Audio.Media.ARTIST,
            MediaStore.Audio.Media.ALBUM,
            MediaStore.Audio.Media.ALBUM_ID,
            MediaStore.Audio.Media.DURATION,
            MediaStore.Audio.Media.MIME_TYPE,
            MediaStore.Audio.Media.DISPLAY_NAME,
        )
        val selection = "${MediaStore.Audio.Media.IS_MUSIC} != 0 AND ${MediaStore.Audio.Media.DURATION} >= 15000"
        val sortOrder = "${MediaStore.Audio.Media.DATE_ADDED} DESC"

        val albumArtBase = Uri.parse("content://media/external/audio/albumart")
        val tracks = mutableListOf<DemoTrack>()

        runCatching {
            resolver.query(collection, projection, selection, null, sortOrder)?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val title = cursor.getString(titleCol).orEmpty().ifBlank {
                        cursor.getString(nameCol).orEmpty().substringBeforeLast('.')
                    }.ifBlank { "未知曲目" }
                    val rawArtist = cursor.getString(artistCol).orEmpty()
                    val artist = if (rawArtist.isBlank() || rawArtist == "<unknown>") "本地音乐" else rawArtist
                    val rawAlbum = cursor.getString(albumCol).orEmpty()
                    val album = if (rawAlbum.isBlank() || rawAlbum == "<unknown>") "本地专辑" else rawAlbum
                    val albumId = cursor.getLong(albumIdCol)
                    val durMs = cursor.getLong(durCol)
                    val mime = cursor.getString(mimeCol).orEmpty().lowercase()
                    val displayName = cursor.getString(nameCol).orEmpty().lowercase()

                    val badge = when {
                        mime.contains("flac") || displayName.endsWith(".flac") -> "FLAC"
                        mime.contains("wav") || displayName.endsWith(".wav") -> "WAV"
                        mime.contains("alac") || displayName.endsWith(".m4a") -> "AAC"
                        mime.contains("ogg") || displayName.endsWith(".ogg") -> "OGG"
                        else -> "本地"
                    }
                    val contentUri = ContentUris.withAppendedId(collection, id).toString()
                    val coverUri = if (albumId > 0L) {
                        ContentUris.withAppendedId(albumArtBase, albumId).toString()
                    } else {
                        ""
                    }
                    val (p, s) = paletteForKey("local_$id")
                    tracks.add(
                        DemoTrack(
                            id = "local_$id",
                            title = title,
                            artist = artist,
                            album = album,
                            durationSec = (durMs / 1000L).toInt().coerceAtLeast(1),
                            qualityBadge = badge,
                            coverPrimary = p,
                            coverSecondary = s,
                            coverUrl = coverUri,
                            localUri = contentUri,
                        ),
                    )
                }
            }
        }
        tracks
    }

    private val PALETTES = arrayOf(
        Color(0xFF3A5F8A) to Color(0xFF8FAFD1),
        Color(0xFF3A7060) to Color(0xFF93C4A8),
        Color(0xFF5D4682) to Color(0xFFB093D1),
        Color(0xFF8C6239) to Color(0xFFD9B282),
        Color(0xFF00695C) to Color(0xFF80CBC4),
        Color(0xFF283593) to Color(0xFF7986CB),
    )

    private fun paletteForKey(key: String): Pair<Color, Color> {
        val idx = abs(key.hashCode().toLong() % PALETTES.size).toInt()
        return PALETTES[idx]
    }
}
