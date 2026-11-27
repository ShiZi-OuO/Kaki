package com.shizi.cirrusmusic.ui.components

import android.content.Context
import android.content.Intent
import com.shizi.cirrusmusic.ui.state.DemoPlaylist
import com.shizi.cirrusmusic.ui.state.DemoTrack

/**
 * Standard Android system share sheet helper (no third-party SDKs).
 */
object ShareHelper {
    fun shareTrack(context: Context, track: DemoTrack) {
        val text = if (track.isLocal) {
            "正在听本地音乐：《${track.title}》 - ${track.artist}（${track.album}）"
        } else {
            "分享单曲《${track.title}》 - ${track.artist}\nhttps://music.163.com/song?id=${track.id}"
        }
        launchTextChooser(context, text, "分享歌曲")
    }

    fun sharePlaylist(context: Context, playlist: DemoPlaylist) {
        val text = "分享歌单《${playlist.title}》\nhttps://music.163.com/playlist?id=${playlist.id}"
        launchTextChooser(context, text, "分享歌单")
    }

    private fun launchTextChooser(context: Context, text: String, chooserTitle: String) {
        val sendIntent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_TEXT, text)
        }
        val chooser = Intent.createChooser(sendIntent, chooserTitle).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }
}
