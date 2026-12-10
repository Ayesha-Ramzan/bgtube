package com.bgtube.overlay

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import java.io.IOException
import java.util.concurrent.CountDownLatch

class HandoffTest {
    private val video = DetectedVideo(title = "My Song", channel = "The Band")
    private val queries = mutableListOf<String>()

    private fun handoff(vararg results: SearchCandidate) = Handoff({ queries += it; results.toList() })

    @Test fun confidentMatchOpensItsUrl() = runBlocking {
        val result = handoff(SearchCandidate("My Song", "The Band", "u1")).resolve(video)
        assertEquals(HandoffResult.Open("u1"), result)
        assertEquals(listOf("My Song The Band"), queries)
    }

    @Test fun noConfidentMatchIsRefused() = runBlocking {
        assertEquals(HandoffResult.Refused.NO_MATCH, handoff().resolve(video))
    }

    @Test fun nothingIsSearchedWithoutTitleOrChannel() = runBlocking {
        assertEquals(HandoffResult.Refused.NO_TITLE, handoff().resolve(video.copy(title = null)))
        assertEquals(HandoffResult.Refused.NO_MATCH, handoff().resolve(video.copy(channel = null)))
        assertEquals(emptyList<String>(), queries)
    }

    @Test fun searchErrorIsReportedNotThrown() = runBlocking {
        assertEquals(HandoffResult.Refused.FAILED, Handoff({ throw IOException() }).resolve(video))
    }

    @Test fun aStuckSearchTimesOut() = runBlocking {
        val release = CountDownLatch(1)
        val stuck = Handoff({ release.await(); emptyList() }, timeoutMs = 50)
        try {
            assertEquals(HandoffResult.Refused.FAILED, stuck.resolve(video))
        } finally {
            release.countDown()
        }
    }

    @Test fun searchKeepsADownloaderThatIsAlreadySet() {
        val existing = object : Downloader() {
            override fun execute(request: Request): Response = throw IOException()
        }
        NewPipe.init(existing)
        NewPipeVideoSearch.ensureInitialised()
        assertSame(existing, NewPipe.getDownloader())
    }

    @Test(expected = IOException::class)
    fun searchDownloaderRefusesPlainHttp() {
        SearchDownloader().execute(Request.newBuilder().get("http://example.com").build())
    }
}
