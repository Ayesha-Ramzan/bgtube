package com.bgtube.overlay

/**
 * PlaybackState only refreshes its position on play, seek or speed changes, so a playing one is
 * extrapolated from [updatedAtMs] (elapsed-realtime clock).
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

internal data class SessionReading(val video: DetectedVideo, val position: SessionPosition?)

/** YouTube plays on while we search, so read again, unless it has moved to another video. */
internal fun startPositionMs(
    tapped: DetectedVideo,
    positionAtTapMs: Long,
    current: SessionReading?,
    nowMs: Long,
): Long = if (current?.video == tapped) current.position?.at(nowMs) ?: 0 else positionAtTapMs
