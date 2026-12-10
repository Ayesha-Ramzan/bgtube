package com.bgtube.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.bgtube.player.PlaybackMode
import com.bgtube.player.PlayerStatus

/** There is something to stop while a video loads or is loaded. */
fun canStop(status: PlayerStatus): Boolean =
    status == PlayerStatus.Loading || status is PlayerStatus.Ready

@Composable
internal fun Header(onOpenFile: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Text(
            "BGTube",
            Modifier.weight(1f),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
        )
        FilledTonalButton(onClick = onOpenFile) { ButtonLabel("Open file") }
    }
}

@Composable
internal fun LinkInput(
    link: String,
    canStop: Boolean,
    onLinkChange: (String) -> Unit,
    onPlay: () -> Unit,
    onStop: () -> Unit,
    onPaste: () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        OutlinedTextField(
            value = link,
            onValueChange = onLinkChange,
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
            // Equal shares of the row. The default side padding would clip the labels at 360 dp.
            val size = Modifier.weight(1f).height(48.dp)
            val padding = PaddingValues(horizontal = 4.dp)
            Button(onPlay, size, enabled = link.isNotBlank(), contentPadding = padding) {
                ButtonLabel("Play")
            }
            FilledTonalButton(onStop, size, enabled = canStop, contentPadding = padding) {
                ButtonLabel("Stop")
            }
            FilledTonalButton(onPaste, size, contentPadding = padding) { ButtonLabel("Paste") }
            FilledTonalButton({ onLinkChange("") }, size, contentPadding = padding) {
                ButtonLabel("Clear")
            }
        }
    }
}

@Composable
internal fun ButtonLabel(text: String) {
    Text(text, maxLines = 1, softWrap = false)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ModeSwitch(selected: PlaybackMode, onSelect: (PlaybackMode) -> Unit) {
    val colors = MaterialTheme.colorScheme
    SingleChoiceSegmentedButtonRow(Modifier.fillMaxWidth()) {
        PlaybackMode.entries.forEachIndexed { index, mode ->
            SegmentedButton(
                selected = selected == mode,
                onClick = { onSelect(mode) },
                shape = SegmentedButtonDefaults.itemShape(index, PlaybackMode.entries.size),
                colors = SegmentedButtonDefaults.colors(
                    activeContainerColor = colors.onSurface,
                    activeContentColor = colors.surface,
                    activeBorderColor = colors.onSurface,
                    inactiveContainerColor = colors.surface,
                    inactiveContentColor = colors.onSurface,
                    inactiveBorderColor = colors.onSurface,
                ),
                // No check mark: the filled half already says which one is on.
                icon = {},
            ) {
                ButtonLabel(if (mode == PlaybackMode.VIDEO) "Video" else "Audio only")
            }
        }
    }
}
