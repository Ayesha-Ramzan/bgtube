package com.bgtube

import android.app.Application
import com.bgtube.overlay.OverlayWiring
import com.bgtube.player.BgTubePlayerLauncher

/** Process entry point and the one place that wires modules to each other's interfaces. */
class App : Application() {
    override fun onCreate() {
        super.onCreate()
        OverlayWiring.playerLauncher = BgTubePlayerLauncher
    }
}
