package com.bgtube.overlay

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.mapLatest

/** Short enough to feel immediate, long enough to ride out the buffering between two videos. */
internal const val HIDE_DELAY_MS = 700L

/** Detection in, "should the bubble be on screen" out. */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<DetectedVideo?>.bubbleVisibility(canShow: () -> Boolean): Flow<Boolean> =
    mapLatest { video ->
        if (video == null) {
            delay(HIDE_DELAY_MS)
            false
        } else {
            canShow()
        }
    }
