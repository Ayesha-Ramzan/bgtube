package com.bgtube.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OverlayPermissionsTest {
    private val cls = "com.bgtube.overlay.YouTubeListenerService"

    @Test fun bothGrantedAllowsBubble() {
        val p = OverlayPermissions(true, true)
        assertTrue(p.canShowBubble)
        assertTrue(p.missing.isEmpty())
    }

    @Test fun missingPermissionsAreListedInGuideOrder() {
        assertEquals(
            listOf(RequiredPermission.NOTIFICATION_ACCESS, RequiredPermission.DRAW_OVER_APPS),
            OverlayPermissions(false, false).missing,
        )
        assertEquals(listOf(RequiredPermission.DRAW_OVER_APPS), OverlayPermissions(true, false).missing)
        assertFalse(OverlayPermissions(false, true).canShowBubble)
    }

    @Test fun belowApi30UsesTheListenerListScreen() {
        // The detail action does not exist there: starting it throws ActivityNotFoundException.
        for (sdk in 26..29) {
            assertEquals(NotificationSettingsScreen.LIST, NotificationSettingsScreen.forSdk(sdk))
        }
    }

    @Test fun api30AndLaterUsesTheDetailScreen() {
        assertEquals(NotificationSettingsScreen.DETAIL, NotificationSettingsScreen.forSdk(30))
        assertEquals(NotificationSettingsScreen.DETAIL, NotificationSettingsScreen.forSdk(35))
    }

    @Test fun listenerFoundInEnabledList() {
        val s = "com.other/com.other.Svc:com.bgtube/$cls"
        assertTrue(NotificationAccess.isEnabled(s, "com.bgtube", cls))
    }

    @Test fun shortClassFormIsAccepted() {
        assertTrue(NotificationAccess.isEnabled("com.bgtube/.overlay.YouTubeListenerService", "com.bgtube", cls))
    }

    @Test fun nullEmptyOrOtherAppIsNotEnabled() {
        assertFalse(NotificationAccess.isEnabled(null, "com.bgtube", cls))
        assertFalse(NotificationAccess.isEnabled("", "com.bgtube", cls))
        assertFalse(NotificationAccess.isEnabled("com.other/$cls", "com.bgtube", cls))
        assertFalse(NotificationAccess.isEnabled("com.bgtube/com.bgtube.Other", "com.bgtube", cls))
    }
}
