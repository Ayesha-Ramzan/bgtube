package com.bgtube.ui

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.platform.LocalContext
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import com.bgtube.player.PlaybackMode
import com.bgtube.player.PlayerStatus

/** Only a loaded picture can fill the screen; a new link, an error or audio mode leaves fullscreen. */
fun canFullscreen(status: PlayerStatus, mode: PlaybackMode): Boolean =
    status is PlayerStatus.Ready && mode == PlaybackMode.VIDEO

/** Landscape without system bars for as long as this is in the composition. */
@Composable
fun FullscreenWindow() {
    val activity = LocalContext.current as? Activity ?: return
    DisposableEffect(activity) {
        val bars = WindowCompat.getInsetsController(activity.window, activity.window.decorView)
        // Either landscape side, whichever way the phone is held.
        activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
        bars.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
        bars.hide(WindowInsetsCompat.Type.systemBars())
        onDispose {
            activity.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            bars.show(WindowInsetsCompat.Type.systemBars())
        }
    }
}
