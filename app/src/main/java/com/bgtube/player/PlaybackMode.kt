package com.bgtube.player

import com.bgtube.ResolvedStreams

enum class PlaybackMode { VIDEO, AUDIO }

/** Null is Auto. Audio mode keeps the audio-only URL: a muxed one would download the picture too. */
fun ResolvedStreams.at(quality: Int?, mode: PlaybackMode): ResolvedStreams {
    if (mode == PlaybackMode.AUDIO) return this
    val picked = qualities.firstOrNull { it.height == quality } ?: return this
    return copy(videoUrl = picked.videoUrl, audioUrl = picked.audioUrl)
}

/** Null when the audio URL alone is enough. */
fun ResolvedStreams.separateVideoUrl(mode: PlaybackMode): String? =
    videoUrl?.takeIf { mode == PlaybackMode.VIDEO && it != audioUrl }
