package com.bgtube.overlay

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeoutOrNull

fun interface VideoSearch {
    /** Blocking; throws on network or extraction failure. */
    fun search(query: String): List<SearchCandidate>
}

sealed interface HandoffResult {
    data class Open(val url: String) : HandoffResult

    /** Nothing to open; [message] tells the user why. */
    enum class Refused(val message: String) : HandoffResult {
        NO_TITLE("YouTube did not share this video's title."),
        NO_MATCH("Could not find this exact video. Paste its link into BGTube instead."),
        FAILED("Search failed. Check your connection and try again."),
    }
}

class Handoff(
    private val search: VideoSearch,
    dispatcher: CoroutineDispatcher = Dispatchers.IO,
    private val timeoutMs: Long = TIMEOUT_MS,
) {
    // Separate scope: a socket read ignores cancellation, and the caller must not wait for it.
    private val searchScope = CoroutineScope(SupervisorJob() + dispatcher)

    suspend fun resolve(video: DetectedVideo): HandoffResult {
        val title = video.title ?: return HandoffResult.Refused.NO_TITLE
        // Without a channel no result could be accepted, so the title is not sent anywhere.
        val channel = video.channel ?: return HandoffResult.Refused.NO_MATCH
        val request = searchScope.async {
            try {
                val results = search.search("$title $channel".take(MAX_QUERY_LENGTH))
                VideoMatcher.match(video, results)
                    ?.let { HandoffResult.Open(it.url) }
                    ?: HandoffResult.Refused.NO_MATCH
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // Dropped on purpose: extractor messages carry URLs and the query.
                HandoffResult.Refused.FAILED
            }
        }
        return withTimeoutOrNull(timeoutMs) { request.await() }
            ?: HandoffResult.Refused.FAILED.also { request.cancel() }
    }

    private companion object {
        const val TIMEOUT_MS = 15_000L
        const val MAX_QUERY_LENGTH = 200
    }
}
