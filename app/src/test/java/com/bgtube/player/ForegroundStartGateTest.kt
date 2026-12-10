package com.bgtube.player

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ForegroundStartGateTest {
    private val gate = ForegroundStartGate()

    @Test
    fun aStopBeforeTheForegroundIsHeld() {
        gate.foregroundRequested()

        assertFalse(gate.requestStop())
        assertTrue(gate.enteredForeground())
        assertTrue(gate.requestStop())
    }

    @Test
    fun anUninterruptedStartKeepsRunning() {
        gate.foregroundRequested()

        assertFalse(gate.enteredForeground())
    }

    @Test
    fun aLaterStartOrRefusalClearsTheHold() {
        gate.foregroundRequested()
        gate.requestStop()
        gate.started()
        assertFalse(gate.enteredForeground())

        gate.foregroundRequested()
        gate.refused()
        assertTrue(gate.requestStop())
    }
}
