package com.bgtube.overlay

import com.bgtube.AudioResult

/** What YouTube's session says, for telling "stopped" apart from "buffering". */
internal sealed interface YouTubeActivity {
    data class Playing(val video: DetectedVideo) : YouTubeActivity

    /** Buffering, skipping and the like: neither playing nor stopped. */
    data object Between : YouTubeActivity

    /** Paused, stopped or no session at all. */
    data object Stopped : YouTubeActivity
}

internal fun youTubeActivity(sessions: List<SessionSnapshot>): YouTubeActivity {
    YouTubePlaybackDetector.detect(sessions)?.let { return YouTubeActivity.Playing(it) }
    val between = sessions.any {
        it.packageName == YouTubePlaybackDetector.YOUTUBE_PACKAGE && it.playback == SessionPlayback.OTHER
    }
    return if (between) YouTubeActivity.Between else YouTubeActivity.Stopped
}

internal sealed interface AutoAction {
    /** Call [AutoPlayMachine.confirm] after [AutoPlayMachine.CONFIRM_MS]. */
    data object ConfirmSoon : AutoAction

    /** Continue [video] as audio in BGTube. */
    data class TakeOver(val video: DetectedVideo) : AutoAction

    /** The user is back: stop our audio and continue [video] in YouTube from our position. */
    data class HandBack(val video: DetectedVideo) : AutoAction

    /** The user is back before we played anything: stop loading and let YouTube go on. */
    data class Abort(val video: DetectedVideo) : AutoAction

    /** YouTube plays again behind another app; ours must not play beside it. */
    data object Release : AutoAction
}

/**
 * Tells leaving YouTube apart from pausing it, and follows the take-over until it is handed back.
 * Times are on one monotonic clock and are when things happened, not when we noticed: the session
 * callback and the foreground change can reach us in either order.
 */
internal class AutoPlayMachine {
    private sealed interface Phase {
        data object Watching : Phase
        data class Leaving(val video: DetectedVideo) : Phase
        data class Loading(val video: DetectedVideo) : Phase
        data class Holding(val video: DetectedVideo) : Phase
    }

    private var phase: Phase = Phase.Watching
    private var playing: DetectedVideo? = null
    private var stopped: Pair<DetectedVideo, Long>? = null
    private var inFront = false
    private var leftAtMs: Long? = null
    private var manualAtMs: Long? = null

    val isHolding: Boolean get() = phase is Phase.Holding

    /** Whether the foreground state still matters, so the caller can stop polling it. */
    fun needsForeground(nowMs: Long): Boolean =
        phase != Phase.Watching || playing != null ||
            stopped?.let { nowMs - it.second < STOP_AFTER_LEAVE_MS + SLACK_MS } == true

    fun playback(activity: YouTubeActivity, atMs: Long): AutoAction? = when (activity) {
        YouTubeActivity.Between -> null
        is YouTubeActivity.Playing -> {
            playing = activity.video
            stopped = null
            when (phase) {
                Phase.Watching -> null
                is Phase.Leaving -> {
                    phase = Phase.Watching
                    null
                }
                // In front it is a return, which front() answers.
                is Phase.Loading, is Phase.Holding -> if (inFront) null else {
                    phase = Phase.Watching
                    AutoAction.Release
                }
            }
        }
        YouTubeActivity.Stopped -> {
            playing?.let { stopped = it to atMs }
            playing = null
            leftWhilePlaying()
        }
    }

    fun front(youTubeInFront: Boolean, atMs: Long): AutoAction? {
        if (youTubeInFront == inFront) return null
        inFront = youTubeInFront
        if (!youTubeInFront) {
            leftAtMs = atMs
            return leftWhilePlaying()
        }
        leftAtMs = null
        // Whatever stopped before this return belongs to the last visit.
        stopped = null
        val before = phase
        phase = Phase.Watching
        return when (before) {
            Phase.Watching, is Phase.Leaving -> null
            is Phase.Loading -> AutoAction.Abort(before.video)
            is Phase.Holding -> AutoAction.HandBack(before.video)
        }
    }

    fun confirm(): AutoAction? {
        val leaving = phase as? Phase.Leaving ?: return null
        phase = Phase.Loading(leaving.video)
        return AutoAction.TakeOver(leaving.video)
    }

    fun result(result: AudioResult) {
        val loading = phase as? Phase.Loading ?: return
        phase = if (result == AudioResult.PLAYING) Phase.Holding(loading.video) else Phase.Watching
    }

    /** The take-over could not start, or our audio was stopped or replaced. */
    fun giveUp() {
        phase = Phase.Watching
    }

    /** The bubble or the notification button is handing over; leaving YouTube now is part of that. */
    fun manualHandoff(atMs: Long) {
        manualAtMs = atMs
        phase = Phase.Watching
    }

    private fun leftWhilePlaying(): AutoAction? {
        if (phase != Phase.Watching) return null
        val left = leftAtMs ?: return null
        val (video, stoppedAt) = stopped ?: return null
        if (stoppedAt - left !in -STOP_BEFORE_LEAVE_MS..STOP_AFTER_LEAVE_MS) return null
        if (manualAtMs?.let { left - it < MANUAL_QUIET_MS } == true) return null
        stopped = null
        phase = Phase.Leaving(video)
        return AutoAction.ConfirmSoon
    }

    companion object {
        /** YouTube pauses in onPause, which can be just before the system records the leave. */
        const val STOP_BEFORE_LEAVE_MS = 1_000L

        /** A later pause is the user's (picture-in-picture closed, lock screen button). */
        const val STOP_AFTER_LEAVE_MS = 3_000L

        /** Rides out a pause-and-resume while YouTube moves itself to the background. */
        const val CONFIRM_MS = 600L

        const val MANUAL_QUIET_MS = 5_000L
        private const val SLACK_MS = 2_000L
    }
}
