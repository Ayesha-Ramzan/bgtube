package com.bgtube.player

import com.bgtube.ResolvedStreams

enum class PlaybackMode { VIDEO, AUDIO }

/**
 * What to load for the picked quality; null is Auto. Audio mode keeps the audio-only URL, because
 * a muxed quality would download its picture too.
 */
fun ResolvedStreams.at(quality: Int?, mode: PlaybackMode): ResolvedStreams {
    if (mode == PlaybackMode.AUDIO) return this
    val picked = qualities.firstOrNull { it.height == quality } ?: return this
    return copy(videoUrl = picked.videoUrl, audioUrl = picked.audioUrl)
}

/**
 * The separate video stream to fetch next to the audio one, or null when the audio URL alone is
 * enough: audio mode (never download video there), no video at all, or one muxed stream.
 */
fun ResolvedStreams.separateVideoUrl(mode: PlaybackMode): String? =
    videoUrl?.takeIf { mode == PlaybackMode.VIDEO && it != audioUrl }
