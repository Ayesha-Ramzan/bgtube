package com.bgtube

import android.content.Context

/**
 * The only way the overlay module hands a detected video to the player module.
 * Overlay depends on this interface, never on player/ internals; player provides the implementation (M1).
 */
interface PlayerLauncher {
    /** Opens [url] (any YouTube link form) in BGTube's player. */
    fun open(context: Context, url: String)

    /**
     * Plays a video as audio without opening a screen. Call on the main thread. Android 12+ only lets
     * the playback service start from the background directly after a user action or in a few exempt
     * cases (such as drawing over other apps); when it refuses, the result is [AudioResult.FAILED].
     *
     * [link] runs once that service is on its way, so a slow search cannot lose the permission to
     * start it; null means there is nothing to play. [startPositionMs] is asked just before loading.
     * [onResult] is called exactly once, on the main thread.
     */
    fun playAudio(
        context: Context,
        link: suspend () -> String?,
        startPositionMs: () -> Long,
        onResult: (AudioResult) -> Unit,
    )

    /** What the latest [playAudio] is doing now; null once it failed, was stopped or was replaced. */
    fun backgroundAudio(): BackgroundAudio?

    /** Stops it. Does nothing when [backgroundAudio] is null, so nothing else is ever stopped. */
    fun stopBackgroundAudio()
}

data class BackgroundAudio(
    val positionMs: Long,
    /** Paused on purpose, not just by another app taking the audio focus. */
    val pausedByUser: Boolean,
)

enum class AudioResult {
    /** The audio is loaded and playing. */
    PLAYING,
    FAILED,

    /** The user stopped it or chose something else first. */
    CANCELLED,
}
