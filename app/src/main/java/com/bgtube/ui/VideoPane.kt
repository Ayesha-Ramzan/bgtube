package com.bgtube.ui

import android.view.View
import androidx.annotation.OptIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.DefaultTimeBar
import androidx.media3.ui.PlayerView
import com.bgtube.player.PLAYBACK_SPEEDS

fun speedLabel(speed: Float): String = "${speed.toString().removeSuffix(".0")}x"

fun qualityLabel(quality: Int?): String = if (quality == null) "Auto" else "${quality}p"

/**
 * The video with its controls, the same in the page and in fullscreen. Media3's view brings
 * play/pause, the seek bar and the fullscreen button; 10 s back and forward, speed and lock sit on
 * top of it.
 */
@OptIn(UnstableApi::class)
@Composable
fun VideoPane(
    player: Player,
    audioOnly: Boolean,
    fullscreen: Boolean,
    onFullscreen: (Boolean) -> Unit,
    locked: Boolean,
    onLock: (Boolean) -> Unit,
    speed: Float,
    onSpeed: (Float) -> Unit,
    qualities: List<Int>,
    quality: Int?,
    onQuality: (Int?) -> Unit,
    modifier: Modifier,
) {
    var controlsVisible by remember { mutableStateOf(false) }
    var playerView by remember { mutableStateOf<PlayerView?>(null) }
    var speedMenuOpen by remember { mutableStateOf(false) }
    var qualityMenuOpen by remember { mutableStateOf(false) }

    Box(modifier) {
        AndroidView(
            factory = { context ->
                PlayerView(context).apply {
                    // Before the player is set, or the first appearance of the controls is missed.
                    setControllerVisibilityListener(
                        PlayerView.ControllerVisibilityListener { controlsVisible = it == View.VISIBLE },
                    )
                    this.player = player
                    setShowNextButton(false)
                    setShowPreviousButton(false)
                    // Media3 drops these two on a small player, so ours below replace them.
                    setShowRewindButton(false)
                    setShowFastForwardButton(false)
                    playerView = this
                    // The same red as the app; Media3's default bar is white.
                    findViewById<DefaultTimeBar>(androidx.media3.ui.R.id.exo_progress)?.apply {
                        setPlayedColor(SEEK_BAR_COLOR)
                        setScrubberColor(SEEK_BAR_COLOR)
                    }
                    // Media3's gear has its own speed list; one speed picker is enough.
                    findViewById<View>(androidx.media3.ui.R.id.exo_settings)?.visibility = View.GONE
                }
            },
            update = { view ->
                view.useController = !locked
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
            modifier = Modifier.fillMaxSize(),
        )
        if (locked) {
            // Swallows every touch, so neither the video nor the page under it reacts.
            Box(
                Modifier.matchParentSize().pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) awaitPointerEvent().changes.forEach { it.consume() }
                    }
                },
            )
            OverlayButton("Unlock", Modifier.align(Alignment.TopEnd).padding(8.dp)) { onLock(false) }
        } else if (controlsVisible || speedMenuOpen || qualityMenuOpen) {
            // Either side of Media3's play button.
            Row(Modifier.align(Alignment.Center), horizontalArrangement = Arrangement.spacedBy(112.dp)) {
                OverlayButton("-10s") {
                    player.seekBack()
                    playerView?.showController() // Restarts the hide timer, as Media3's buttons do.
                }
                OverlayButton("+10s") {
                    player.seekForward()
                    playerView?.showController()
                }
            }
            // An open menu keeps the row: Media3 hides its controls after a few seconds.
            Row(
                Modifier.align(Alignment.TopEnd).padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!audioOnly && qualities.isNotEmpty()) {
                    Picker(
                        choices = listOf(null) + qualities,
                        selected = quality,
                        label = ::qualityLabel,
                        open = qualityMenuOpen,
                        onOpen = { qualityMenuOpen = it },
                        onPick = onQuality,
                    )
                }
                Picker(
                    choices = PLAYBACK_SPEEDS,
                    selected = speed,
                    label = ::speedLabel,
                    open = speedMenuOpen,
                    onOpen = { speedMenuOpen = it },
                    onPick = onSpeed,
                )
                OverlayButton("Lock") { onLock(true) }
            }
        }
    }
}

@Composable
private fun <T> Picker(
    choices: List<T>,
    selected: T,
    label: (T) -> String,
    open: Boolean,
    onOpen: (Boolean) -> Unit,
    onPick: (T) -> Unit,
) {
    Box {
        OverlayButton(label(selected)) { onOpen(true) }
        DropdownMenu(expanded = open, onDismissRequest = { onOpen(false) }) {
            choices.forEach { choice ->
                DropdownMenuItem(
                    text = { Text(label(choice) + if (choice == selected) "  ✓" else "") },
                    onClick = {
                        onOpen(false)
                        onPick(choice)
                    },
                )
            }
        }
    }
}

/** Readable on any picture. */
@Composable
private fun OverlayButton(label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    TextButton(onClick, modifier.background(Color.Black.copy(alpha = 0.6f))) {
        Text(label, color = Color.White)
    }
}

private const val CONTROLS_TIMEOUT_MS = 5_000
private const val SEEK_BAR_COLOR = 0xFFFF0000.toInt()
