package com.bgtube.player

import android.app.PendingIntent
import android.content.Intent
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.bgtube.MainActivity

/**
 * Keeps playback alive behind other apps and with the screen off. Media3 posts the notification and
 * moves the service in and out of the foreground as playback starts and pauses.
 */
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        val openScreen = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        session = MediaSession.Builder(this, Playback.get(this).player)
            .setSessionActivity(openScreen)
            .build()
            // No controller binds to us, so the session is registered for the notification here.
            .also(::addSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        // A restart after process death would have nothing to play.
        return START_NOT_STICKY
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        releaseSession()
        Playback.release()
        stopSelf()
    }

    /** The player is kept: Android may stop an idle service while the paused screen still exists. */
    override fun onDestroy() {
        releaseSession()
        super.onDestroy()
    }

    private fun releaseSession() {
        session?.release()
        session = null
    }
}
