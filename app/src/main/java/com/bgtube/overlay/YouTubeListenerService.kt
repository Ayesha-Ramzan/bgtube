package com.bgtube.overlay

import android.content.ComponentName
import android.content.res.Configuration
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.service.notification.NotificationListenerService

/**
 * Exists so the system grants us [MediaSessionManager.getActiveSessions] (it requires an enabled
 * notification listener). We never override the notification callbacks: no notification is read.
 * Only package, playback state (with position) and title/artist of sessions are copied, and never
 * logged.
 */
class YouTubeListenerService : NotificationListenerService() {

    private var manager: MediaSessionManager? = null
    private val callbacks = mutableMapOf<MediaController, MediaController.Callback>()

    private val sessionsListener = MediaSessionManager.OnActiveSessionsChangedListener { controllers ->
        track(controllers.orEmpty())
    }

    // Hosted here rather than in a foreground service: the system keeps this listener bound, so
    // there is no background service start that Android could refuse.
    private var bubble: BubbleController? = null
    private var audioOffer: AudioOfferController? = null
    private var autoPlay: AutoPlayController? = null

    private val youTube = object : YouTubeControls {
        override fun reading(): SessionReading? {
            val controller = youTubeSession() ?: return null
            // Detection only describes playing sessions; here a paused one counts too.
            val video = YouTubePlaybackDetector.detect(
                listOf(controller.toSnapshot().copy(playback = SessionPlayback.PLAYING)),
            ) ?: return null
            val position = controller.playbackState?.let {
                SessionPosition(
                    positionMs = it.position,
                    updatedAtMs = it.lastPositionUpdateTime,
                    speed = it.playbackSpeed,
                    advancing = it.state == PlaybackState.STATE_PLAYING,
                )
            }
            return SessionReading(video, position)
        }

        override fun pause() = pauseYouTube()

        override fun resume(video: DetectedVideo) {
            val controller = youTubeSession() ?: return
            if (controller.playbackState?.state == PlaybackState.STATE_PAUSED && reading()?.video == video) {
                controller.transportControls.play()
            }
        }

        override fun resumeAt(video: DetectedVideo, positionMs: Long) {
            val controller = youTubeSession() ?: return
            if (reading()?.video != video) return
            controller.transportControls.seekTo(positionMs)
            controller.transportControls.play()
        }
    }

    override fun onListenerConnected() {
        val component = ComponentName(this, YouTubeListenerService::class.java)
        val mgr = getSystemService(MediaSessionManager::class.java) ?: return
        manager = mgr
        try {
            mgr.addOnActiveSessionsChangedListener(sessionsListener, component)
            track(mgr.getActiveSessions(component))
        } catch (e: SecurityException) {
            // Access revoked while connecting.
            return
        }
        autoPlay?.stop()
        val auto = AutoPlayController(this, OverlayWiring.playerLauncher, youTube).also { it.start() }
        autoPlay = auto
        bubble?.stop()
        bubble = BubbleController(this, OverlayWiring.playerLauncher, ::pauseYouTube, auto::onManualHandoff)
            .also { it.start() }
        audioOffer?.stop()
        audioOffer = AudioOfferController(this, OverlayWiring.playerLauncher, youTube, auto::onManualHandoff)
            .also { it.start() }
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        bubble?.onScreenChanged()
    }

    /** The playing YouTube session if there is one, else any YouTube session. */
    private fun youTubeSession(): MediaController? {
        val sessions = callbacks.keys.filter { it.packageName == YouTubePlaybackDetector.YOUTUBE_PACKAGE }
        return sessions.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?: sessions.firstOrNull()
    }

    private fun pauseYouTube() {
        youTubeSession()
            ?.takeIf { it.playbackState?.state == PlaybackState.STATE_PLAYING }
            ?.transportControls?.pause()
    }

    override fun onListenerDisconnected() {
        bubble?.stop()
        bubble = null
        audioOffer?.stop()
        audioOffer = null
        autoPlay?.stop()
        autoPlay = null
        manager?.removeOnActiveSessionsChangedListener(sessionsListener)
        manager = null
        untrackAll()
        YouTubePlaybackState.clear()
    }

    override fun onDestroy() {
        onListenerDisconnected()
        super.onDestroy()
    }

    private fun track(controllers: List<MediaController>) {
        untrackAll()
        controllers.forEach { c ->
            val cb = object : MediaController.Callback() {
                override fun onPlaybackStateChanged(state: PlaybackState?) = publish(controllers)
                override fun onMetadataChanged(metadata: MediaMetadata?) = publish(controllers)
                // Session ended: drop it so a dead "playing" session cannot keep the bubble up.
                override fun onSessionDestroyed() = publish(controllers.filter { it !== c })
            }
            c.registerCallback(cb)
            callbacks[c] = cb
        }
        publish(controllers)
    }

    private fun untrackAll() {
        callbacks.forEach { (c, cb) -> c.unregisterCallback(cb) }
        callbacks.clear()
    }

    private fun publish(controllers: List<MediaController>) {
        YouTubePlaybackState.update(controllers.map { it.toSnapshot() })
    }

    private fun MediaController.toSnapshot() = SessionSnapshot(
        packageName = packageName,
        playback = when (playbackState?.state) {
            PlaybackState.STATE_PLAYING -> SessionPlayback.PLAYING
            PlaybackState.STATE_PAUSED -> SessionPlayback.PAUSED
            PlaybackState.STATE_STOPPED, PlaybackState.STATE_NONE -> SessionPlayback.STOPPED
            else -> SessionPlayback.OTHER
        },
        // Metadata is only copied for YouTube; other apps' titles are never touched.
        title = if (packageName == YouTubePlaybackDetector.YOUTUBE_PACKAGE) metadata?.getText(MediaMetadata.METADATA_KEY_TITLE) else null,
        artist = if (packageName == YouTubePlaybackDetector.YOUTUBE_PACKAGE) metadata?.getText(MediaMetadata.METADATA_KEY_ARTIST) else null,
    )
}
