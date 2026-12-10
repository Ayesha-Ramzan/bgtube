package com.bgtube.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.bgtube.ResolvedStreams

@OptIn(UnstableApi::class)
class ExoPlaybackEngine(context: Context) : PlaybackEngine {
    private val exo: ExoPlayer
    // DefaultDataSource reads content URIs (local files) and passes web streams to the HTTP one.
    private val sources = ProgressiveMediaSource.Factory(
        DefaultDataSource.Factory(
            context.applicationContext,
            DefaultHttpDataSource.Factory()
                .setUserAgent(OkHttpDownloader.USER_AGENT)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000),
        ),
    )

    /** For the video surface and the media session. */
    val player: Player get() = exo

    override var onError: (() -> Unit)? = null
    override var onReady: (() -> Unit)? = null

    override val positionMs: Long get() = exo.currentPosition
    override val playWhenReady: Boolean get() = exo.playWhenReady

    init {
        // Media3 error stack traces can include the stream URL.
        Log.setLogStackTraces(false)
        exo = ExoPlayer.Builder(context.applicationContext)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                    .build(),
                /* handleAudioFocus = */ true,
            )
            .setLoadControl(
                DefaultLoadControl.Builder()
                    .setBufferDurationsMs(
                        DefaultLoadControl.DEFAULT_MIN_BUFFER_MS,
                        DefaultLoadControl.DEFAULT_MAX_BUFFER_MS,
                        // Start after 1 s of media instead of 2.5 s. The wait after a stall stays
                        // at the default, so a slow network does not stutter more often.
                        START_BUFFER_MS,
                        DefaultLoadControl.DEFAULT_BUFFER_FOR_PLAYBACK_AFTER_REBUFFER_MS,
                    )
                    .build(),
            )
            .setHandleAudioBecomingNoisy(true)
            .setSeekBackIncrementMs(SEEK_STEP_MS)
            .setSeekForwardIncrementMs(SEEK_STEP_MS)
            // Keeps CPU and Wi-Fi awake while playing with the screen off.
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()
        exo.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) onReady?.invoke()
            }

            // A known container with no decodable track raises no error and just plays nothing.
            override fun onTracksChanged(tracks: Tracks) {
                if (!tracks.isEmpty && tracks.groups.none { it.isSupported(true) }) onError?.invoke()
            }

            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onError?.invoke()
            }
        })
    }

    override fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean, mode: PlaybackMode) {
        // A muxed stream carries video even in audio mode, so the track is switched off too.
        exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_VIDEO, mode == PlaybackMode.AUDIO)
            .build()
        val audio = source(streams.audioUrl, streams.title)
        val videoUrl = streams.separateVideoUrl(mode)
        // The merged source reports the first child's metadata, so both carry the title.
        val media = if (videoUrl == null) audio else MergingMediaSource(source(videoUrl, streams.title), audio)
        exo.setMediaSource(media, startPositionMs)
        exo.playWhenReady = playWhenReady
        exo.prepare()
    }

    /** The title is what the notification and lock screen show. */
    private fun source(url: String, title: String) = sources.createMediaSource(
        MediaItem.Builder()
            .setUri(url)
            .setMediaMetadata(MediaMetadata.Builder().setTitle(title).build())
            .build(),
    )

    override fun setSpeed(speed: Float) = exo.setPlaybackSpeed(speed)

    override fun stop() {
        exo.stop()
        exo.clearMediaItems()
    }

    override fun release() = exo.release()

    private companion object {
        const val START_BUFFER_MS = 1_000
        const val SEEK_STEP_MS = 10_000L
    }
}
