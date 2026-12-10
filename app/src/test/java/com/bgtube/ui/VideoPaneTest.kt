package com.bgtube.ui

import com.bgtube.player.PLAYBACK_SPEEDS
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoPaneTest {
    @Test
    fun namesTheQualityChoices() {
        assertEquals(listOf("Auto", "720p"), listOf(null, 720).map(::qualityLabel))
    }

    @Test
    fun offersTheRequestedSpeeds() {
        assertEquals(
            listOf("0.5x", "0.75x", "1x", "1.25x", "1.5x", "2x"),
            PLAYBACK_SPEEDS.map(::speedLabel),
        )
    }
}
