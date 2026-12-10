package com.bgtube.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.bgtube.StreamExtractor
import com.bgtube.player.ExoPlaybackEngine
import com.bgtube.player.NewPipeStreamExtractor
import com.bgtube.player.PlaybackEngine
import com.bgtube.player.PlaybackError
import com.bgtube.player.YouTubeUrlParser
import com.bgtube.player.toPlaybackError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Never holds stream URLs: UI state ends up in debuggers and logs. */
sealed interface PlayerStatus {
    data object Idle : PlayerStatus
    data object Loading : PlayerStatus
    data class Ready(val title: String) : PlayerStatus
    data class Failed(val error: PlaybackError) : PlayerStatus
}

data class PlayerUiState(val link: String = "", val status: PlayerStatus = PlayerStatus.Idle)

/** Survives rotation, so the engine does too; both are released when the screen is really gone. */
class PlayerViewModel(
    private val extractor: StreamExtractor,
    val engine: PlaybackEngine,
) : ViewModel() {
    private val _state = MutableStateFlow(PlayerUiState())
    val state: StateFlow<PlayerUiState> = _state.asStateFlow()

    private var resolving: Job? = null
    private var visible = true

    init {
        engine.onError = {
            engine.stop()
            setStatus(PlayerStatus.Failed(PlaybackError.PLAYBACK))
        }
    }

    fun onLinkChange(link: String) = _state.update { it.copy(link = link.take(MAX_LINK_LENGTH)) }

    /** A link handed in from outside the screen ([com.bgtube.PlayerLauncher]). */
    fun open(url: String) {
        onLinkChange(url)
        play()
    }

    fun play() {
        // Latest request wins; a slow earlier one must not replace it.
        resolving?.cancel()
        engine.stop()
        val link = _state.value.link
        val ref = YouTubeUrlParser.parse(link)
        if (ref == null) {
            setStatus(PlayerStatus.Failed(PlaybackError.INVALID_LINK))
            return
        }
        setStatus(PlayerStatus.Loading)
        resolving = viewModelScope.launch {
            try {
                val streams = extractor.resolve(ref.canonicalUrl)
                // Foreground only until M2: if the user left while loading, do not start sound.
                engine.load(streams, ref.startSeconds * 1000L, playWhenReady = visible)
                setStatus(PlayerStatus.Ready(streams.title))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setStatus(PlayerStatus.Failed(e.toPlaybackError()))
            }
        }
    }

    fun onScreenShown() {
        visible = true
    }

    fun onScreenHidden() {
        visible = false
        engine.pause()
    }

    override fun onCleared() {
        engine.onError = null
        engine.release()
    }

    private fun setStatus(status: PlayerStatus) = _state.update { it.copy(status = status) }

    companion object {
        // One over the parser's limit, so an oversized link is still rejected rather than truncated.
        private const val MAX_LINK_LENGTH = 2049

        val Factory = viewModelFactory {
            initializer {
                PlayerViewModel(NewPipeStreamExtractor(), ExoPlaybackEngine(this[APPLICATION_KEY]!!))
            }
        }
    }
}
