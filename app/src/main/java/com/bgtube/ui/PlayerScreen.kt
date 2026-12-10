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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.ui.PlayerView
import com.bgtube.player.ExoPlaybackEngine
import com.bgtube.player.PlaybackError

@Composable
fun PlayerScreen(viewModel: PlayerViewModel) {
    val state by viewModel.state.collectAsState()
    val clipboard = LocalClipboardManager.current

    Surface(Modifier.fillMaxSize()) {
        Column(
            Modifier.safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            OutlinedTextField(
                value = state.link,
                onValueChange = viewModel::onLinkChange,
                label = { Text("YouTube link") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(onClick = {
                    clipboard.getText()?.let { viewModel.onLinkChange(it.text.trim()) }
                }) { Text("Paste") }
                TextButton(onClick = { viewModel.onLinkChange("") }) { Text("Clear") }
                Button(onClick = viewModel::play, enabled = state.link.isNotBlank()) { Text("Play") }
            }
            when (val status = state.status) {
                PlayerStatus.Idle -> Unit
                PlayerStatus.Loading -> CircularProgressIndicator()
                is PlayerStatus.Failed -> Text(status.error.message(), color = MaterialTheme.colorScheme.error)
                is PlayerStatus.Ready -> {
                    val engine = viewModel.engine
                    if (engine is ExoPlaybackEngine) VideoSurface(engine.player)
                    Text(status.title, style = MaterialTheme.typography.titleMedium)
                }
            }
        }
    }
}

/** Media3's view brings the play/pause and seek controls. */
@OptIn(UnstableApi::class)
@Composable
private fun VideoSurface(player: Player) {
    AndroidView(
        factory = { context ->
            PlayerView(context).apply {
                this.player = player
                keepScreenOn = true
                setShowNextButton(false)
                setShowPreviousButton(false)
            }
        },
        onRelease = { it.player = null },
        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f),
    )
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
}
