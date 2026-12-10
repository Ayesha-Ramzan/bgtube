package com.bgtube.player

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Intent
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.bgtube.MainActivity
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/**
 * Keeps playback alive behind other apps and with the screen off. Media3 posts the notification and
 * moves the service in and out of the foreground as playback starts and pauses.
 */
@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    private val stopCommand = SessionCommand(COMMAND_STOP, Bundle.EMPTY)

    override fun onCreate() {
        super.onCreate()
        setMediaNotificationProvider(SwipeAwareNotificationProvider(this))
        val openScreen = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val stopButton = CommandButton.Builder(CommandButton.ICON_STOP)
            .setDisplayName("Stop")
            .setSessionCommand(stopCommand)
            .build()
        session = MediaSession.Builder(this, Playback.get(this).player)
            .setSessionActivity(openScreen)
            .setCustomLayout(listOf(stopButton))
            .setCallback(Commands())
            .build()
            // No controller binds to us, so the session is registered for the notification here.
            .also(::addSession)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        super.onStartCommand(intent, flags, startId)
        if (intent?.action == ACTION_BACKGROUND_AUDIO) {
            showLoading()
            if (Playback.foregroundStart.enteredForeground()) {
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf(startId)
            }
        }
        // A restart after process death would have nothing to play.
        return START_NOT_STICKY
    }

    override fun onUpdateNotification(session: MediaSession, startInForegroundRequired: Boolean) {
        // While loading there is nothing to play yet, and Media3 would drop the foreground; Android
        // 12+ then refuses to give it back to an app with no screen.
        if (!startInForegroundRequired && Playback.current?.controller?.isStartingAudio == true) return
        super.onUpdateNotification(session, startInForegroundRequired)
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

    /** Stands in until Media3 replaces it: same id and channel. */
    private fun showLoading() {
        val channel = DefaultMediaNotificationProvider.DEFAULT_CHANNEL_ID
        getSystemService(NotificationManager::class.java).createNotificationChannel(
            NotificationChannel(
                channel,
                getString(DefaultMediaNotificationProvider.DEFAULT_CHANNEL_NAME_RESOURCE_ID),
                NotificationManager.IMPORTANCE_LOW,
            ),
        )
        val notification = Notification.Builder(this, channel)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Loading audio…")
            .build()
        val id = DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(id, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK)
        } else {
            startForeground(id, notification)
        }
    }

    private fun endPlayback() {
        Playback.current?.controller?.stop()
        stopForeground(STOP_FOREGROUND_REMOVE)
        // A paused notification is no longer tied to the foreground, so it is removed by id too.
        getSystemService(NotificationManager::class.java)
            .cancel(DefaultMediaNotificationProvider.DEFAULT_NOTIFICATION_ID)
        stopSelf()
    }

    private inner class Commands : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
        ): MediaSession.ConnectionResult =
            MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(
                    MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS.buildUpon().add(stopCommand).build(),
                )
                .build()

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle,
        ): ListenableFuture<SessionResult> {
            if (customCommand.customAction == COMMAND_STOP) endPlayback()
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }

    companion object {
        const val ACTION_BACKGROUND_AUDIO = "com.bgtube.player.BACKGROUND_AUDIO"
        private const val COMMAND_STOP = "com.bgtube.player.STOP"
    }
}
