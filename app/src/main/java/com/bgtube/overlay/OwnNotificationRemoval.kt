package com.bgtube.overlay

import android.service.notification.NotificationListenerService

/** What to do when one of BGTube's own notifications leaves the shade. */
internal enum class RemovalAction {
    IGNORE,

    /** "Clear all": put it back. */
    REPOST,

    /** The user swiped exactly this one. */
    SWIPED,
}

internal fun removalAction(reason: Int): RemovalAction = when (reason) {
    NotificationListenerService.REASON_CANCEL_ALL -> RemovalAction.REPOST
    NotificationListenerService.REASON_CANCEL -> RemovalAction.SWIPED
    // Our own cancel (Stop, video over), the system, a snooze: leave it alone.
    else -> RemovalAction.IGNORE
}
