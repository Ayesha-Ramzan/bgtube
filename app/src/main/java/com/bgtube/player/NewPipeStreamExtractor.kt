package com.bgtube.player

import com.bgtube.ResolvedStreams
import com.bgtube.StreamExtractor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

/**
 * [StreamExtractor] backed by NewPipeExtractor. Every failure leaves as a [PlaybackException].
 * [fetch] is the only part that touches the network, so tests replace it.
 */
class NewPipeStreamExtractor(
    private val fetch: (canonicalUrl: String) -> StreamCandidates = NewPipeSource::fetch,
    private val timeoutMillis: Long = 30_000,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
) : StreamExtractor {
    private val scope = CoroutineScope(SupervisorJob() + dispatcher)

    override suspend fun resolve(url: String): ResolvedStreams {
        val ref = YouTubeUrlParser.parse(url) ?: throw PlaybackException(PlaybackError.INVALID_LINK)
        // The blocking fetch runs outside the caller's job: a socket read ignores cancellation, and a
        // child coroutine would hold the caller past the timeout until the read returned.
        val work = scope.async { StreamSelector.select(fetch(ref.canonicalUrl)) }
        try {
            return withTimeoutOrNull(timeoutMillis) { work.await() }
                ?: throw PlaybackException(PlaybackError.TIMEOUT)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw PlaybackException(e.toPlaybackError())
        } finally {
            work.cancel()
        }
    }
}
