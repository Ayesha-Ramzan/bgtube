package com.bgtube.overlay

import android.service.notification.NotificationListenerService

internal enum class RemovalAction {
    IGNORE,

    /** "Clear all": put it back. */
    REPOST,

    SWIPED,
}

internal fun removalAction(reason: Int): RemovalAction = when (reason) {
    NotificationListenerService.REASON_CANCEL_ALL -> RemovalAction.REPOST
    NotificationListenerService.REASON_CANCEL -> RemovalAction.SWIPED
    // Our own cancel (Stop, video over), the system, a snooze: leave it alone.
    else -> RemovalAction.IGNORE
}
