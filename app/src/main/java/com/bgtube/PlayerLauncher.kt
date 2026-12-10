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
     * Plays a video as audio without opening a screen. Call on the main thread, directly from a user
     * action: only then may Android start the playback service from the background.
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
}

/**
 * Notification extra holding the PendingIntent to run when the user swipes that notification away.
 * Used instead of `deleteIntent`, which Android also fires for "Clear all".
 */
const val EXTRA_ON_SWIPE = "com.bgtube.ON_SWIPE"

enum class AudioResult {
    /** The audio is loaded and playing. */
    PLAYING,
    FAILED,

    /** The user stopped it or chose something else first. */
    CANCELLED,
}
