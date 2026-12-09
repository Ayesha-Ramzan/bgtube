package com.bgtube

import android.content.Context

/**
 * The only way the overlay module hands a detected video to the player module.
 * Overlay depends on this interface, never on player/ internals; player provides the implementation (M1).
 */
interface PlayerLauncher {
    /** Opens [url] (any YouTube link form) in BGTube's player. */
    fun open(context: Context, url: String)
}
