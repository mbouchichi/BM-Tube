package com.bmtube.app.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.bmtube.app.MainActivity

/**
 * Service de lecture en arrière-plan et écran éteint avec contrôles
 * Précédent / Lecture-Pause / Suivant et pochette sur l'écran verrouillé et Bluetooth.
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    companion object {
        @Volatile
        var onSkipNext: (() -> Unit)? = null

        @Volatile
        var onSkipPrevious: (() -> Unit)? = null

        @Volatile
        var hasNextAvailable: () -> Boolean = { true }

        @Volatile
        var hasPreviousAvailable: () -> Boolean = { true }
    }

    override fun onCreate() {
        super.onCreate()
        val exoPlayer = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .setUsage(C.USAGE_MEDIA)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()

        // Expose réellement Précédent / Suivant sur l'écran verrouillé et les écouteurs Bluetooth
        val sessionPlayer = object : ForwardingPlayer(exoPlayer) {
            override fun getAvailableCommands(): Player.Commands {
                return super.getAvailableCommands().buildUpon()
                    .add(COMMAND_SEEK_TO_NEXT)
                    .add(COMMAND_SEEK_TO_NEXT_MEDIA_ITEM)
                    .add(COMMAND_SEEK_TO_PREVIOUS)
                    .add(COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM)
                    .build()
            }

            override fun isCommandAvailable(command: Int): Boolean {
                return when (command) {
                    COMMAND_SEEK_TO_NEXT, COMMAND_SEEK_TO_NEXT_MEDIA_ITEM -> hasNextAvailable()
                    COMMAND_SEEK_TO_PREVIOUS, COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM -> hasPreviousAvailable()
                    else -> super.isCommandAvailable(command)
                }
            }

            override fun seekToNext() {
                val cb = onSkipNext
                if (cb != null) cb() else super.seekToNext()
            }

            override fun seekToNextMediaItem() {
                val cb = onSkipNext
                if (cb != null) cb() else super.seekToNextMediaItem()
            }

            override fun seekToPrevious() {
                val cb = onSkipPrevious
                if (cb != null) cb() else super.seekToPrevious()
            }

            override fun seekToPreviousMediaItem() {
                val cb = onSkipPrevious
                if (cb != null) cb() else super.seekToPreviousMediaItem()
            }
        }

        val launchIntent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, sessionPlayer)
            .setSessionActivity(pendingIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}
