package com.bgtube.player

import com.bgtube.AudioResult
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
    val speed: Float = 1f,
    /** What the loaded video offers, highest first. */
    val qualities: List<Int> = emptyList(),
    /** Null is Auto. Each new video starts there. */
    val quality: Int? = null,
)

val PLAYBACK_SPEEDS = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f)

/** What keeps the process alive and shows the notification while something is loaded. */
interface PlaybackHost {
    /** [fileUri] is a local file the service must stay allowed to read after the screen is closed. */
    fun start(fileUri: String? = null)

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
    private val files: LocalFiles,
) {
    private val _state = MutableStateFlow(PlayerState())
    val state: StateFlow<PlayerState> = _state.asStateFlow()

    private var resolving: Job? = null
    private var streams: ResolvedStreams? = null
    private var visible = true
    private var playingFile = false
    private var audioRequest: ((AudioResult) -> Unit)? = null

    /** A background request is still loading; the service must stay in the foreground meanwhile. */
    val isStartingAudio: Boolean get() = audioRequest != null

    init {
        engine.onReady = { answerAudio(AudioResult.PLAYING) }
        engine.onError = {
            answerAudio(AudioResult.FAILED)
            val error = if (playingFile) PlaybackError.FILE_UNSUPPORTED else PlaybackError.PLAYBACK
            unload()
            setStatus(PlayerStatus.Failed(error))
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
                // Left while loading: wait for a tap on the notification instead of starting
                // sound (and a foreground service) from the background.
                loadResolved(resolved, ref.startSeconds * 1000L, visible)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setStatus(PlayerStatus.Failed(e.toPlaybackError()))
                host.stop()
            }
        }
    }

    /** A file picked or shared by the user: same player, one stream that holds sound and picture. */
    fun openFile(uri: String) {
        unload()
        if (!isContentUri(uri)) {
            setStatus(PlayerStatus.Failed(PlaybackError.FILE_UNAVAILABLE))
            host.stop()
            return
        }
        playingFile = true
        setStatus(PlayerStatus.Loading)
        host.start(uri)
        resolving = scope.launch {
            try {
                val title = files.title(uri)
                loadResolved(ResolvedStreams(title, videoUrl = uri, audioUrl = uri), 0L, visible)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                setStatus(PlayerStatus.Failed(PlaybackError.FILE_UNAVAILABLE))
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
                loadResolved(resolved, startPositionMs(), true)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                endAudio(PlayerStatus.Failed(e.toPlaybackError()))
            }
        }
    }

    fun setMode(mode: PlaybackMode) {
        if (mode == _state.value.mode) return
        _state.update { it.copy(mode = mode) }
        // Nothing loaded yet: the next load picks the mode up.
        val current = streams ?: return
        reload(current.at(_state.value.quality, mode))
    }

    /** Null is Auto. Position and play state are kept. */
    fun setQuality(quality: Int?) {
        val before = _state.value
        if (quality != null && quality !in before.qualities) return
        _state.update { it.copy(quality = quality) }
        val current = streams ?: return
        val next = current.at(quality, before.mode)
        // The same streams (audio mode, or Auto already is this one) would only rebuffer.
        if (next != current.at(before.quality, before.mode)) reload(next)
    }

    private fun reload(next: ResolvedStreams) =
        engine.load(next, engine.positionMs, engine.playWhenReady, _state.value.mode)

    private fun loadResolved(resolved: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean) {
        streams = resolved
        _state.update { it.copy(qualities = resolved.qualities.map { choice -> choice.height }) }
        engine.load(resolved, startPositionMs, playWhenReady, _state.value.mode)
        setStatus(PlayerStatus.Ready(resolved.title))
    }

    fun setSpeed(speed: Float) {
        if (speed !in PLAYBACK_SPEEDS) return
        _state.update { it.copy(speed = speed) }
        engine.setSpeed(speed)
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
        resolving?.cancel()
        streams = null
        engine.onError = null
        engine.onReady = null
        engine.release()
        answerAudio(AudioResult.CANCELLED)
    }

    private fun unload() {
        resolving?.cancel()
        streams = null
        playingFile = false
        _state.update { it.copy(qualities = emptyList(), quality = null) }
        engine.stop()
        answerAudio(AudioResult.CANCELLED)
    }

    private fun endAudio(status: PlayerStatus) {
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
