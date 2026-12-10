package com.bgtube.player

import com.bgtube.ResolvedStreams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test
import java.net.UnknownHostException
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class NewPipeStreamExtractorTest {
    private val candidates = StreamCandidates(
        "title", false, emptyList(), listOf(AudioCandidate("https://a/a", 128, true)),
    )

    private fun errorOf(extractor: NewPipeStreamExtractor, url: String = LINK): PlaybackException =
        assertThrows(PlaybackException::class.java) { runBlocking { extractor.resolve(url) } }

    @Test
    fun fetchesTheCanonicalUrl() = runBlocking {
        var asked: String? = null
        val extractor = NewPipeStreamExtractor({ asked = it; candidates }, dispatcher = Dispatchers.Default)

        val result = extractor.resolve("https://youtu.be/dQw4w9WgXcQ?t=30&list=abc")

        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ", asked)
        assertEquals(ResolvedStreams("title", null, "https://a/a"), result)
    }

    @Test
    fun badLinkNeverReachesTheNetwork() {
        var asked: String? = null
        val extractor = NewPipeStreamExtractor({ asked = it; candidates })

        assertEquals(PlaybackError.INVALID_LINK, errorOf(extractor, "https://evil.example/x").error)
        assertNull(asked)
    }

    @Test
    fun failuresAreTypedAndDropTheCause() {
        val error = errorOf(NewPipeStreamExtractor({ throw UnknownHostException("secret-host") }))

        assertEquals(PlaybackError.NETWORK, error.error)
        assertNull(error.cause?.message?.takeIf { "secret-host" in it })
    }

    @Test
    fun hungFetchTimesOutEvenIfItIgnoresCancellation() {
        val release = CountDownLatch(1)
        val extractor = NewPipeStreamExtractor(
            fetch = { release.await(10, TimeUnit.SECONDS); candidates },
            timeoutMillis = 50,
        )
        try {
            val started = System.nanoTime()
            assertEquals(PlaybackError.TIMEOUT, errorOf(extractor).error)
            assert(TimeUnit.NANOSECONDS.toSeconds(System.nanoTime() - started) < 5)
        } finally {
            release.countDown()
        }
    }

    private companion object {
        const val LINK = "https://www.youtube.com/watch?v=dQw4w9WgXcQ"
    }
}
