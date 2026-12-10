package com.bgtube.ui

import androidx.activity.compose.BackHandler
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.bgtube.overlay.OverlayPermissions
import com.bgtube.overlay.RequiredPermission
import com.bgtube.player.PlaybackError
import com.bgtube.player.PlaybackMode
import com.bgtube.player.PlayerController
import com.bgtube.player.PlayerStatus

@Composable
fun PlayerScreen(
    controller: PlayerController,
    player: Player,
    permissions: OverlayPermissions,
    onGrant: (RequiredPermission) -> Unit,
) {
    val state by controller.state.collectAsState()
    val clipboard = LocalClipboardManager.current
    // Outside the branches below, so the page is where it was after leaving fullscreen.
    val scroll = rememberScrollState()

    var fullscreenRequested by rememberSaveable { mutableStateOf(false) }
    val available = canFullscreen(state.status, state.mode)
    val fullscreen = fullscreenRequested && available
    // Otherwise the next video would jump into fullscreen on its own.
    LaunchedEffect(available) { if (!available) fullscreenRequested = false }
    BackHandler(enabled = fullscreen) { fullscreenRequested = false }
    if (fullscreen) FullscreenWindow()

    Surface(
        Modifier.fillMaxSize(),
        color = if (fullscreen) Color.Black else MaterialTheme.colorScheme.surface,
    ) {
        // The video keeps its place in this column in both layouts: a new view would drop frames.
        Column(
            if (fullscreen) {
                Modifier.fillMaxSize()
            } else {
                Modifier.safeDrawingPadding().verticalScroll(scroll).padding(16.dp)
            },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!fullscreen) {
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
            }
            when (val status = state.status) {
                PlayerStatus.Idle -> Unit
                PlayerStatus.Loading -> CircularProgressIndicator()
                is PlayerStatus.Failed -> Text(status.error.message(), color = MaterialTheme.colorScheme.error)
                is PlayerStatus.Ready -> {
                    VideoSurface(
                        player,
                        audioOnly = state.mode == PlaybackMode.AUDIO,
                        fullscreen = fullscreen,
                        onFullscreen = { fullscreenRequested = it },
                        modifier = if (fullscreen) {
                            Modifier.fillMaxSize()
                        } else {
                            Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                        },
                    )
                    if (!fullscreen) Text(status.title, style = MaterialTheme.typography.titleMedium)
                }
            }
            if (!fullscreen) PermissionList(permissions, onGrant)
        }
    }
}

@Composable
private fun PermissionList(permissions: OverlayPermissions, onGrant: (RequiredPermission) -> Unit) {
    Text("For the floating icon on YouTube", style = MaterialTheme.typography.titleSmall)
    RequiredPermission.entries.forEach { permission ->
        val allowed = permission !in permissions.missing
        val name = when (permission) {
            RequiredPermission.NOTIFICATION_ACCESS -> "Notification access"
            RequiredPermission.DRAW_OVER_APPS -> "Display over other apps"
        }
        Text(
            "$name: ${if (allowed) "Allowed" else "Not allowed"}",
            color = if (allowed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        Text(permission.why, style = MaterialTheme.typography.bodySmall)
        if (permission == RequiredPermission.NOTIFICATION_ACCESS && !allowed) {
            // Android 13+ greys the switch out for apps installed from an APK file.
            Text(
                "If the switch is greyed out: App info > menu (three dots) > Allow restricted settings.",
                style = MaterialTheme.typography.bodySmall,
            )
        }
        OutlinedButton(onClick = { onGrant(permission) }) {
            Text(if (allowed) "Open settings" else "Allow ${name.lowercase()}")
        }
    }
}

/** Media3's view brings the play/pause, seek and fullscreen controls. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(
    player: Player,
    audioOnly: Boolean,
    fullscreen: Boolean,
    onFullscreen: (Boolean) -> Unit,
    modifier: Modifier,
) {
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
            // A listener is what makes the button appear, so audio mode removes it.
            if (audioOnly) {
                view.setControllerOnFullScreenModeChangedListener(null)
            } else {
                view.setFullscreenButtonClickListener { onFullscreen(it) }
            }
            // The back button leaves fullscreen without a click; the icon has to follow.
            view.setFullscreenButtonState(fullscreen)
        },
        onRelease = { it.player = null },
        modifier = modifier,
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
