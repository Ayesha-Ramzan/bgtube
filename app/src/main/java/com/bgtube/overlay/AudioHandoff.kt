package com.bgtube.overlay

import com.bgtube.AudioResult
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** The little we do to YouTube's session. */
internal interface YouTubeControls {
    fun reading(): SessionReading?
    fun pause()

    /** Plays again only if YouTube is still paused on [video]. */
    fun resume(video: DetectedVideo)

    /** Seeks and plays, only if YouTube is still on [video]. */
    fun resumeAt(video: DetectedVideo, positionMs: Long)
}

/** [com.bgtube.PlayerLauncher.playAudio] without the Context, so tests need no Android. */
internal fun interface AudioPlayer {
    fun play(link: suspend () -> String?, startPositionMs: () -> Long, onResult: (AudioResult) -> Unit)
}

/** What a "Play as audio" tap does. Main thread only. */
internal class AudioHandoff(
    private val resolve: suspend (DetectedVideo) -> HandoffResult,
    private val player: AudioPlayer,
    private val youTube: YouTubeControls,
    private val elapsedRealtime: () -> Long,
) {
    private val _phase = MutableStateFlow<OfferPhase>(OfferPhase.Idle)
    val phase: StateFlow<OfferPhase> = _phase.asStateFlow()

    fun tap(video: DetectedVideo) {
        if (_phase.value is OfferPhase.Working) return
        val atTap = youTube.reading()
            ?.takeIf { it.video == video }
            ?.position?.at(elapsedRealtime())
            ?: 0
        _phase.value = OfferPhase.Working(video)

        var refused: HandoffResult.Refused? = null
        // Loading our audio takes audio focus, which pauses YouTube before we know it will play.
        var loading = false
        val onResult: (AudioResult) -> Unit = { result ->
            _phase.value = when (result) {
                AudioResult.PLAYING -> {
                    youTube.pause()
                    OfferPhase.Idle
                }
                AudioResult.FAILED -> {
                    if (loading) youTube.resume(video)
                    OfferPhase.Failed(video, refused?.message ?: PLAY_FAILED)
                }
                AudioResult.CANCELLED -> OfferPhase.Idle
            }
        }
        try {
            player.play(
                link = {
                    when (val found = resolve(video)) {
                        is HandoffResult.Open -> found.url
                        is HandoffResult.Refused -> {
                            refused = found
                            null
                        }
                    }
                },
                startPositionMs = {
                    loading = true
                    startPositionMs(video, atTap, youTube.reading(), elapsedRealtime())
                },
                onResult = onResult,
            )
        } catch (e: RuntimeException) {
            onResult(AudioResult.FAILED)
        }
    }

    companion object {
        const val PLAY_FAILED = "Could not play this video as audio."
    }
}
