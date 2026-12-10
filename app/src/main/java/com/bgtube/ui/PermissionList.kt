package com.bgtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.bgtube.overlay.OverlayPermissions
import com.bgtube.overlay.RequiredPermission

/** The card with the two permissions the floating icon needs. */
@Composable
internal fun PermissionList(permissions: OverlayPermissions, onGrant: (RequiredPermission) -> Unit) {
    Surface(
        Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text("Floating icon on YouTube", style = MaterialTheme.typography.titleSmall)
            RequiredPermission.entries.forEach { permission ->
                PermissionRow(permission, permission !in permissions.missing) { onGrant(permission) }
            }
        }
    }
}

@Composable
private fun PermissionRow(permission: RequiredPermission, allowed: Boolean, onGrant: () -> Unit) {
    // Shorter than RequiredPermission.why, which runs to several lines.
    val (name, why) = when (permission) {
        RequiredPermission.NOTIFICATION_ACCESS ->
            "Notification access" to "Reads only what the YouTube app is playing."
        RequiredPermission.DRAW_OVER_APPS ->
            "Display over other apps" to "Shows the icon on top of YouTube."
    }
    val secondary = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.bodyMedium)
                Text(
                    if (allowed) "Allowed" else "Not allowed",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondary,
                )
            }
            FilledTonalButton(
                onClick = onGrant,
                contentPadding = PaddingValues(horizontal = 12.dp),
                // White on the grey card, or the button would not be seen.
                colors = ButtonDefaults.filledTonalButtonColors(
                    containerColor = MaterialTheme.colorScheme.surface,
                ),
            ) {
                ButtonLabel(if (allowed) "Settings" else "Allow")
            }
        }
        Text(why, style = MaterialTheme.typography.bodySmall, color = secondary)
        if (permission == RequiredPermission.NOTIFICATION_ACCESS && !allowed) {
            // Android 13+ greys the switch out for apps installed from an APK file.
            Text(
                "Switch greyed out? App info > ⋮ menu > Allow restricted settings.",
                style = MaterialTheme.typography.bodySmall,
                color = secondary,
            )
        }
    }
}
