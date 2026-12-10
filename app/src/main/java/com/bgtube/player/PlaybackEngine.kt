package com.bgtube.player

import com.bgtube.ResolvedStreams

/** What the screen needs from a media player; tests use a fake, the app uses [ExoPlaybackEngine]. */
interface PlaybackEngine {
    /** Called when a loaded stream fails to play (expired URL, no decoder, network lost). */
    var onError: (() -> Unit)?

    fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean)
    fun pause()
    fun stop()
    fun release()
}
