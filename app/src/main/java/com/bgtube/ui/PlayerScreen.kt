package com.bgtube.ui

import android.content.ActivityNotFoundException
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import com.bgtube.overlay.OverlayPermissions
import com.bgtube.overlay.RequiredPermission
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
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            if (!fullscreen) {
                Header(onOpenFile = {
                    try {
                        pickFile.launch(arrayOf("video/*", "audio/*"))
                    } catch (e: ActivityNotFoundException) {
                        Toast.makeText(context, "This phone has no file picker.", Toast.LENGTH_LONG).show()
                    }
                })
                LinkInput(
                    link = state.link,
                    canStop = canStop(state.status),
                    onLinkChange = controller::onLinkChange,
                    onPlay = controller::play,
                    onStop = controller::stop,
                    onPaste = { clipboard.getText()?.let { controller.onLinkChange(it.text.trim()) } },
                )
                ModeSwitch(state.mode, controller::setMode)
            }
            when (val status = state.status) {
                PlayerStatus.Idle -> Unit
                PlayerStatus.Loading -> CircularProgressIndicator(
                    Modifier.align(Alignment.CenterHorizontally),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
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
