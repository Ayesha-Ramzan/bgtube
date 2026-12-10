package com.bgtube.player

import com.bgtube.ResolvedStreams

interface PlaybackEngine {
    var onError: (() -> Unit)?

    /** Fires again after every rebuffer. */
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
