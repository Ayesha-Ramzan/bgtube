package com.bgtube.player

import com.bgtube.ResolvedStreams

enum class PlaybackMode { VIDEO, AUDIO }

/**
 * The separate video stream to fetch next to the audio one, or null when the audio URL alone is
 * enough: audio mode (never download video there), no video at all, or one muxed stream.
 */
fun ResolvedStreams.separateVideoUrl(mode: PlaybackMode): String? =
    videoUrl?.takeIf { mode == PlaybackMode.VIDEO && it != audioUrl }
