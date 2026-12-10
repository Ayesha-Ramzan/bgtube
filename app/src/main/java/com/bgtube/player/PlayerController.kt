package com.bgtube.player

import com.bgtube.AudioResult
import com.bgtube.BackgroundAudio
import com.bgtube.ResolvedStreams
import com.bgtube.StreamExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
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

data class PlayerState(
    val link: String = "",
    val status: PlayerStatus = PlayerStatus.Idle,
    val mode: PlaybackMode = PlaybackMode.VIDEO,
)

/** What keeps the process alive and shows the notification while something is loaded. */
interface PlaybackHost {
    fun start()

    /** Start with no screen in front. False when Android refuses. */
    fun startInForeground(): Boolean
    fun stop()
}

/**
 * Playback state and decisions. It belongs to the process, not to a screen, so the video keeps
 * playing when the screen is gone. Main thread only.
 */
class PlayerController(
    private val extractor: StreamExtractor,
    private val engine: PlaybackEngine,
    private val host: PlaybackHost,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var resolving: Job? = null
    private var streams: ResolvedStreams? = null
    private var visible = true
    private var audioRequest: ((AudioResult) -> Unit)? = null

    /** What is loading or loaded came from [playAudioInBackground]. */
    private var fromBackground = false

    /** A background request is still loading; the service must stay in the foreground meanwhile. */
    val isStartingAudio: Boolean get() = audioRequest != null

    init {
        engine.onReady = { answerAudio(AudioResult.PLAYING) }
        engine.onError = {
            answerAudio(AudioResult.FAILED)
            unload()
            setStatus(PlayerStatus.Failed(PlaybackError.PLAYBACK))
            host.stop()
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
        unload()
        val ref = YouTubeUrlParser.parse(_state.value.link)
        if (ref == null) {
            setStatus(PlayerStatus.Failed(PlaybackError.INVALID_LINK))
            host.stop()
            return
        }
        setStatus(PlayerStatus.Loading)
        // Started now, while the user is on the screen: Android refuses it from the background.
        host.start()
        resolving = scope.launch {
            try {
                val resolved = extractor.resolve(ref.canonicalUrl)
                streams = resolved
                // Left while loading: wait for a tap on the notification instead of starting
                // sound (and a foreground service) from the background.
                engine.load(resolved, ref.startSeconds * 1000L, visible, _state.value.mode)
                setStatus(PlayerStatus.Ready(resolved.title))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setStatus(PlayerStatus.Failed(e.toPlaybackError()))
                host.stop()
            }
        }
    }

    /**
     * Audio mode with no screen. Unlike [play] it starts sound while hidden, because the user just
     * asked for it from a notification. See [com.bgtube.PlayerLauncher.playAudio].
     */
    fun playAudioInBackground(
        link: suspend () -> String?,
        startPositionMs: () -> Long,
        onResult: (AudioResult) -> Unit,
    ) {
        unload()
        _state.update { it.copy(status = PlayerStatus.Loading, mode = PlaybackMode.AUDIO) }
        audioRequest = onResult
        fromBackground = true
        // Before searching: the tap only permits a service start for a few seconds.
        if (!host.startInForeground()) {
            endAudio(PlayerStatus.Idle)
            return
        }
        resolving = scope.launch {
            try {
                val ref = link()?.let(YouTubeUrlParser::parse)
                if (ref == null) {
                    endAudio(PlayerStatus.Idle)
                    return@launch
                }
                onLinkChange(ref.canonicalUrl)
                val resolved = extractor.resolve(ref.canonicalUrl)
                streams = resolved
                engine.load(resolved, startPositionMs(), true, _state.value.mode)
                setStatus(PlayerStatus.Ready(resolved.title))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                endAudio(PlayerStatus.Failed(e.toPlaybackError()))
            }
        }
    }

    fun backgroundAudio(): BackgroundAudio? =
        if (fromBackground) BackgroundAudio(engine.positionMs, engine.pausedByUser) else null

    fun stopBackgroundAudio() {
        if (fromBackground) stop()
    }

    fun setMode(mode: PlaybackMode) {
        if (mode == _state.value.mode) return
        _state.update { it.copy(mode = mode) }
        // Nothing loaded yet: the next load picks the mode up.
        val current = streams ?: return
        engine.load(current, engine.positionMs, engine.playWhenReady, mode)
    }

    fun stop() {
        unload()
        setStatus(PlayerStatus.Idle)
        host.stop()
    }

    fun onScreenShown() {
        visible = true
        // Android stops the service of a long-paused background app; bring the notification back.
        val status = _state.value.status
        if (status is PlayerStatus.Ready || status == PlayerStatus.Loading) host.start()
    }

    fun onScreenHidden() {
        visible = false
    }

    /** The app was swiped away. This controller is not usable afterwards. */
    fun close() {
        fromBackground = false
        resolving?.cancel()
        streams = null
        engine.onError = null
        engine.onReady = null
        engine.release()
        answerAudio(AudioResult.CANCELLED)
    }

    private fun unload() {
        fromBackground = false
        resolving?.cancel()
        streams = null
        engine.stop()
        answerAudio(AudioResult.CANCELLED)
    }

    private fun endAudio(status: PlayerStatus) {
        fromBackground = false
        setStatus(status)
        host.stop()
        answerAudio(AudioResult.FAILED)
    }

    private fun answerAudio(result: AudioResult) {
        val answer = audioRequest ?: return
        audioRequest = null
        answer(result)
    }

    private fun setStatus(status: PlayerStatus) = _state.update { it.copy(status = status) }

    private companion object {
        // One over the parser's limit, so an oversized link is still rejected rather than truncated.
        const val MAX_LINK_LENGTH = 2049
    }
}
