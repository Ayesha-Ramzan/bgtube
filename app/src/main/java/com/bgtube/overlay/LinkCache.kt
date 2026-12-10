package com.bgtube.overlay

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async

/**
 * Looks the playing video up before it is needed, once per video. Only the latest video is kept.
 * Main thread only.
 */
internal class LinkCache(
    private val scope: CoroutineScope,
    private val resolve: suspend (DetectedVideo) -> HandoffResult,
) {
    private var video: DetectedVideo? = null
    private var request: Deferred<HandoffResult>? = null

    fun get(wanted: DetectedVideo): Deferred<HandoffResult> {
        request?.takeIf { video == wanted && !it.failed() }?.let { return it }
        request?.cancel()
        video = wanted
        return scope.async { resolve(wanted) }.also { request = it }
    }

    /** True when the answer is already in and there is nothing to play. */
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    fun isKnownMissing(wanted: DetectedVideo): Boolean {
        val done = request?.takeIf { video == wanted && it.isCompleted && !it.isCancelled } ?: return false
        val result = done.getCompleted()
        return result is HandoffResult.Refused && result != HandoffResult.Refused.FAILED
    }

    // A network failure is worth another try; a missing video is not.
    @OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
    private fun Deferred<HandoffResult>.failed(): Boolean =
        isCancelled || (isCompleted && getCompleted() == HandoffResult.Refused.FAILED)
}
