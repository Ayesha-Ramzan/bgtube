package com.bgtube.overlay

import com.bgtube.AudioResult
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioHandoffTest {
    private val video = DetectedVideo("Title", "Channel")

    private class FakeYouTube(var reading: SessionReading?) : YouTubeControls {
        var pauses = 0
        var resumes = 0
        override fun reading() = reading
        override fun pause() { pauses++ }
        override fun resume(video: DetectedVideo) { resumes++ }
        override fun resumeAt(video: DetectedVideo, positionMs: Long) = Unit
    }

    private class FakePlayer : AudioPlayer {
        var requests = 0
        lateinit var link: suspend () -> String?
        lateinit var position: () -> Long
        lateinit var result: (AudioResult) -> Unit
        override fun play(link: suspend () -> String?, startPositionMs: () -> Long, onResult: (AudioResult) -> Unit) {
            requests++
            this.link = link
            position = startPositionMs
            result = onResult
        }
    }

    private var now = 2_000L
    private val youTube = FakeYouTube(
        SessionReading(video, SessionPosition(10_000, 1_000, 1f, advancing = true)),
    )
    private val player = FakePlayer()
    private var found: HandoffResult = HandoffResult.Open("https://youtu.be/dQw4w9WgXcQ")
    private val handoff = AudioHandoff({ found }, player, youTube) { now }

    @Test
    fun startsAtYouTubesPositionAndPausesItOnceWePlay() {
        handoff.tap(video)
        assertEquals(OfferPhase.Working(video), handoff.phase.value)
        assertEquals("https://youtu.be/dQw4w9WgXcQ", runBlocking { player.link() })
        now = 5_000

        assertEquals(14_000, player.position())
        assertEquals(0, youTube.pauses)
        player.result(AudioResult.PLAYING)

        assertEquals(1, youTube.pauses)
        assertEquals(OfferPhase.Idle, handoff.phase.value)
    }

    @Test
    fun notFoundSaysWhyAndLeavesYouTubeAlone() {
        found = HandoffResult.Refused.NO_MATCH
        handoff.tap(video)

        assertEquals(null, runBlocking { player.link() })
        player.result(AudioResult.FAILED)

        assertEquals(OfferPhase.Failed(video, HandoffResult.Refused.NO_MATCH.message), handoff.phase.value)
        assertEquals(0, youTube.pauses)
        assertEquals(0, youTube.resumes)
    }

    @Test
    fun aFailureAfterLoadingStartedResumesYouTube() {
        handoff.tap(video)
        player.position()

        player.result(AudioResult.FAILED)

        assertEquals(1, youTube.resumes)
        assertEquals(OfferPhase.Failed(video, AudioHandoff.PLAY_FAILED), handoff.phase.value)
    }

    @Test
    fun cancellingGoesBackToTheOffer() {
        handoff.tap(video)
        player.position()

        player.result(AudioResult.CANCELLED)

        assertEquals(OfferPhase.Idle, handoff.phase.value)
        assertEquals(0, youTube.resumes)
    }

    @Test
    fun aSecondTapWhileWorkingIsIgnored() {
        handoff.tap(video)
        handoff.tap(video)

        assertEquals(1, player.requests)
    }
}
