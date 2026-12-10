package com.bgtube.overlay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VideoMatcherTest {
    private val video = DetectedVideo(title = "My Song", channel = "The Band")

    private fun candidate(title: String = "My Song", channel: String? = "The Band", url: String = "u1") =
        SearchCandidate(title, channel, url)

    @Test fun exactTitleAndChannelMatches() {
        val results = listOf(candidate(title = "Other", url = "u0"), candidate())
        assertEquals("u1", VideoMatcher.match(video, results)?.url)
    }

    @Test fun caseAndSpacingAreIgnored() {
        val result = candidate(title = " my   SONG ", channel = "the band")
        assertEquals(result, VideoMatcher.match(video, listOf(result)))
    }

    @Test fun wrongChannelIsRefused() {
        assertNull(VideoMatcher.match(video, listOf(candidate(channel = "Cover Artist"))))
        assertNull(VideoMatcher.match(video, listOf(candidate(channel = null))))
    }

    @Test fun similarTitleIsRefused() {
        assertNull(VideoMatcher.match(video, listOf(candidate(title = "My Song (Live)"))))
        assertNull(VideoMatcher.match(video.copy(title = "C"), listOf(candidate(title = "C++"))))
    }

    @Test fun noResultsIsRefused() {
        assertNull(VideoMatcher.match(video, emptyList()))
    }

    @Test fun missingTitleOrChannelIsRefused() {
        assertNull(VideoMatcher.match(video.copy(title = null), listOf(candidate())))
        assertNull(VideoMatcher.match(video.copy(channel = null), listOf(candidate())))
    }

    @Test fun twoDifferentVideosWithTheSameNamesAreRefused() {
        assertNull(VideoMatcher.match(video, listOf(candidate(url = "u1"), candidate(url = "u2"))))
    }

    @Test fun theSameVideoListedTwiceStillMatches() {
        assertEquals("u1", VideoMatcher.match(video, listOf(candidate(), candidate()))?.url)
    }
}
