package com.bgtube.overlay

import android.service.notification.NotificationListenerService
import org.junit.Assert.assertEquals
import org.junit.Test

class OwnNotificationRemovalTest {
    @Test
    fun clearAllIsUndone() {
        assertEquals(RemovalAction.REPOST, removalAction(NotificationListenerService.REASON_CANCEL_ALL))
    }

    @Test
    fun aSwipeIsRespected() {
        assertEquals(RemovalAction.SWIPED, removalAction(NotificationListenerService.REASON_CANCEL))
    }

    @Test
    fun ourOwnCancelIsLeftAlone() {
        assertEquals(RemovalAction.IGNORE, removalAction(NotificationListenerService.REASON_APP_CANCEL))
    }
}
