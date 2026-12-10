package com.bgtube.player

import android.content.Context
import android.content.Intent
import androidx.media3.common.Player
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel

/** The one player of the process, shared by the screen and [PlaybackService]. Main thread only. */
class Playback private constructor(context: Context) {
    private val scope: CoroutineScope = MainScope()
    private val engine = ExoPlaybackEngine(context)

    val player: Player get() = engine.player

    val controller = PlayerController(NewPipeStreamExtractor(), engine, ServiceHost(context), scope)

    private class ServiceHost(private val context: Context) : PlaybackHost {
        private val intent get() = Intent(context, PlaybackService::class.java)

        override fun start() {
            foregroundStart.started()
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                // Refused because the app is not in front; the next screen start tries again.
            }
        }

        override fun startInForeground(): Boolean {
            foregroundStart.foregroundRequested()
            return try {
                context.startForegroundService(intent.setAction(PlaybackService.ACTION_BACKGROUND_AUDIO))
                true
            } catch (e: IllegalStateException) {
                // Android 12+ refuses when the start no longer counts as the user's action.
                foregroundStart.refused()
                false
            }
        }

        override fun stop() {
            if (foregroundStart.requestStop()) context.stopService(intent)
        }
    }

    companion object {
        private var instance: Playback? = null

        /** Outlives [release]: it tracks the service, not the player. */
        val foregroundStart = ForegroundStartGate()

        /** The existing instance, for callers that must not create a new player. */
        val current: Playback? get() = instance

        fun get(context: Context): Playback =
            instance ?: Playback(context.applicationContext).also { instance = it }

        fun release() {
            instance?.run {
                controller.close()
                scope.cancel()
            }
            instance = null
        }
    }
}
