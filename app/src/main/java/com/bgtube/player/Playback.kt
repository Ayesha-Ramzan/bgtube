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
            try {
                context.startService(intent)
            } catch (e: IllegalStateException) {
                // Refused because the app is not in front; the next screen start tries again.
            }
        }

        override fun stop() {
            context.stopService(intent)
        }
    }

    companion object {
        private var instance: Playback? = null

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
