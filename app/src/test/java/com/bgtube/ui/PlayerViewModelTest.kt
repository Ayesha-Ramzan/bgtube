package com.bgtube.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import com.bgtube.ResolvedStreams
import com.bgtube.StreamExtractor
import com.bgtube.player.PlaybackEngine
import com.bgtube.player.PlaybackError
import com.bgtube.player.PlaybackException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    private class FakeExtractor : StreamExtractor {
        val requests = mutableListOf<Pair<String, CompletableDeferred<ResolvedStreams>>>()
        override suspend fun resolve(url: String): ResolvedStreams {
            val answer = CompletableDeferred<ResolvedStreams>()
            requests += url to answer
            return answer.await()
        }
    }

    private class FakeEngine : PlaybackEngine {
        override var onError: (() -> Unit)? = null
        val loads = mutableListOf<Triple<ResolvedStreams, Long, Boolean>>()
        var paused = 0
        var released = false
        override fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean) {
            loads += Triple(streams, startPositionMs, playWhenReady)
        }
        override fun pause() { paused++ }
        override fun stop() = Unit
        override fun release() { released = true }
    }

    private val extractor = FakeExtractor()
    private val engine = FakeEngine()
    private lateinit var viewModel: PlayerViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(UnconfinedTestDispatcher())
        viewModel = PlayerViewModel(extractor, engine)
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

    private val status get() = viewModel.state.value.status
    private fun streams(title: String) = ResolvedStreams(title, null, "https://a/$title")

    @Test
    fun loadsThenPlaysFromTheTimestamp() {
        viewModel.open("https://youtu.be/dQw4w9WgXcQ?t=90")
        assertEquals(PlayerStatus.Loading, status)

        extractor.requests.single().second.complete(streams("one"))

        assertEquals(PlayerStatus.Ready("one"), status)
        assertEquals(Triple(streams("one"), 90_000L, true), engine.loads.single())
    }

    @Test
    fun badLinkFailsWithoutResolving() {
        viewModel.open("not a link")

        assertEquals(PlayerStatus.Failed(PlaybackError.INVALID_LINK), status)
        assertTrue(extractor.requests.isEmpty())
    }

    @Test
    fun resolveErrorIsShown() {
        viewModel.open(LINK)
        extractor.requests.single().second.completeExceptionally(PlaybackException(PlaybackError.PRIVATE))

        assertEquals(PlayerStatus.Failed(PlaybackError.PRIVATE), status)
        assertTrue(engine.loads.isEmpty())
    }

    @Test
    fun latestRequestWins() {
        viewModel.open(LINK)
        viewModel.open("https://youtu.be/aaaaaaaaaaa")

        extractor.requests[1].second.complete(streams("second"))
        extractor.requests[0].second.complete(streams("first"))

        assertEquals(PlayerStatus.Ready("second"), status)
        assertEquals(1, engine.loads.size)
    }

    @Test
    fun doesNotStartSoundAfterTheUserLeft() {
        viewModel.open(LINK)
        viewModel.onScreenHidden()
        extractor.requests.single().second.complete(streams("one"))

        assertEquals(1, engine.paused)
        assertEquals(false, engine.loads.single().third)
    }

    @Test
    fun playerErrorIsShown() {
        viewModel.open(LINK)
        extractor.requests.single().second.complete(streams("one"))

        engine.onError!!.invoke()

        assertEquals(PlayerStatus.Failed(PlaybackError.PLAYBACK), status)
    }

    @Test
    fun releasesThePlayerWhenTheScreenIsGone() {
        val store = ViewModelStore()
        val factory = object : ViewModelProvider.Factory {
            @Suppress("UNCHECKED_CAST")
            override fun <T : ViewModel> create(modelClass: Class<T>): T = PlayerViewModel(extractor, engine) as T
        }
        ViewModelProvider(store, factory)[PlayerViewModel::class.java]

        store.clear()

        assertTrue(engine.released)
    }

    private companion object {
        const val LINK = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    }
}
