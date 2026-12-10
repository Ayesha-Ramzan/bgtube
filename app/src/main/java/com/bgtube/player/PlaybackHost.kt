package com.bgtube.player

/** What keeps the process alive and shows the notification while something is loaded. */
interface PlaybackHost {
    /** [fileUri] is a local file the service must stay allowed to read after the screen is closed. */
    fun start(fileUri: String? = null)

    /** Start with no screen in front. False when Android refuses. */
    fun startInForeground(): Boolean
    fun stop()
}
