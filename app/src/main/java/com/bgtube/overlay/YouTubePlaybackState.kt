package com.bgtube.overlay

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/**
 * Process-wide observable result of detection; M5's bubble service collects [detected].
 * null = YouTube is not playing (or the listener is not connected / permission missing).
 */
object YouTubePlaybackState {
    private val _detected = MutableStateFlow<DetectedVideo?>(null)
    val detected: StateFlow<DetectedVideo?> = _detected

    internal fun update(sessions: List<SessionSnapshot>) {
        _detected.value = YouTubePlaybackDetector.detect(sessions)
    }

    internal fun clear() {
        _detected.value = null
    }
}
