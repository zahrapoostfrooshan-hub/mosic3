package ir.musicplayer.premium.playback

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import ir.musicplayer.premium.MainActivity
import ir.musicplayer.premium.MusicApp

/**
 * Owns the single ExoPlayer instance and exposes it through a MediaSession.
 * Media3 creates the foreground notification and handles media buttons for us.
 */
class PlaybackService : MediaSessionService() {

    private var session: MediaSession? = null
    private var exoPlayer: ExoPlayer? = null

    // The equalizer, bass boost and visualizer attach to the player's audio session.
    // It can change when the player is recreated, so the hub is told about every change.
    private val sessionListener = object : Player.Listener {
        override fun onAudioSessionIdChanged(audioSessionId: Int) {
            (application as MusicApp).effects.attach(audioSessionId)
        }
    }

    override fun onCreate() {
        super.onCreate()
        val prefs = (application as MusicApp).prefs
        val player = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                /* handleAudioFocus = */ true
            )
            .setHandleAudioBecomingNoisy(prefs.pauseOnNoisy.value)
            .build()

        exoPlayer = player
        player.addListener(sessionListener)
        (application as MusicApp).effects.attach(player.audioSessionId)

        val openApp = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        session = MediaSession.Builder(this, player).setSessionActivity(openApp).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = session?.player
        // Keep playing in the background; stop the service only if nothing is playing.
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        exoPlayer?.removeListener(sessionListener)
        exoPlayer = null
        (application as MusicApp).effects.release()
        session?.run {
            player.release()
            release()
        }
        session = null
        super.onDestroy()
    }
}
