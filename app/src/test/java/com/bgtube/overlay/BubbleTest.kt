package com.bgtube.overlay

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class BubbleTest {
    private val video = DetectedVideo("t", "c")

    @Test fun showsWhilePlayingAndHidesWithinASecondOfPause() = runTest {
        val detected = MutableStateFlow<DetectedVideo?>(video)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            detected.bubbleVisibility { true }.collect { seen += it }
        }
        runCurrent()
        assertEquals(listOf(true), seen)

        detected.value = null
        advanceTimeBy(1_000)
        assertEquals(listOf(true, false), seen)
    }

    @Test fun aShortBufferingGapDoesNotHideTheBubble() = runTest {
        val detected = MutableStateFlow<DetectedVideo?>(video)
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            detected.bubbleVisibility { true }.collect { seen += it }
        }
        runCurrent()
        detected.value = null
        advanceTimeBy(HIDE_DELAY_MS / 2)
        detected.value = video.copy(title = "next")
        advanceTimeBy(1_000)
        assertFalse(false in seen)
    }

    @Test fun staysHiddenWithoutPermissions() = runTest {
        val seen = mutableListOf<Boolean>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) {
            MutableStateFlow<DetectedVideo?>(video).bubbleVisibility { false }.collect { seen += it }
        }
        runCurrent()
        assertEquals(listOf(false), seen)
    }

    @Test fun releasedBubbleSnapsToTheNearerEdge() {
        assertFalse(BubblePlacement.snap(100, 500, 1000, 2000, 100).onRight)
        assertTrue(BubblePlacement.snap(700, 500, 1000, 2000, 100).onRight)
    }

    @Test fun rememberedSpotStaysOnScreenAfterRotation() {
        val saved = BubblePlacement.snap(900, 5_000, 1000, 2000, 100)
        assertEquals(PixelPoint(1900, 900), BubblePlacement.toPixels(saved, 2000, 1000, 100))
    }

    @Test fun brokenStoredHeightFallsBackToTheDefault() {
        val point = BubblePlacement.toPixels(BubblePosition(false, Float.NaN), 1000, 1100, 100)
        assertEquals(PixelPoint(0, 350), point)
    }

    @Test fun smallFingerMovementIsATap() {
        assertFalse(BubblePlacement.isDrag(3f, -4f, 8))
        assertTrue(BubblePlacement.isDrag(0f, 12f, 8))
    }
}
