package com.bgtube.player

/**
 * Android crashes the app if a service is stopped between `startForegroundService` and
 * `startForeground`, so a stop in that gap is held. Main thread only.
 */
class ForegroundStartGate {
    private var pending = false
    private var stopWanted = false

    fun foregroundRequested() {
        pending = true
        stopWanted = false
    }

    fun refused() {
        pending = false
    }

    fun started() {
        stopWanted = false
    }

    fun requestStop(): Boolean {
        if (pending) stopWanted = true
        return !pending
    }

    /** Call right after `startForeground`. True when the service should stop itself. */
    fun enteredForeground(): Boolean {
        pending = false
        return stopWanted.also { stopWanted = false }
    }
}
