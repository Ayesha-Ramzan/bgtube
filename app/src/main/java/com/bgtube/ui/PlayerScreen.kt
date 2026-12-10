package com.bgtube.ui

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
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
    val context = LocalContext.current
    // The system picker grants access to the one chosen file, so no storage permission is needed.
    val pickFile = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) controller.openFile(uri.toString())
    }
    // Outside the branches below, so the page is where it was after leaving fullscreen.
    val scroll = rememberScrollState()

    var fullscreenRequested by rememberSaveable { mutableStateOf(false) }
    val available = canFullscreen(state.status, state.mode)
    val fullscreen = fullscreenRequested && available
    // Otherwise the next video would jump into fullscreen on its own.
    LaunchedEffect(available) { if (!available) fullscreenRequested = false }
    BackHandler(enabled = fullscreen) { fullscreenRequested = false }
    if (fullscreen) FullscreenWindow()

    var lockRequested by rememberSaveable { mutableStateOf(false) }
    val loaded = state.status is PlayerStatus.Ready
    val locked = lockRequested && loaded
    LaunchedEffect(loaded) { if (!loaded) lockRequested = false }
    // Declared after the fullscreen handler, so it wins: back does nothing while locked.
    BackHandler(enabled = locked) {}

    Surface(
        Modifier.fillMaxSize(),
        color = if (fullscreen) Color.Black else MaterialTheme.colorScheme.surface,
    ) {
        // The video keeps its place in this column in both layouts: a new view would drop frames.
        Column(
            if (fullscreen) {
                // The window reaches under the camera cutout; the controls must not.
                Modifier.fillMaxSize().displayCutoutPadding()
            } else {
                Modifier.safeDrawingPadding().verticalScroll(scroll).padding(16.dp)
            },
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!fullscreen) {
                val colors = MaterialTheme.colorScheme
                OutlinedTextField(
                    value = state.link,
                    onValueChange = controller::onLinkChange,
                    label = { Text("YouTube link") },
                    singleLine = true,
                    // Neutral when focused: red is kept for the primary action.
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = colors.onSurface,
                        focusedLabelColor = colors.onSurface,
                        cursorColor = colors.onSurface,
                    ),
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(onClick = controller::play, enabled = state.link.isNotBlank()) { Text("Play") }
                    FilledTonalButton(onClick = {
                        clipboard.getText()?.let { controller.onLinkChange(it.text.trim()) }
                    }) { Text("Paste") }
                    FilledTonalButton(onClick = { controller.onLinkChange("") }) { Text("Clear") }
                }
                // A second row: all five do not fit across a narrow phone.
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = {
                        try {
                            pickFile.launch(arrayOf("video/*", "audio/*"))
                        } catch (e: ActivityNotFoundException) {
                            Toast.makeText(context, "This phone has no file picker.", Toast.LENGTH_LONG).show()
                        }
                    }) { Text("Open file") }
                    if (state.status == PlayerStatus.Loading || state.status is PlayerStatus.Ready) {
                        FilledTonalButton(onClick = controller::stop) { Text("Stop") }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PlaybackMode.entries.forEach { mode ->
                        FilterChip(
                            selected = state.mode == mode,
                            onClick = { controller.setMode(mode) },
                            label = { Text(if (mode == PlaybackMode.VIDEO) "Video" else "Audio only") },
                            colors = FilterChipDefaults.filterChipColors(
                                containerColor = colors.secondaryContainer,
                                labelColor = colors.onSurface,
                                selectedContainerColor = colors.onSurface,
                                selectedLabelColor = colors.surface,
                            ),
                            border = null,
                        )
                    }
                }
            }
            when (val status = state.status) {
                PlayerStatus.Idle -> Unit
                PlayerStatus.Loading ->
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurfaceVariant)
                is PlayerStatus.Failed -> Text(status.error.message(), color = MaterialTheme.colorScheme.error)
                is PlayerStatus.Ready -> {
                    VideoPane(
                        player,
                        audioOnly = state.mode == PlaybackMode.AUDIO,
                        fullscreen = fullscreen,
                        onFullscreen = { fullscreenRequested = it },
                        locked = locked,
                        onLock = { lockRequested = it },
                        speed = state.speed,
                        onSpeed = controller::setSpeed,
                        qualities = state.qualities,
                        quality = state.quality,
                        onQuality = controller::setQuality,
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
        Surface(
            Modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.secondaryContainer,
        ) {
            val secondary = MaterialTheme.colorScheme.onSurfaceVariant
            Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.titleSmall)
                Text(
                    if (allowed) "Allowed" else "Not allowed",
                    style = MaterialTheme.typography.labelMedium,
                    color = secondary,
                )
                Text(permission.why, style = MaterialTheme.typography.bodySmall, color = secondary)
                if (permission == RequiredPermission.NOTIFICATION_ACCESS && !allowed) {
                    // Android 13+ greys the switch out for apps installed from an APK file.
                    Text(
                        "If the switch is greyed out: App info > menu (three dots) > Allow restricted settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = secondary,
                    )
                }
                FilledTonalButton(
                    onClick = { onGrant(permission) },
                    // White on the grey card, or the button would not be seen.
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                    ),
                ) {
                    Text(if (allowed) "Open settings" else "Allow ${name.lowercase()}")
                }
            }
        }
    }
}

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
    PlaybackError.FILE_UNAVAILABLE -> "Cannot read this file. Open or share it again."
    PlaybackError.FILE_UNSUPPORTED -> "This file cannot be played. Its format is not supported or it is damaged."
}
