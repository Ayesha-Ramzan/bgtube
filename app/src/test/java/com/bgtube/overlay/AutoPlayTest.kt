package com.bgtube.overlay

import com.bgtube.AudioResult
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoPlayTest {
    private val video = DetectedVideo("Title", "Channel")
    private val playing = YouTubeActivity.Playing(video)
    private val stopped = YouTubeActivity.Stopped
    private val machine = AutoPlayMachine()

    private fun watching() {
        machine.front(true, 1_000)
        machine.playback(playing, 2_000)
    }

    private fun takenOver() {
        watching()
        machine.front(false, 10_000)
        machine.playback(stopped, 10_200)
        assertEquals(AutoAction.TakeOver(video), machine.confirm())
    }

    private fun holding() {
        takenOver()
        machine.result(AudioResult.PLAYING)
    }

    @Test
    fun leaveThenPauseTakesOver() {
        watching()
        assertNull(machine.front(false, 10_000))
        assertEquals(AutoAction.ConfirmSoon, machine.playback(stopped, 10_500))
        assertEquals(AutoAction.TakeOver(video), machine.confirm())
    }

    @Test
    fun pauseSeenBeforeTheLeaveTakesOverToo() {
        watching()
        assertNull(machine.playback(stopped, 9_950))
        assertEquals(AutoAction.ConfirmSoon, machine.front(false, 10_000))
        assertEquals(AutoAction.TakeOver(video), machine.confirm())
    }

    @Test
    fun pausingInYouTubeDoesNothingEvenIfTheUserLeavesLater() {
        watching()
        assertNull(machine.playback(stopped, 5_000))
        assertNull(machine.front(false, 7_000))
        assertNull(machine.confirm())
    }

    @Test
    fun youTubePlayingOnByItselfIsLeftAlone() {
        watching()
        assertNull(machine.front(false, 10_000))
        assertNull(machine.confirm())
        // Picture-in-picture closed a while later.
        assertNull(machine.playback(stopped, 20_000))
    }

    @Test
    fun aPauseAndResumeWhileLeavingCancels() {
        watching()
        machine.front(false, 10_000)
        machine.playback(stopped, 10_100)
        assertNull(machine.playback(playing, 10_400))
        assertNull(machine.confirm())
    }

    @Test
    fun bufferingIsNotAStop() {
        watching()
        assertNull(machine.playback(YouTubeActivity.Between, 6_000))
        machine.front(false, 10_000)
        assertEquals(AutoAction.ConfirmSoon, machine.playback(stopped, 10_100))
    }

    @Test
    fun aVideoThatNeverPlayedInFrontIsNotTakenOver() {
        machine.playback(playing, 1_000)
        assertNull(machine.front(false, 2_000))
        assertNull(machine.playback(stopped, 2_100))
    }

    @Test
    fun returningBeforeTheConfirmationDoesNothing() {
        watching()
        machine.front(false, 10_000)
        machine.playback(stopped, 10_100)
        assertNull(machine.front(true, 10_300))
        assertNull(machine.confirm())
    }

    @Test
    fun returningWhileOursPlaysHandsBackOnce() {
        holding()
        assertEquals(AutoAction.HandBack(video), machine.front(true, 60_000))
        assertNull(machine.front(true, 60_500))
    }

    @Test
    fun returningWhileStillLoadingAborts() {
        takenOver()
        assertEquals(AutoAction.Abort(video), machine.front(true, 11_000))
        machine.result(AudioResult.PLAYING)
        assertNull(machine.front(false, 20_000))
    }

    @Test
    fun youTubeResumingBehindAnotherAppReleasesOurs() {
        holding()
        assertEquals(AutoAction.Release, machine.playback(playing, 30_000))
    }

    @Test
    fun youTubeResumingOnReturnStillHandsBack() {
        holding()
        assertEquals(AutoAction.HandBack(video), machine.front(true, 60_000))
        assertNull(machine.playback(playing, 60_100))
    }

    @Test
    fun aFailedStartLeavesNothingToHandBack() {
        takenOver()
        machine.result(AudioResult.FAILED)
        assertNull(machine.front(true, 20_000))
    }

    @Test
    fun theBubbleOrNotificationHandoffIsNotALeave() {
        watching()
        machine.manualHandoff(9_000)
        machine.front(false, 9_500)
        assertNull(machine.playback(stopped, 9_600))
        assertNull(machine.confirm())
    }

    @Test
    fun theForegroundIsWatchedOnlyWhileItMatters() {
        assertFalse(machine.needsForeground(0))
        watching()
        assertTrue(machine.needsForeground(3_000))
        machine.playback(stopped, 4_000)
        assertTrue(machine.needsForeground(5_000))
        assertFalse(machine.needsForeground(20_000))
    }

    @Test
    fun activityTellsBufferingFromStopped() {
        fun session(state: SessionPlayback, pkg: String = YouTubePlaybackDetector.YOUTUBE_PACKAGE) =
            SessionSnapshot(pkg, state, "Title", "Channel")

        assertEquals(playing, youTubeActivity(listOf(session(SessionPlayback.PLAYING))))
        assertEquals(YouTubeActivity.Between, youTubeActivity(listOf(session(SessionPlayback.OTHER))))
        assertEquals(stopped, youTubeActivity(listOf(session(SessionPlayback.PAUSED))))
        assertEquals(stopped, youTubeActivity(listOf(session(SessionPlayback.OTHER, "other.app"))))
    }

    @Test
    fun movingBetweenYouTubeScreensStaysInFront() {
        val tracker = ForegroundTracker()
        val events = listOf(
            ActivityEvent("Watch", ActivityChange.RESUMED, 1),
            ActivityEvent("Watch", ActivityChange.LEFT, 2),
            ActivityEvent("Settings", ActivityChange.RESUMED, 3),
            ActivityEvent("Watch", ActivityChange.LEFT, 4),
        )
        tracker.apply(events)
        assertTrue(tracker.inFront)

        tracker.apply(listOf(ActivityEvent("Settings", ActivityChange.LEFT, 9)))
        assertFalse(tracker.inFront)
        assertEquals(9L, tracker.changedAtMs)
        // An overlapping query repeats events; the leave keeps its time.
        tracker.apply(events.takeLast(2) + ActivityEvent("Settings", ActivityChange.LEFT, 9))
        assertFalse(tracker.inFront)
        assertEquals(9L, tracker.changedAtMs)
    }

    @Test
    fun aVideoIsSearchedOnceAndAgainOnlyAfterANetworkFailure() {
        val asked = mutableListOf<CompletableDeferred<HandoffResult>>()
        val cache = LinkCache(CoroutineScope(Dispatchers.Unconfined)) {
            CompletableDeferred<HandoffResult>().also(asked::add).await()
        }
        val first = cache.get(video)
        assertSame(first, cache.get(video))
        assertFalse(cache.isKnownMissing(video))

        asked[0].complete(HandoffResult.Refused.FAILED)
        assertFalse(cache.isKnownMissing(video))
        cache.get(video)
        assertEquals(2, asked.size)

        asked[1].complete(HandoffResult.Refused.NO_MATCH)
        assertTrue(cache.isKnownMissing(video))
        cache.get(video)
        assertEquals(2, asked.size)
    }
}
