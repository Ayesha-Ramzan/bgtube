package com.bgtube.overlay

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import android.os.PowerManager
import android.os.SystemClock
import com.bgtube.AudioResult
import com.bgtube.PlayerLauncher
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/** Android glue around [AutoPlayMachine]. Hosted by the listener service. Main thread only. */
internal class AutoPlayController(
    private val context: Context,
    private val launcher: PlayerLauncher,
    private val youTube: YouTubeControls,
    handoff: Handoff = Handoff(NewPipeVideoSearch()),
) {
    private val scope: CoroutineScope = MainScope()
    private val links = LinkCache(scope, handoff::resolve)
    private val foreground = UsageForeground(context)
    private val audioManager = context.getSystemService(AudioManager::class.java)
    // Held from the leave until we play: with the screen just off the CPU could sleep in between.
    private val wakeLock = context.getSystemService(PowerManager::class.java)
        .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "bgtube:takeover")
        .apply { setReferenceCounted(false) }

    private var machine = AutoPlayMachine()
    private var enabled = false
    private var polling: Job? = null

    /** The last place we saw, for when YouTube drops its session on leaving. */
    private var lastReading: SessionReading? = null

    /** Tells the answer to the current take-over from the late answer to an older one. */
    private var request = 0

    private val screen = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = update()
    }

    fun start() {
        context.registerReceiver(
            screen,
            // System broadcasts only, so the receiver needs no export flag.
            IntentFilter(Intent.ACTION_SCREEN_OFF).apply { addAction(Intent.ACTION_USER_PRESENT) },
        )
        scope.launch(Dispatchers.Main.immediate) {
            AutoPlaySetting.enabled(context).collectLatest { on ->
                enabled = on
                machine = AutoPlayMachine()
                if (!on) return@collectLatest
                YouTubePlaybackState.activity.collect(::onActivity)
            }
        }
    }

    fun stop() {
        context.unregisterReceiver(screen)
        scope.cancel()
        releaseWakeLock()
    }

    fun onManualHandoff() = machine.manualHandoff(SystemClock.elapsedRealtime())

    private fun onActivity(activity: YouTubeActivity) {
        // First, so a return is known before the playback it starts.
        update()
        if (!enabled || !UsageAccess.isGranted(context)) return
        youTube.reading()?.let { lastReading = it }
        if (activity is YouTubeActivity.Playing) links.get(activity.video)
        run(machine.playback(activity, SystemClock.elapsedRealtime()))
        poll()
    }

    private fun update() {
        if (!enabled) return
        if (!UsageAccess.isGranted(context)) {
            // Revoked: without it a leave or return cannot be known, so do nothing at all.
            machine = AutoPlayMachine()
            return
        }
        val now = foreground.read()
        run(machine.front(now.inFront, now.sinceMs))
    }

    private fun poll() {
        if (polling?.isActive == true) return
        polling = scope.launch {
            while (isActive && enabled && machine.needsForeground(SystemClock.elapsedRealtime())) {
                delay(POLL_MS)
                update()
                // Stopped or replaced in BGTube: there is nothing left to hand back.
                if (machine.isHolding && launcher.backgroundAudio() == null) machine.giveUp()
            }
        }
    }

    private fun run(action: AutoAction?) {
        when (action) {
            null -> Unit
            AutoAction.ConfirmSoon -> {
                wakeLock.acquire(WAKE_MS)
                scope.launch {
                    delay(AutoPlayMachine.CONFIRM_MS)
                    update()
                    val next = machine.confirm()
                    if (next == null) releaseWakeLock() else run(next)
                    poll()
                }
            }
            is AutoAction.TakeOver -> takeOver(action.video)
            is AutoAction.HandBack -> handBack(action.video, seek = true)
            is AutoAction.Abort -> handBack(action.video, seek = false)
            AutoAction.Release -> {
                request++
                launcher.stopBackgroundAudio()
                releaseWakeLock()
            }
        }
    }

    private fun takeOver(video: DetectedVideo) {
        // A call takes YouTube off the screen too; it must not be answered with a video's sound.
        if (audioManager.mode != AudioManager.MODE_NORMAL || links.isKnownMissing(video)) {
            machine.giveUp()
            releaseWakeLock()
            return
        }
        val link = links.get(video)
        val seen = (youTube.reading() ?: lastReading)?.takeIf { it.video == video }
        val atLeave = seen?.position?.at(SystemClock.elapsedRealtime()) ?: 0
        val mine = ++request
        val onResult: (AudioResult) -> Unit = { result ->
            if (mine == request) {
                machine.result(result)
                releaseWakeLock()
            }
        }
        try {
            launcher.playAudio(
                context,
                link = {
                    try {
                        (link.await() as? HandoffResult.Open)?.url
                    } catch (e: CancellationException) {
                        // The search was dropped (we are shutting down), not the player: answer
                        // "nothing to play", or it would show "Loading" for good.
                        currentCoroutineContext().ensureActive()
                        null
                    }
                },
                startPositionMs = {
                    startPositionMs(video, atLeave, youTube.reading(), SystemClock.elapsedRealtime())
                },
                onResult = onResult,
            )
        } catch (e: RuntimeException) {
            onResult(AudioResult.FAILED)
        }
    }

    private fun handBack(video: DetectedVideo, seek: Boolean) {
        request++
        releaseWakeLock()
        // Null once the user stopped it or played something else: then YouTube is left alone.
        val ours = launcher.backgroundAudio() ?: return
        launcher.stopBackgroundAudio()
        if (ours.pausedByUser) return
        scope.launch {
            // YouTube may have come back to open another video; give its session time to say so.
            delay(SETTLE_MS)
            if (!foreground.read().inFront) return@launch
            if (seek) youTube.resumeAt(video, ours.positionMs) else youTube.resume(video)
        }
    }

    private fun releaseWakeLock() {
        if (wakeLock.isHeld) wakeLock.release()
    }

    private companion object {
        const val POLL_MS = 500L
        const val SETTLE_MS = 600L
        const val WAKE_MS = 30_000L
    }
}
