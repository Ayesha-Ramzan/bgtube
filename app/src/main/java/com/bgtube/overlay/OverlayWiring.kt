package com.bgtube.overlay

import com.bgtube.PlayerLauncher

/** Set by `App.onCreate`, so overlay needs no player/ imports. */
object OverlayWiring {
    lateinit var playerLauncher: PlayerLauncher
}
