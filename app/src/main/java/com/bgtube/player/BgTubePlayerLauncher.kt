package com.bgtube.player

import android.content.Context
import android.content.Intent
import com.bgtube.AudioResult
import com.bgtube.MainActivity
import com.bgtube.PlayerLauncher

/**
 * Opens BGTube's player screen. The link travels unvalidated on purpose: [MainActivity] is exported,
 * so the receiving side must parse it anyway and can show the user why a bad link was refused.
 */
object BgTubePlayerLauncher : PlayerLauncher {
    const val EXTRA_URL = "com.bgtube.player.URL"

    override fun open(context: Context, url: String) {
        context.startActivity(
            Intent(context, MainActivity::class.java)
                .putExtra(EXTRA_URL, url)
                // NEW_TASK: callers may be services. CLEAR_TOP|SINGLE_TOP reuse a running screen.
                .addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP,
                ),
        )
    }

    override fun playAudio(
        context: Context,
        link: suspend () -> String?,
        startPositionMs: () -> Long,
        onResult: (AudioResult) -> Unit,
    ) = Playback.get(context).controller.playAudioInBackground(link, startPositionMs, onResult)

    // current, not get: asking must not create a player.
    override fun backgroundAudio() = Playback.current?.controller?.backgroundAudio()

    override fun stopBackgroundAudio() {
        Playback.current?.controller?.stopBackgroundAudio()
    }
}
