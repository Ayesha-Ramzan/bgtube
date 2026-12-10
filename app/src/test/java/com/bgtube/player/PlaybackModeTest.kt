package com.bgtube.player

import com.bgtube.ResolvedStreams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PlaybackModeTest {
    private val adaptive = ResolvedStreams("t", "https://v", "https://a")

    @Test
    fun videoModeMergesTheSeparateVideoStream() {
        assertEquals("https://v", adaptive.separateVideoUrl(PlaybackMode.VIDEO))
    }

    @Test
    fun audioModeNeverFetchesTheVideoStream() {
        assertNull(adaptive.separateVideoUrl(PlaybackMode.AUDIO))
    }

    @Test
    fun muxedAndAudioOnlyVideosNeedNoSecondStream() {
        assertNull(ResolvedStreams("t", "https://m", "https://m").separateVideoUrl(PlaybackMode.VIDEO))
        assertNull(ResolvedStreams("t", null, "https://a").separateVideoUrl(PlaybackMode.VIDEO))
    }
}
