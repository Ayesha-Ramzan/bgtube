package com.bgtube.overlay

/**
 * Permission state the UI (player/ui) can render. [canShowBubble] is the single gate M5 must check:
 * without both permissions the bubble stays hidden and the UI must say why, never fail silently.
 */
data class OverlayPermissions(
    val notificationAccessGranted: Boolean,
    val drawOverAppsGranted: Boolean,
) {
    val canShowBubble: Boolean get() = notificationAccessGranted && drawOverAppsGranted

    /** Permissions still missing, in the order the user should be guided through them. */
    val missing: List<RequiredPermission>
        get() = buildList {
            if (!notificationAccessGranted) add(RequiredPermission.NOTIFICATION_ACCESS)
            if (!drawOverAppsGranted) add(RequiredPermission.DRAW_OVER_APPS)
        }
}

enum class RequiredPermission(val why: String) {
    NOTIFICATION_ACCESS(
        "Lets BGTube see whether the YouTube app is playing, and its title/channel. " +
            "Nothing from other apps is read, stored or sent anywhere.",
    ),
    DRAW_OVER_APPS("Lets BGTube show the floating icon on top of the YouTube app."),
}

/** Which system screen can grant notification access on a given Android version. */
enum class NotificationSettingsScreen {
    /** The list of all notification listeners (the only option before Android 11). */
    LIST,

    /** BGTube's own listener page, added in API 30. */
    DETAIL,
    ;

    companion object {
        fun forSdk(sdkInt: Int): NotificationSettingsScreen = if (sdkInt >= 30) DETAIL else LIST
    }
}

/** Pure parsing of the system's enabled-listeners string ("pkg/cls:pkg/cls"). */
object NotificationAccess {
    fun isEnabled(enabledListeners: String?, packageName: String, serviceClassName: String): Boolean {
        if (enabledListeners.isNullOrEmpty()) return false
        return enabledListeners.split(':').any { entry ->
            val (pkg, cls) = entry.split('/', limit = 2).let { it.getOrNull(0) to it.getOrNull(1) }
            // The system may store the class in short ".Foo" form.
            pkg == packageName && cls != null &&
                (cls == serviceClassName || (cls.startsWith('.') && packageName + cls == serviceClassName))
        }
    }
}
