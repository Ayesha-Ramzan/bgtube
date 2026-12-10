package com.bgtube.overlay

data class OverlayPermissions(
    val notificationAccessGranted: Boolean,
    val drawOverAppsGranted: Boolean,
) {
    val canShowBubble: Boolean get() = notificationAccessGranted && drawOverAppsGranted

    /** In the order the user should be guided through them. */
    val missing: List<RequiredPermission>
        get() = buildList {
            if (!notificationAccessGranted) add(RequiredPermission.NOTIFICATION_ACCESS)
            if (!drawOverAppsGranted) add(RequiredPermission.DRAW_OVER_APPS)
        }
}

enum class RequiredPermission { NOTIFICATION_ACCESS, DRAW_OVER_APPS }

enum class NotificationSettingsScreen {
    LIST,

    /** BGTube's own listener page; Android 11 added it. */
    DETAIL,
    ;

    companion object {
        fun forSdk(sdkInt: Int): NotificationSettingsScreen = if (sdkInt >= 30) DETAIL else LIST
    }
}

/** Parses the system's enabled-listeners string ("pkg/cls:pkg/cls"). */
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
