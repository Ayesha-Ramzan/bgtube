package com.bgtube.overlay

internal enum class ActivityChange { RESUMED, LEFT }

/** One usage event of a YouTube activity. */
internal data class ActivityEvent(val activity: String, val change: ActivityChange, val atMs: Long)

/**
 * Whether YouTube is the app in front, from its own activities' events only. Kept per activity: when
 * YouTube moves between two of its screens, the old one stops after the new one resumed. Replaying
 * events already seen gives the same result, so queries may overlap.
 */
internal class ForegroundTracker {
    private val resumed = mutableSetOf<String>()

    /** When the answer last changed; null until it has. */
    var changedAtMs: Long? = null
        private set

    val inFront: Boolean get() = resumed.isNotEmpty()

    fun apply(events: List<ActivityEvent>) {
        // Judged per batch, so replayed events cannot move the time of a change.
        val before = inFront
        var lastChange: Long? = null
        for (event in events) {
            val was = inFront
            when (event.change) {
                ActivityChange.RESUMED -> resumed.add(event.activity)
                ActivityChange.LEFT -> resumed.remove(event.activity)
            }
            if (inFront != was) lastChange = event.atMs
        }
        if (inFront != before) changedAtMs = lastChange
    }
}
