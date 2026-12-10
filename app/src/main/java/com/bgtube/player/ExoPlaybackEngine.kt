package com.bgtube.player

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.Log
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.MergingMediaSource
import androidx.media3.exoplayer.source.ProgressiveMediaSource
import com.bgtube.ResolvedStreams

@OptIn(UnstableApi::class)
class ExoPlaybackEngine(context: Context) : PlaybackEngine {
    private val exo: ExoPlayer
    private val sources = ProgressiveMediaSource.Factory(
        DefaultHttpDataSource.Factory()
            .setUserAgent(OkHttpDownloader.USER_AGENT)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000),
    )

    /** Exposed for the video surface only. */
    val player: Player get() = exo

    override var onError: (() -> Unit)? = null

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
            .setHandleAudioBecomingNoisy(true)
            .build()
        exo.addListener(object : Player.Listener {
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                onError?.invoke()
            }
        })
    }

    override fun load(streams: ResolvedStreams, startPositionMs: Long, playWhenReady: Boolean) {
        val audio = sources.createMediaSource(MediaItem.fromUri(streams.audioUrl))
        val videoUrl = streams.videoUrl
        val source = if (videoUrl == null || videoUrl == streams.audioUrl) {
            audio
        } else {
            MergingMediaSource(sources.createMediaSource(MediaItem.fromUri(videoUrl)), audio)
        }
        exo.setMediaSource(source, startPositionMs)
        exo.playWhenReady = playWhenReady
        exo.prepare()
    }

    override fun pause() = exo.pause()

    override fun stop() {
        exo.stop()
        exo.clearMediaItems()
    }

    override fun release() = exo.release()
}
