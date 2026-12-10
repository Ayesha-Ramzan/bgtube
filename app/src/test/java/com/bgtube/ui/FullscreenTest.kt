package com.bgtube.ui

import com.bgtube.player.PlaybackError
import com.bgtube.player.PlaybackMode
import com.bgtube.player.PlayerStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FullscreenTest {
    @Test
    fun aLoadedVideoCanFillTheScreen() {
        assertTrue(canFullscreen(PlayerStatus.Ready("title"), PlaybackMode.VIDEO))
    }

    @Test
    fun audioModeHasNothingToFill() {
        assertFalse(canFullscreen(PlayerStatus.Ready("title"), PlaybackMode.AUDIO))
    }

    @Test
    fun withoutALoadedVideoThereIsNoFullscreen() {
        listOf(PlayerStatus.Idle, PlayerStatus.Loading, PlayerStatus.Failed(PlaybackError.NETWORK)).forEach {
            assertFalse(canFullscreen(it, PlaybackMode.VIDEO))
        }
    }
}
