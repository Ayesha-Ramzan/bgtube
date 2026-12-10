package com.bgtube.player

import android.content.Context
import android.os.Bundle
import androidx.annotation.OptIn
import androidx.core.app.NotificationManagerCompat
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaNotification
import androidx.media3.session.MediaSession
import com.bgtube.EXTRA_ON_SWIPE
import com.google.common.collect.ImmutableList

/**
 * Media3's notification, with its "stop playback" delete intent set aside. Android fires that on
 * "Clear all" too, so the notification listener would repost a stopped player; it runs the intent
 * itself for a real swipe. Without notification access there is no listener, so nothing changes.
 */
@OptIn(UnstableApi::class)
internal class SwipeAwareNotificationProvider(private val context: Context) : MediaNotification.Provider {
    private val media3 = DefaultMediaNotificationProvider.Builder(context).build()

    override fun createNotification(
        mediaSession: MediaSession,
        customLayout: ImmutableList<CommandButton>,
        actionFactory: MediaNotification.ActionFactory,
        onNotificationChangedCallback: MediaNotification.Provider.Callback,
    ): MediaNotification = media3.createNotification(mediaSession, customLayout, actionFactory) {
        onNotificationChangedCallback.onNotificationChanged(setAside(it))
    }.let(::setAside)

    override fun handleCustomCommand(session: MediaSession, action: String, extras: Bundle): Boolean =
        media3.handleCustomCommand(session, action, extras)

    private fun setAside(media: MediaNotification): MediaNotification {
        if (context.packageName in NotificationManagerCompat.getEnabledListenerPackages(context)) {
            val notification = media.notification
            notification.extras.putParcelable(EXTRA_ON_SWIPE, notification.deleteIntent)
            notification.deleteIntent = null
        }
        return media
    }
}
