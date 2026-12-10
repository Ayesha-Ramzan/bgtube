package com.bgtube.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubePlaybackDetectorTest {
    private val yt = YouTubePlaybackDetector.YOUTUBE_PACKAGE

    private fun s(pkg: String, p: SessionPlayback, t: String? = null, a: String? = null) =
        SessionSnapshot(pkg, p, t, a)

    @Test fun playingYouTubeIsDetectedWithTitleAndChannel() {
        val r = YouTubePlaybackDetector.detect(listOf(s(yt, SessionPlayback.PLAYING, " Song ", "Chan")))
        assertEquals(DetectedVideo("Song", "Chan"), r)
    }

    @Test fun pausedIsNotPlaying() {
        assertNull(YouTubePlaybackDetector.detect(listOf(s(yt, SessionPlayback.PAUSED, "x", "y"))))
    }

    @Test fun stoppedIsNotPlaying() {
        assertNull(YouTubePlaybackDetector.detect(listOf(s(yt, SessionPlayback.STOPPED))))
    }

    @Test fun otherPackagePlayingIsIgnored() {
        assertNull(YouTubePlaybackDetector.detect(listOf(s("com.spotify.music", SessionPlayback.PLAYING, "x", "y"))))
    }

    @Test fun youTubeMusicIsNotYouTube() {
        assertNull(YouTubePlaybackDetector.detect(listOf(s("com.google.android.apps.youtube.music", SessionPlayback.PLAYING))))
    }

    @Test fun missingOrBlankMetadataStillCountsAsPlaying() {
        assertEquals(DetectedVideo(null, null), YouTubePlaybackDetector.detect(listOf(s(yt, SessionPlayback.PLAYING, "  ", null))))
    }

    @Test fun sessionRemovedMeansNotPlaying() {
        assertNull(YouTubePlaybackDetector.detect(emptyList()))
    }

    @Test fun pausedYouTubeNextToPlayingOtherAppIsNotPlaying() {
        val r = YouTubePlaybackDetector.detect(
            listOf(s("com.spotify.music", SessionPlayback.PLAYING), s(yt, SessionPlayback.PAUSED)),
        )
        assertNull(r)
    }
}
