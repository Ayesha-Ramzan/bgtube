package com.bgtube.overlay

/**
 * A session's PlaybackState position. It is only refreshed on changes (play, seek, speed), so while
 * playing the real position has moved on since [updatedAtMs] (elapsed-realtime clock).
 */
internal data class SessionPosition(
    val positionMs: Long,
    val updatedAtMs: Long,
    val speed: Float,
    val advancing: Boolean,
) {
    fun at(nowMs: Long): Long {
        // Negative is PlaybackState.PLAYBACK_POSITION_UNKNOWN.
        if (positionMs < 0) return 0
        // An unset update time would add the whole time since boot.
        if (!advancing || updatedAtMs <= 0) return positionMs
        val elapsedMs = (nowMs - updatedAtMs).coerceAtLeast(0)
        return (positionMs + (elapsedMs * speed).toLong()).coerceAtLeast(0)
    }
}

/** What YouTube's session says at one moment, playing or not. */
internal data class SessionReading(val video: DetectedVideo, val position: SessionPosition?)

/**
 * Where to continue [tapped]. YouTube keeps playing while we search, so the position is read again
 * just before loading; if it has moved on to another video by then, that position would be wrong.
 */
internal fun startPositionMs(
    tapped: DetectedVideo,
    positionAtTapMs: Long,
    current: SessionReading?,
    nowMs: Long,
): Long = if (current?.video == tapped) current.position?.at(nowMs) ?: 0 else positionAtTapMs
