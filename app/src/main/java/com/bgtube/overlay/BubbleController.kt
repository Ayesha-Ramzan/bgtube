package com.bgtube.overlay

import android.content.Context
import com.bgtube.PlayerLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/** Connects detection, the bubble window and the tap hand-off. Main thread only. */
internal class BubbleController(
    private val context: Context,
    private val launcher: PlayerLauncher,
    private val pauseYouTube: () -> Unit,
    private val onHandoff: () -> Unit,
    private val handoff: Handoff = Handoff(NewPipeVideoSearch()),
) {
    private val scope: CoroutineScope = MainScope()
    private val window = BubbleWindow(context, ::onTap)
    private var tap: Job? = null

    /** Kept through the hide delay, so a tap while buffering still knows the video. */
    private var lastSeen: DetectedVideo? = null

    fun start() {
        scope.launch(Dispatchers.Main.immediate) {
            YouTubePlaybackState.detected.collect { video -> if (video != null) lastSeen = video }
        }
        scope.launch(Dispatchers.Main.immediate) {
            YouTubePlaybackState.detected
                .bubbleVisibility { OverlayPermissionChecker.check(context).canShowBubble }
                .collect { visible -> if (visible) window.show() else window.hide() }
        }
    }

    fun stop() {
        scope.cancel()
        window.dispose()
    }

    fun onScreenChanged() = window.reposition()

    private fun onTap() {
        if (tap?.isActive == true) return
        val video = lastSeen ?: return
        tap = scope.launch {
            window.setBusy(true)
            when (val result = handoff.resolve(video)) {
                is HandoffResult.Open -> open(result.url)
                is HandoffResult.Refused -> window.showMessage(result.message)
            }
            window.setBusy(false)
        }
    }

    private fun open(url: String) {
        onHandoff()
        try {
            // Allowed from the background because we hold "draw over other apps".
            launcher.open(context, url)
        } catch (e: RuntimeException) {
            window.showMessage("Could not open BGTube.")
            return
        }
        pauseYouTube()
    }
}
