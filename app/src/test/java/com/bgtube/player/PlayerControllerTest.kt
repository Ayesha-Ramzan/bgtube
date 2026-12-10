package com.bgtube.player

import com.bgtube.AudioResult
import com.bgtube.ResolvedStreams
import com.bgtube.StreamExtractor
import com.bgtube.VideoQuality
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
        override var onReady: (() -> Unit)? = null
        override var positionMs = 0L
        override var playWhenReady = false
        val loads = mutableListOf<Load>()
        var released = false
        override fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean, mode: PlaybackMode) {
            loads += Load(streams, startPositionMs, playWhenReady, mode)
            positionMs = startPositionMs
            this.playWhenReady = playWhenReady
        }
        var appliedSpeed = 1f
        override fun setSpeed(speed: Float) { appliedSpeed = speed }
        override fun stop() = Unit
        override fun release() { released = true }
    }

    private class FakeHost : PlaybackHost {
        var running = false
        var starts = 0
        var grantedFile: String? = null
        override fun start(fileUri: String?) {
            running = true
            starts++
            grantedFile = fileUri
        }
        var allowsForeground = true
        var foregroundStarts = 0
        override fun startInForeground(): Boolean {
            if (!allowsForeground) return false
            running = true
            foregroundStarts++
            return true
        }
        override fun stop() { running = false }
    }

    private class FakeFiles : LocalFiles {
        var readable = true
        override suspend fun title(uri: String): String =
            if (readable) "clip.mp4" else throw SecurityException()
    }

    private val files = FakeFiles()
    private val extractor = FakeExtractor()
    private val engine = FakeEngine()
    private val host = FakeHost()
    private val controller = PlayerController(extractor, engine, host, CoroutineScope(Dispatchers.Unconfined), files)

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
    fun speedStaysAcrossAModeSwitchAndRejectsUnknownValues() {
        controller.open(LINK)
        resolve()

        controller.setSpeed(1.5f)
        controller.setMode(PlaybackMode.AUDIO)
        controller.setSpeed(7f)

        assertEquals(1.5f, controller.state.value.speed)
        assertEquals(1.5f, engine.appliedSpeed)
    }

    @Test
    fun pickingAQualityKeepsPositionAndPlayStateAndAudioModeStaysAudioOnly() {
        val low = VideoQuality(360, "https://v/low", "https://v/low")
        val video = streams("one").copy(qualities = listOf(low))
        controller.open(LINK)
        extractor.requests[0].second.complete(video)
        engine.positionMs = 42_000
        engine.playWhenReady = false

        controller.setQuality(360)
        val picked = video.copy(videoUrl = low.videoUrl, audioUrl = low.audioUrl)
        assertEquals(Load(picked, 42_000, false, PlaybackMode.VIDEO), engine.loads.last())

        controller.setMode(PlaybackMode.AUDIO)
        assertEquals(Load(video, 42_000, false, PlaybackMode.AUDIO), engine.loads.last())

        controller.setMode(PlaybackMode.VIDEO)
        assertEquals(picked, engine.loads.last().streams)
    }

    @Test
    fun anUnofferedQualityIsIgnoredAndANewVideoStartsAtAuto() {
        val video = streams("one").copy(qualities = listOf(VideoQuality(360, "https://v/low", "https://a/one")))
        controller.open(LINK)
        extractor.requests[0].second.complete(video)

        controller.setQuality(1080)
        assertEquals(1, engine.loads.size)

        controller.setQuality(360)
        controller.play()

        assertNull(controller.state.value.quality)
        assertTrue(controller.state.value.qualities.isEmpty())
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

    private val results = mutableListOf<AudioResult>()

    private fun playInBackground(link: String? = LINK, position: () -> Long = { 5_000 }) {
        controller.onScreenHidden()
        controller.playAudioInBackground({ link }, position) { results += it }
    }

    @Test
    fun backgroundPlayStartsSoundWithNoScreen() {
        var youTubeAt = 5_000L
        playInBackground(position = { youTubeAt })
        assertEquals(1, host.foregroundStarts)
        youTubeAt = 8_000 // YouTube played on while we resolved.

        resolve()

        assertEquals(Load(streams("one"), 8_000, true, PlaybackMode.AUDIO), engine.loads.single())
        assertTrue(controller.isStartingAudio)
        assertTrue(results.isEmpty())

        engine.onReady!!.invoke()
        engine.onReady!!.invoke() // Rebuffering later must not answer again.

        assertEquals(listOf(AudioResult.PLAYING), results)
        assertEquals(false, controller.isStartingAudio)
        assertTrue(host.running)
    }

    @Test
    fun backgroundPlayWithNothingFoundStopsTheService() {
        playInBackground(link = null)

        assertEquals(listOf(AudioResult.FAILED), results)
        assertEquals(PlayerStatus.Idle, status)
        assertEquals(false, host.running)
        assertTrue(extractor.requests.isEmpty())
    }

    @Test
    fun backgroundPlayReportsAResolveError() {
        playInBackground()

        extractor.requests.single().second.completeExceptionally(PlaybackException(PlaybackError.PRIVATE))

        assertEquals(listOf(AudioResult.FAILED), results)
        assertEquals(false, host.running)
    }

    @Test
    fun backgroundPlayReportsAStreamThatWillNotPlay() {
        playInBackground()
        resolve()

        engine.onError!!.invoke()

        assertEquals(listOf(AudioResult.FAILED), results)
    }

    @Test
    fun backgroundPlayRefusedByAndroidDoesNotSearch() {
        host.allowsForeground = false
        var searched = false

        controller.playAudioInBackground({ searched = true; LINK }, { 0 }) { results += it }

        assertEquals(listOf(AudioResult.FAILED), results)
        assertEquals(false, searched)
    }

    @Test
    fun stoppingOrReplacingABackgroundRequestCancelsIt() {
        playInBackground()
        controller.stop()
        playInBackground()
        controller.open(LINK)

        assertEquals(listOf(AudioResult.CANCELLED, AudioResult.CANCELLED), results)
    }

    @Test
    fun aLocalFilePlaysAsOneStreamWithNoQualityChoice() {
        controller.openFile(FILE)

        val expected = ResolvedStreams("clip.mp4", FILE, FILE)
        assertEquals(Load(expected, 0, true, PlaybackMode.VIDEO), engine.loads.single())
        assertEquals(PlayerStatus.Ready("clip.mp4"), status)
        assertTrue(controller.state.value.qualities.isEmpty())
        assertEquals(FILE, host.grantedFile)
        assertTrue(extractor.requests.isEmpty())

        engine.positionMs = 7_000
        controller.setMode(PlaybackMode.AUDIO)
        assertEquals(Load(expected, 7_000, true, PlaybackMode.AUDIO), engine.loads.last())
    }

    @Test
    fun anythingButAContentUriIsRefused() {
        listOf("file:///data/data/com.bgtube/x", "https://example.com/a.mp4", "content://", "").forEach {
            controller.openFile(it)

            assertEquals(PlayerStatus.Failed(PlaybackError.FILE_UNAVAILABLE), status)
        }
        assertTrue(engine.loads.isEmpty())
        assertEquals(0, host.starts)
    }

    @Test
    fun anUnreadableFileIsReported() {
        files.readable = false

        controller.openFile(FILE)

        assertEquals(PlayerStatus.Failed(PlaybackError.FILE_UNAVAILABLE), status)
        assertEquals(false, host.running)
    }

    @Test
    fun aFileThatWillNotPlayIsReportedAsUnsupportedAndALaterLinkIsNot() {
        controller.openFile(FILE)
        engine.onError!!.invoke()
        assertEquals(PlayerStatus.Failed(PlaybackError.FILE_UNSUPPORTED), status)

        controller.open(LINK)
        resolve()
        engine.onError!!.invoke()
        assertEquals(PlayerStatus.Failed(PlaybackError.PLAYBACK), status)
    }

    private companion object {
        const val FILE = "content://media/external/video/1"
        const val LINK = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    }
}
