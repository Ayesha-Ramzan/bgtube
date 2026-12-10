package com.bgtube.overlay

import android.annotation.SuppressLint
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings

/** Thin Android glue around [OverlayPermissions]; decisions live in the pure classes. */
object OverlayPermissionChecker {

    fun check(context: Context): OverlayPermissions {
        val enabled = Settings.Secure.getString(context.contentResolver, "enabled_notification_listeners")
        return OverlayPermissions(
            notificationAccessGranted = NotificationAccess.isEnabled(
                enabled, context.packageName, YouTubeListenerService::class.java.name,
            ),
            drawOverAppsGranted = Settings.canDrawOverlays(context),
        )
    }

    /** Settings screen for the given permission. Start it with a NEW_TASK flag if not from an Activity. */
    fun settingsIntent(context: Context, permission: RequiredPermission): Intent = when (permission) {
        RequiredPermission.NOTIFICATION_ACCESS -> notificationAccessIntent(context)
        RequiredPermission.DRAW_OVER_APPS -> Intent(
            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
            Uri.parse("package:${context.packageName}"),
        )
    }

    // Lint cannot follow the SDK check through NotificationSettingsScreen.forSdk.
    @SuppressLint("InlinedApi")
    private fun notificationAccessIntent(context: Context): Intent =
        when (NotificationSettingsScreen.forSdk(Build.VERSION.SDK_INT)) {
            NotificationSettingsScreen.LIST -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
            NotificationSettingsScreen.DETAIL -> Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS)
                .putExtra(
                    Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                    ComponentName(context, YouTubeListenerService::class.java).flattenToString(),
                )
        }
}
