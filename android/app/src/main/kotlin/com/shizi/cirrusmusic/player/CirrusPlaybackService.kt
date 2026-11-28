package com.shizi.cirrusmusic.player

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.CommandButton
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import com.shizi.cirrusmusic.MainActivity
import com.shizi.cirrusmusic.R
import com.shizi.cirrusmusic.ui.state.RepeatPlayMode

/**
 * In-process bridge so MediaSession notification / lockscreen / Bluetooth AVRCP commands
 * dispatch directly to CirrusPlayerController.
 */
object CirrusSessionBridge {
    interface ActionHandler {
        fun onSessionNext()
        fun onSessionPrev()
        fun onSessionToggleLike()
        fun onSessionCycleRepeat()
    }

    @Volatile
    var handler: ActionHandler? = null
}

/**
 * Standard AndroidX Media3 MediaSessionService (single source of truth for audio playback).
 * - Standard audio focus + ducking (`USAGE_MEDIA`, `handleAudioFocus = true`)
 * - Auto-pause when headphones/Bluetooth disconnect (`setHandleAudioBecomingNoisy(true)`)
 * - Standard network wake lock (`C.WAKE_MODE_NETWORK`)
 * - Streaming LRU disk cache + local content:// pass-through via [CirrusAudioCache]
 * - Full lockscreen / notification / Bluetooth AVRCP controls: Prev, Play/Pause, Next, Like, Repeat
 */
class CirrusPlaybackService : MediaSessionService() {
    private var mediaSession: MediaSession? = null
    private var loudnessEnhancer: android.media.audiofx.LoudnessEnhancer? = null
    private var enhancerSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var currentAudioSessionId: Int = C.AUDIO_SESSION_ID_UNSET
    private var appliedLiked: Boolean? = null
    private var appliedRepeatMode: RepeatPlayMode? = null

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()
        activeInstance = this

        val audioAttrs = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val cacheMediaSourceFactory = DefaultMediaSourceFactory(
            CirrusAudioCache.buildCacheDataSourceFactory(this),
        )

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(cacheMediaSourceFactory)
            .setAudioAttributes(audioAttrs, /* handleAudioFocus = */ true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        currentAudioSessionId = exoPlayer.audioSessionId
        applyLoudness(PlaybackPreferences.isLoudnessEnabled(this))
        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                currentAudioSessionId = audioSessionId
                applyLoudness(PlaybackPreferences.isLoudnessEnabled(this@CirrusPlaybackService))
            }
        })

        // ForwardingPlayer exposes Prev/Next unconditionally so SystemUI / HyperOS media notification
        // and Bluetooth AVRCP always show and dispatch Next & Previous to CirrusPlayerController's queue!
        val forwardingPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    -> true
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun hasNextMediaItem(): Boolean = true
            override fun hasPreviousMediaItem(): Boolean = true

            override fun seekToNext() {
                CirrusSessionBridge.handler?.onSessionNext()
            }

            override fun seekToNextMediaItem() {
                CirrusSessionBridge.handler?.onSessionNext()
            }

            override fun seekToPrevious() {
                CirrusSessionBridge.handler?.onSessionPrev()
            }

            override fun seekToPreviousMediaItem() {
                CirrusSessionBridge.handler?.onSessionPrev()
            }
        }

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon()
                    .add(CMD_TOGGLE_LIKE)
                    .add(CMD_CYCLE_REPEAT)
                    .build()
                val playerCommands = MediaSession.ConnectionResult.DEFAULT_PLAYER_COMMANDS.buildUpon()
                    .add(Player.COMMAND_SEEK_TO_NEXT)
                    .add(Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS)
                    .add(Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .setAvailablePlayerCommands(playerCommands)
                    .setCustomLayout(buildCustomButtons(lastLiked, lastRepeatMode))
                    .build()
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle,
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    ACTION_TOGGLE_LIKE -> CirrusSessionBridge.handler?.onSessionToggleLike()
                    ACTION_CYCLE_REPEAT -> CirrusSessionBridge.handler?.onSessionCycleRepeat()
                }
                return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
            }
        }

        val initialLiked = lastLiked
        val initialRepeat = lastRepeatMode
        appliedLiked = initialLiked
        appliedRepeatMode = initialRepeat
        mediaSession = MediaSession.Builder(this, forwardingPlayer)
            .setSessionActivity(openAppIntent)
            .setCallback(callback)
            .setCustomLayout(buildCustomButtons(initialLiked, initialRepeat))
            .build()
    }

    @OptIn(UnstableApi::class)
    private fun buildCustomButtons(liked: Boolean, repeatMode: RepeatPlayMode): List<CommandButton> {
        val likeBtn = CommandButton.Builder()
            .setDisplayName(if (liked) "取消喜欢" else "喜欢")
            .setIconResId(if (liked) R.drawable.ic_notif_heart_filled else R.drawable.ic_notif_heart_outline)
            .setSessionCommand(CMD_TOGGLE_LIKE)
            .build()
        val repeatIcon = when (repeatMode) {
            RepeatPlayMode.Sequence -> R.drawable.ic_notif_repeat
            RepeatPlayMode.Shuffle -> R.drawable.ic_notif_shuffle
            RepeatPlayMode.RepeatOne -> R.drawable.ic_notif_repeat_one
            RepeatPlayMode.Heartbeat -> R.drawable.ic_notif_heartbeat
        }
        val repeatBtn = CommandButton.Builder()
            .setDisplayName(repeatMode.label)
            .setIconResId(repeatIcon)
            .setSessionCommand(CMD_CYCLE_REPEAT)
            .build()
        return listOf(likeBtn, repeatBtn)
    }

    @OptIn(UnstableApi::class)
    private fun applyCustomButtons(liked: Boolean, repeatMode: RepeatPlayMode) {
        if (appliedLiked == liked && appliedRepeatMode == repeatMode) return
        appliedLiked = liked
        appliedRepeatMode = repeatMode
        mediaSession?.setCustomLayout(buildCustomButtons(liked, repeatMode))
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    private fun applyLoudness(enabled: Boolean) {
        val sid = currentAudioSessionId
        if (sid == C.AUDIO_SESSION_ID_UNSET || sid == 0) return
        runCatching {
            if (!enabled) {
                loudnessEnhancer?.enabled = false
                return
            }
            var enhancer = loudnessEnhancer
            if (enhancer != null && enhancerSessionId != sid) {
                runCatching { enhancer.release() }
                loudnessEnhancer = null
                enhancer = null
            }
            val activeEnhancer = enhancer ?: android.media.audiofx.LoudnessEnhancer(sid).also {
                loudnessEnhancer = it
                enhancerSessionId = sid
            }
            // Gentle +3.2 dB loudness leveling to lift quieter tracks without clipping
            activeEnhancer.setTargetGain(320)
            activeEnhancer.enabled = true
        }
    }

    override fun onDestroy() {
        if (activeInstance === this) activeInstance = null
        runCatching { loudnessEnhancer?.release() }
        loudnessEnhancer = null
        enhancerSessionId = C.AUDIO_SESSION_ID_UNSET
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    companion object {
        private const val ACTION_TOGGLE_LIKE = "com.shizi.cirrusmusic.session.TOGGLE_LIKE"
        private const val ACTION_CYCLE_REPEAT = "com.shizi.cirrusmusic.session.CYCLE_REPEAT"
        private val CMD_TOGGLE_LIKE = SessionCommand(ACTION_TOGGLE_LIKE, Bundle.EMPTY)
        private val CMD_CYCLE_REPEAT = SessionCommand(ACTION_CYCLE_REPEAT, Bundle.EMPTY)

        @Volatile
        private var activeInstance: CirrusPlaybackService? = null

        @Volatile
        private var lastLiked: Boolean = false

        @Volatile
        private var lastRepeatMode: RepeatPlayMode = RepeatPlayMode.Sequence

        fun updateCustomButtons(liked: Boolean, repeatMode: RepeatPlayMode) {
            lastLiked = liked
            lastRepeatMode = repeatMode
            activeInstance?.applyCustomButtons(liked, repeatMode)
        }

        fun setLoudnessEnabled(context: android.content.Context, enabled: Boolean) {
            PlaybackPreferences.setLoudnessEnabled(context, enabled)
            activeInstance?.applyLoudness(enabled)
        }
    }
}
