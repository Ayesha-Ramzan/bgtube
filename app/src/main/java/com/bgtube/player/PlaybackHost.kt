package com.bgtube.player

interface PlaybackHost {
    /** [fileUri] is a local file the service must stay allowed to read after the screen is closed. */
    fun start(fileUri: String? = null)

    /** Start with no screen in front. False when Android refuses. */
    fun startInForeground(): Boolean
    fun stop()
}
