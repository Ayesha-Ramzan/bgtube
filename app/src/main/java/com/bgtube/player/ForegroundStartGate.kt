package com.bgtube.player

/**
 * Stopping a service between `startForegroundService` and its `startForeground` crashes the app, and
 * a request can fail within that gap. The stop is held here until the service is in the foreground.
 * Main thread only.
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

    /** A later ordinary start overrides a held stop. */
    fun started() {
        stopWanted = false
    }

    /** True when the service may be stopped now. */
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
