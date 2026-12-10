package com.bgtube.player

import com.bgtube.ResolvedStreams
import com.bgtube.StreamExtractor
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerControllerTest {
    private class FakeExtractor : StreamExtractor {
        val requests = mutableListOf<Pair<String, CompletableDeferred<ResolvedStreams>>>()
        override suspend fun resolve(url: String): ResolvedStreams {
            val answer = CompletableDeferred<ResolvedStreams>()
            requests += url to answer
            return answer.await()
        }
    }

    private data class Load(
        val streams: ResolvedStreams,
        val positionMs: Long,
        val playWhenReady: Boolean,
        val mode: PlaybackMode,
    )

    private class FakeEngine : PlaybackEngine {
        override var onError: (() -> Unit)? = null
        override var positionMs = 0L
        override var playWhenReady = false
        val loads = mutableListOf<Load>()
        var released = false
        override fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean, mode: PlaybackMode) {
            loads += Load(streams, startPositionMs, playWhenReady, mode)
            positionMs = startPositionMs
            this.playWhenReady = playWhenReady
        }
        override fun stop() = Unit
        override fun release() { released = true }
    }

    private class FakeHost : PlaybackHost {
        var running = false
        var starts = 0
        override fun start() {
            running = true
            starts++
        }
        override fun stop() { running = false }
    }

    private val extractor = FakeExtractor()
    private val engine = FakeEngine()
    private val host = FakeHost()
    private val controller = PlayerController(extractor, engine, host, CoroutineScope(Dispatchers.Unconfined))

    private val status get() = controller.state.value.status
    private fun streams(title: String) = ResolvedStreams(title, "https://v/$title", "https://a/$title")
    private fun resolve(index: Int = 0, title: String = "one") =
        extractor.requests[index].second.complete(streams(title))

    @Test
    fun loadsThenPlaysFromTheTimestamp() {
        controller.open("https://youtu.be/dQw4w9WgXcQ?t=90")
        assertEquals(PlayerStatus.Loading, status)

        resolve()

        assertEquals(PlayerStatus.Ready("one"), status)
        assertEquals(Load(streams("one"), 90_000L, true, PlaybackMode.VIDEO), engine.loads.single())
        assertTrue(host.running)
    }

    @Test
    fun badLinkFailsWithoutResolvingOrStartingTheService() {
        controller.open("not a link")

        assertEquals(PlayerStatus.Failed(PlaybackError.INVALID_LINK), status)
        assertTrue(extractor.requests.isEmpty())
        assertEquals(0, host.starts)
    }

    @Test
    fun resolveErrorIsShownAndStopsTheService() {
        controller.open(LINK)
        extractor.requests.single().second.completeExceptionally(PlaybackException(PlaybackError.PRIVATE))

        assertEquals(PlayerStatus.Failed(PlaybackError.PRIVATE), status)
        assertTrue(engine.loads.isEmpty())
        assertEquals(false, host.running)
    }

    @Test
    fun latestRequestWins() {
        controller.open(LINK)
        controller.open("https://youtu.be/aaaaaaaaaaa")

        resolve(1, "second")
        resolve(0, "first")

        assertEquals(PlayerStatus.Ready("second"), status)
        assertEquals(1, engine.loads.size)
    }

    @Test
    fun doesNotStartSoundAfterTheUserLeft() {
        controller.open(LINK)
        controller.onScreenHidden()
        resolve()

        assertEquals(false, engine.loads.single().playWhenReady)
    }

    @Test
    fun leavingTheScreenKeepsPlaying() {
        controller.open(LINK)
        resolve()

        controller.onScreenHidden()

        assertTrue(engine.playWhenReady)
        assertTrue(host.running)
        assertEquals(PlayerStatus.Ready("one"), status)
    }

    @Test
    fun switchingModeKeepsPositionAndPlayState() {
        controller.open(LINK)
        resolve()
        engine.positionMs = 42_000
        engine.playWhenReady = false

        controller.setMode(PlaybackMode.AUDIO)
        assertEquals(Load(streams("one"), 42_000, false, PlaybackMode.AUDIO), engine.loads.last())

        engine.positionMs = 50_000
        engine.playWhenReady = true
        controller.setMode(PlaybackMode.VIDEO)

        assertEquals(Load(streams("one"), 50_000, true, PlaybackMode.VIDEO), engine.loads.last())
        assertEquals(PlayerStatus.Ready("one"), status)
        assertEquals(1, extractor.requests.size)
    }

    @Test
    fun choosingTheCurrentModeDoesNotReload() {
        controller.open(LINK)
        resolve()

        controller.setMode(PlaybackMode.VIDEO)

        assertEquals(1, engine.loads.size)
    }

    @Test
    fun modeChosenWhileLoadingAppliesToThatVideo() {
        controller.open(LINK)
        controller.setMode(PlaybackMode.AUDIO)
        assertTrue(engine.loads.isEmpty())

        resolve()

        assertEquals(PlaybackMode.AUDIO, engine.loads.single().mode)
    }

    @Test
    fun switchingModeAfterStopOnlyRemembersIt() {
        controller.open(LINK)
        resolve()
        controller.stop()

        controller.setMode(PlaybackMode.AUDIO)

        assertEquals(1, engine.loads.size)
        assertEquals(PlaybackMode.AUDIO, controller.state.value.mode)
    }

    @Test
    fun stopEndsTheServiceAndIgnoresALateAnswer() {
        controller.open(LINK)

        controller.stop()
        resolve()

        assertEquals(PlayerStatus.Idle, status)
        assertTrue(engine.loads.isEmpty())
        assertEquals(false, host.running)
    }

    @Test
    fun returningToTheScreenRestartsAStoppedService() {
        controller.open(LINK)
        resolve()
        host.running = false // Android stopped the idle service.

        controller.onScreenShown()

        assertTrue(host.running)
    }

    @Test
    fun showingTheScreenWithNothingLoadedStartsNoService() {
        controller.onScreenShown()

        assertEquals(0, host.starts)
    }

    @Test
    fun playerErrorIsShownAndStopsTheService() {
        controller.open(LINK)
        resolve()

        engine.onError!!.invoke()

        assertEquals(PlayerStatus.Failed(PlaybackError.PLAYBACK), status)
        assertEquals(false, host.running)
    }

    @Test
    fun closingReleasesThePlayerAndDropsAPendingLoad() {
        controller.open(LINK)

        controller.close()
        resolve()

        assertTrue(engine.released)
        assertNull(engine.onError)
        assertTrue(engine.loads.isEmpty())
    }

    private companion object {
        const val LINK = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    }
}
