package com.bgtube.player

import com.bgtube.ResolvedStreams

/** What [PlayerController] needs from a media player; tests use a fake, the app uses [ExoPlaybackEngine]. */
interface PlaybackEngine {
    /** Called when a loaded stream fails to play (expired URL, no decoder, network lost). */
    var onError: (() -> Unit)?

    /** Called each time enough is buffered to play. */
    var onReady: (() -> Unit)?

    val positionMs: Long

    /** The user's intent: stays true while audio focus is only lost for a moment. */
    val playWhenReady: Boolean

    fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean, mode: PlaybackMode)

    /** Stays in force across later [load] calls. */
    fun setSpeed(speed: Float)
    fun stop()
    fun release()
}
