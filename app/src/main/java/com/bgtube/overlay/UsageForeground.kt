package com.bgtube.overlay

import android.app.usage.UsageEvents
import android.app.usage.UsageStatsManager
import android.content.Context
import android.os.PowerManager
import android.os.SystemClock

/** Whether YouTube is in front, and since when (elapsed-realtime clock). */
internal data class Foreground(val inFront: Boolean, val sinceMs: Long)

/**
 * Reads usage events into [ForegroundTracker]. Events of every other package are skipped unread.
 * Needs [UsageAccess].
 */
internal class UsageForeground(context: Context) {
    private val usage = context.getSystemService(UsageStatsManager::class.java)
    private val power = context.getSystemService(PowerManager::class.java)
    private val tracker = ForegroundTracker()
    private var readUntilMs = 0L

    fun read(): Foreground {
        val now = SystemClock.elapsedRealtime()
        // A dark screen is a leave, whatever the last activity event says.
        if (!power.isInteractive) return Foreground(false, now)
        val wallNow = System.currentTimeMillis()
        // Overlaps, because events can be recorded a little late.
        val from = if (readUntilMs in 1..wallNow) readUntilMs - OVERLAP_MS else wallNow - HISTORY_MS
        val events = mutableListOf<ActivityEvent>()
        usage.queryEvents(from, wallNow)?.let { query ->
            val event = UsageEvents.Event()
            while (query.getNextEvent(event)) {
                if (event.packageName != YouTubePlaybackDetector.YOUTUBE_PACKAGE) continue
                val change = when (event.eventType) {
                    UsageEvents.Event.ACTIVITY_RESUMED -> ActivityChange.RESUMED
                    UsageEvents.Event.ACTIVITY_PAUSED, UsageEvents.Event.ACTIVITY_STOPPED -> ActivityChange.LEFT
                    else -> continue
                }
                // Event times are wall clock; session times are not.
                events += ActivityEvent(event.className.orEmpty(), change, now - (wallNow - event.timeStamp))
            }
        }
        readUntilMs = wallNow
        tracker.apply(events)
        return Foreground(tracker.inFront, tracker.changedAtMs ?: now)
    }

    private companion object {
        const val OVERLAP_MS = 5_000L

        /** Long enough to find the resume of a video that has been on screen for a while. */
        const val HISTORY_MS = 6 * 60 * 60 * 1_000L
    }
}
