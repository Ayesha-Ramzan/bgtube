package com.bgtube.overlay

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.graphics.drawable.Icon

/** Not exported: only our own notification can reach it. */
class PlayAudioReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val tap = onTap
        // The process was restarted and nothing is listening yet: drop the stale notification.
        if (tap == null) AudioOfferNotification(context).show(OfferNotification.Hidden) else tap()
    }

    internal companion object {
        var onTap: (() -> Unit)? = null
    }
}

/** Draws [OfferNotification]; all decisions are made before it gets here. */
internal class AudioOfferNotification(private val context: Context) {
    private val manager = context.getSystemService(NotificationManager::class.java)

    fun show(state: OfferNotification) {
        when (state) {
            OfferNotification.Hidden -> manager.cancel(ID)
            is OfferNotification.Offer -> post(state.title, "Continue it in BGTube", canPlay = true)
            is OfferNotification.Working -> post(state.title, "Getting the audio…", canPlay = false)
            is OfferNotification.Failed -> post(state.title, state.message, canPlay = true)
        }
    }

    private fun post(title: String?, text: String, canPlay: Boolean) {
        manager.createNotificationChannel(
            // Low: it appears with every video, so it must never make a sound or pop up.
            NotificationChannel(CHANNEL, "Play as audio", NotificationManager.IMPORTANCE_LOW),
        )
        val builder = Notification.Builder(context, CHANNEL)
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(title ?: "YouTube is playing")
            .setContentText(text)
            .setStyle(Notification.BigTextStyle().bigText(text))
            .setOnlyAlertOnce(true)
            .setShowWhen(false)
        if (canPlay) {
            val tap = PendingIntent.getBroadcast(
                context,
                0,
                Intent(context, PlayAudioReceiver::class.java).addFlags(Intent.FLAG_RECEIVER_FOREGROUND),
                PendingIntent.FLAG_IMMUTABLE,
            )
            val icon = Icon.createWithResource(context, android.R.drawable.ic_media_play)
            builder.addAction(Notification.Action.Builder(icon, "Play as audio", tap).build())
        }
        try {
            // Without POST_NOTIFICATIONS (Android 13+) this is dropped; the app asks on first open.
            manager.notify(ID, builder.build())
        } catch (e: SecurityException) {
            // Some vendor builds throw instead of dropping it.
        }
    }

    private companion object {
        const val CHANNEL = "play_as_audio"
        // Clear of Media3's playback notification id (1001).
        const val ID = 2001
    }
}
