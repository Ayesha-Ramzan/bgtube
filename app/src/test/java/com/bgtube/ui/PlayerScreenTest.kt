package com.bgtube.ui

import com.bgtube.player.PlaybackError
import com.bgtube.player.PlayerStatus
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerScreenTest {
    @Test
    fun stopIsEnabledWhileLoadingOrLoaded() {
        assertTrue(canStop(PlayerStatus.Loading))
        assertTrue(canStop(PlayerStatus.Ready("title")))
    }

    @Test
    fun stopIsDisabledWithNothingToStop() {
        assertFalse(canStop(PlayerStatus.Idle))
        assertFalse(canStop(PlayerStatus.Failed(PlaybackError.NETWORK)))
    }
}
