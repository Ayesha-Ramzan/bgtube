package com.bgtube.overlay

import android.content.Context
import android.os.SystemClock
import com.bgtube.PlayerLauncher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Connects detection, the "Play as audio" notification and its tap. It needs notification access
 * only, not "draw over other apps". Main thread only.
 */
internal class AudioOfferController(
    context: Context,
    launcher: PlayerLauncher,
    youTube: YouTubeControls,
    private val onHandoff: () -> Unit,
    handoff: Handoff = Handoff(NewPipeVideoSearch()),
) {
    private val scope: CoroutineScope = MainScope()
    private val notification = AudioOfferNotification(context)
    private val audio = AudioHandoff(
        resolve = handoff::resolve,
        player = { link, position, onResult -> launcher.playAudio(context, link, position, onResult) },
        youTube = youTube,
        elapsedRealtime = SystemClock::elapsedRealtime,
    )

    /** Kept through the hide delay, like the bubble's. */
    private var lastSeen: DetectedVideo? = null

    fun start() {
        PlayAudioReceiver.onTap = {
            lastSeen?.let {
                onHandoff()
                audio.tap(it)
            }
        }
        scope.launch(Dispatchers.Main.immediate) {
            YouTubePlaybackState.detected.collect { video -> if (video != null) lastSeen = video }
        }
        scope.launch(Dispatchers.Main.immediate) {
            offerNotifications(YouTubePlaybackState.detected, audio.phase).collect(notification::show)
        }
    }

    fun stop() {
        PlayAudioReceiver.onTap = null
        scope.cancel()
        notification.show(OfferNotification.Hidden)
    }
}
