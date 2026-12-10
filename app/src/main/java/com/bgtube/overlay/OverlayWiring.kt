package com.bgtube.overlay

import com.bgtube.PlayerLauncher

/**
 * Set by `App.onCreate`, which always runs before the system creates our listener service. Keeps
 * overlay free of player/ imports.
 */
object OverlayWiring {
    lateinit var playerLauncher: PlayerLauncher
}
