package com.bgtube.overlay

import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Test

class AudioOfferTest {
    private val video = DetectedVideo("Title", "Channel")
    private val other = DetectedVideo("Next", "Channel")

    @Test
    fun offeredOnlyWhileYouTubePlays() {
        assertEquals(OfferNotification.Offer("Title"), offerNotification(video, OfferPhase.Idle))
        assertEquals(OfferNotification.Hidden, offerNotification(null, OfferPhase.Idle))
    }

    @Test
    fun aSwipedOfferStaysAwayUntilAnotherVideo() {
        assertEquals(OfferNotification.Hidden, offerNotification(video, OfferPhase.Idle, swiped = video))
        assertEquals(OfferNotification.Offer("Next"), offerNotification(other, OfferPhase.Idle, swiped = video))
    }

    @Test
    fun loadingStaysUpWhenYouTubeLosesAudioFocus() {
        assertEquals(OfferNotification.Working("Title"), offerNotification(null, OfferPhase.Working(video)))
    }

    @Test
    fun theNotificationIsRemovedOnceYouTubeStaysStopped() = runBlocking {
        val detected = MutableStateFlow<DetectedVideo?>(video)
        val shown = Channel<OfferNotification>(Channel.UNLIMITED)
        val job = launch {
            offerNotifications(detected, MutableStateFlow(OfferPhase.Idle)).collect { shown.send(it) }
        }
        assertEquals(OfferNotification.Offer("Title"), shown.receive())

        detected.value = null

        assertEquals(OfferNotification.Hidden, withTimeout(5_000) { shown.receive() })
        job.cancel()
    }

    @Test
    fun failureBelongsToItsVideo() {
        val failed = OfferPhase.Failed(video, "Not found")

        assertEquals(OfferNotification.Failed("Title", "Not found"), offerNotification(video, failed))
        assertEquals(OfferNotification.Offer("Next"), offerNotification(other, failed))
        assertEquals(OfferNotification.Hidden, offerNotification(null, failed))
    }

    @Test
    fun positionMovesOnWithSpeedWhilePlaying() {
        val playing = SessionPosition(positionMs = 10_000, updatedAtMs = 1_000, speed = 1.5f, advancing = true)

        assertEquals(16_000, playing.at(nowMs = 5_000))
    }

    @Test
    fun positionStandsStillWhenPausedOrUntimed() {
        assertEquals(10_000, SessionPosition(10_000, 1_000, 1f, advancing = false).at(5_000))
        assertEquals(10_000, SessionPosition(10_000, 0, 1f, advancing = true).at(5_000))
    }

    @Test
    fun unknownPositionStartsAtZero() {
        assertEquals(0, SessionPosition(-1, 1_000, 1f, advancing = true).at(5_000))
        assertEquals(0, startPositionMs(video, 7_000, SessionReading(video, position = null), 5_000))
    }

    @Test
    fun positionIsReadAgainUnlessYouTubeMovedOn() {
        val later = SessionPosition(30_000, 1_000, 1f, advancing = true)

        assertEquals(32_000, startPositionMs(video, 7_000, SessionReading(video, later), 3_000))
        assertEquals(7_000, startPositionMs(video, 7_000, SessionReading(other, later), 3_000))
        assertEquals(7_000, startPositionMs(video, 7_000, null, 3_000))
    }
}
