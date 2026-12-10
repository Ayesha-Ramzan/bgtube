package com.bgtube.ui

import androidx.annotation.OptIn
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.bgtube.overlay.RequiredPermission
import com.bgtube.player.PlaybackError
import com.bgtube.player.PlaybackMode
import com.bgtube.player.PlayerController
import com.bgtube.player.PlayerStatus

@Composable
fun PlayerScreen(
    controller: PlayerController,
    player: Player,
    missingPermissions: List<RequiredPermission>,
    onGrant: (RequiredPermission) -> Unit,
    autoPlay: Boolean,
    onAutoPlayChange: (Boolean) -> Unit,
    usageAccessGranted: Boolean,
    onGrantUsageAccess: () -> Unit,
) {
    val state by controller.state.collectAsState()
    val clipboard = LocalClipboardManager.current

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.link,
                onValueChange = controller::onLinkChange,
                label = { Text("YouTube link") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    clipboard.getText()?.let { controller.onLinkChange(it.text.trim()) }
                }) { Text("Paste") }
                TextButton(onClick = { controller.onLinkChange("") }) { Text("Clear") }
                Button(onClick = controller::play, enabled = state.link.isNotBlank()) { Text("Play") }
                if (state.status == PlayerStatus.Loading || state.status is PlayerStatus.Ready) {
                    TextButton(onClick = controller::stop) { Text("Stop") }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PlaybackMode.entries.forEach { mode ->
                    FilterChip(
                        selected = state.mode == mode,
                        onClick = { controller.setMode(mode) },
                        label = { Text(if (mode == PlaybackMode.VIDEO) "Video" else "Audio only") },
                    )
                }
            }
            when (val status = state.status) {
                PlayerStatus.Idle -> Unit
                PlayerStatus.Loading -> CircularProgressIndicator()
                is PlayerStatus.Failed -> Text(status.error.message(), color = MaterialTheme.colorScheme.error)
                is PlayerStatus.Ready -> {
                    VideoSurface(player, audioOnly = state.mode == PlaybackMode.AUDIO)
                    Text(status.title, style = MaterialTheme.typography.titleMedium)
                }
            }
            AutoPlaySwitch(autoPlay, onAutoPlayChange, usageAccessGranted, onGrantUsageAccess)
            if (missingPermissions.isNotEmpty()) PermissionList(missingPermissions, onGrant)
        }
    }
}

@Composable
private fun AutoPlaySwitch(
    checked: Boolean,
    onChange: (Boolean) -> Unit,
    usageAccessGranted: Boolean,
    onGrantUsageAccess: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text("Auto background play", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall)
        Switch(checked = checked, onCheckedChange = onChange)
    }
    Text(
        "When you leave YouTube while a video plays, BGTube continues it as audio, and hands it " +
            "back when you return. While this is on, the title and channel of what you watch are " +
            "searched on YouTube. Needs notification access and Usage access (to see when you leave " +
            "YouTube). Android 12 and newer may also need display over other apps.",
        style = MaterialTheme.typography.bodySmall,
    )
    if (!usageAccessGranted) {
        if (checked) {
            Text(
                "Not working yet: Usage access is missing.",
                color = MaterialTheme.colorScheme.error,
                style = MaterialTheme.typography.bodySmall,
            )
        }
        OutlinedButton(onClick = onGrantUsageAccess) { Text("Allow Usage access") }
    }
}

@Composable
private fun PermissionList(missing: List<RequiredPermission>, onGrant: (RequiredPermission) -> Unit) {
    Text("For the floating icon on YouTube", style = MaterialTheme.typography.titleSmall)
    missing.forEach { permission ->
        Text(permission.why, style = MaterialTheme.typography.bodySmall)
        if (permission == RequiredPermission.NOTIFICATION_ACCESS) {
            // Android 13+ greys the switch out for apps installed from an APK file.
            Text(
                "If the switch is greyed out: App info > menu (three dots) > Allow restricted settings.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        OutlinedButton(onClick = { onGrant(permission) }) {
            Text(
                when (permission) {
                    RequiredPermission.NOTIFICATION_ACCESS -> "Allow notification access"
                    RequiredPermission.DRAW_OVER_APPS -> "Allow display over other apps"
                },
            )
        }
    }
}

/** Media3's view brings the play/pause and seek controls. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(player: Player, audioOnly: Boolean) {
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                this.player = player
                setShowNextButton(false)
                setShowPreviousButton(false)
            }
        },
        update = { view ->
            // Without a picture there is nothing to keep the screen on or hide the controls for.
            view.keepScreenOn = !audioOnly
            view.controllerHideOnTouch = !audioOnly
            view.controllerShowTimeoutMs = if (audioOnly) 0 else CONTROLS_TIMEOUT_MS
            if (audioOnly) view.showController()
        },
        onRelease = { it.player = null },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
    )
}

private const val CONTROLS_TIMEOUT_MS = 5_000

private fun PlaybackError.message(): String = when (this) {
    PlaybackError.INVALID_LINK -> "That is not a YouTube video link."
    PlaybackError.AGE_RESTRICTED -> "This video is age-restricted and cannot be played."
    PlaybackError.PRIVATE -> "This video is private."
    PlaybackError.GEO_BLOCKED -> "This video is not available in your country."
    PlaybackError.PAID -> "This video needs a paid membership."
    PlaybackError.UNAVAILABLE -> "This video is unavailable."
    PlaybackError.LIVE -> "Live streams are not supported yet."
    PlaybackError.BLOCKED -> "YouTube is blocking requests from this network. Try again later."
    PlaybackError.NETWORK -> "No connection. Check your internet and try again."
    PlaybackError.TIMEOUT -> "YouTube took too long to answer. Try again."
    PlaybackError.EXTRACTION -> "Could not read this video. The app may need an update."
    PlaybackError.PLAYBACK -> "Playback failed. Press Play to try again."
}
