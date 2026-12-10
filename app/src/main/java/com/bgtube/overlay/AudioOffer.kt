package com.bgtube.overlay

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.mapLatest

/** Where the last "Play as audio" tap stands. */
internal sealed interface OfferPhase {
    data object Idle : OfferPhase
    data class Working(val video: DetectedVideo) : OfferPhase
    data class Failed(val video: DetectedVideo, val message: String) : OfferPhase
}

internal sealed interface OfferNotification {
    data object Hidden : OfferNotification
    data class Offer(val title: String?) : OfferNotification
    data class Working(val title: String?) : OfferNotification
    data class Failed(val title: String?, val message: String) : OfferNotification
}

/** [swiped] is the video whose offer the user swiped away: no offer again until another video. */
internal fun offerNotification(
    detected: DetectedVideo?,
    phase: OfferPhase,
    swiped: DetectedVideo? = null,
): OfferNotification = when {
    // Stays while loading: our audio-focus request pauses YouTube before our sound starts.
    phase is OfferPhase.Working -> OfferNotification.Working(phase.video.title)
    detected == null || detected == swiped -> OfferNotification.Hidden
    phase is OfferPhase.Failed && phase.video == detected ->
        OfferNotification.Failed(detected.title, phase.message)
    else -> OfferNotification.Offer(detected.title)
}

/** Removal waits like the bubble's, so buffering between two videos does not flicker it. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun offerNotifications(
    detected: Flow<DetectedVideo?>,
    phase: Flow<OfferPhase>,
    swiped: Flow<DetectedVideo?> = flowOf(null),
): Flow<OfferNotification> =
    combine(detected, phase, swiped, ::offerNotification)
        .mapLatest {
            if (it == OfferNotification.Hidden) delay(HIDE_DELAY_MS)
            it
        }
        .distinctUntilChanged()
