package com.bgtube.player

import com.bgtube.ResolvedStreams

/**
 * The number YouTube labels a stream with ("720p") is the short side; comparing the pixel height
 * would push vertical videos down to 360p under the cap.
 */
fun qualityOf(width: Int, height: Int): Int = if (width > 0 && height > 0) minOf(width, height) else height

/** A video stream offered by the extractor. [muxed] means it already contains audio. */
data class VideoCandidate(val url: String, val height: Int, val codec: String?, val muxed: Boolean)

/** An audio-only stream. [original] is false for dubbed or descriptive tracks. */
data class AudioCandidate(val url: String, val bitrate: Int, val original: Boolean)

data class StreamCandidates(
    val title: String,
    val live: Boolean,
    val video: List<VideoCandidate>,
    val audio: List<AudioCandidate>,
)

/**
 * Picks what to play. In the result, `videoUrl == audioUrl` means one muxed stream (progressive
 * fallback); two different URLs must be merged by the player; a null `videoUrl` is audio only.
 */
object StreamSelector {
    private const val MAX_HEIGHT = 720

    fun select(candidates: StreamCandidates): ResolvedStreams {
        if (candidates.live) throw PlaybackException(PlaybackError.LIVE)

        val video = candidates.video.filter { it.url.isHttps() }
        val audio = candidates.audio.filter { it.url.isHttps() }
        // A video with dubbed tracks must not start in a random language.
        val bestAudio = (audio.filter { it.original }.ifEmpty { audio }).maxByOrNull { it.bitrate }
        val videoOnly = best(video.filter { !it.muxed })
        val muxed = best(video.filter { it.muxed })

        return when {
            bestAudio != null && videoOnly != null && videoOnly.height >= (muxed?.height ?: 0) ->
                ResolvedStreams(candidates.title, videoOnly.url, bestAudio.url)
            muxed != null -> ResolvedStreams(candidates.title, muxed.url, muxed.url)
            bestAudio != null -> ResolvedStreams(candidates.title, null, bestAudio.url)
            else -> throw PlaybackException(PlaybackError.UNAVAILABLE)
        }
    }

    /** Highest resolution up to the cap (a faster start and less data than 1080p); at equal height the codec most phones decode in hardware. */
    private fun best(streams: List<VideoCandidate>): VideoCandidate? {
        // AV1 has no decoder on many older phones, so it is only used when nothing else exists.
        val decodable = streams.filter { codecRank(it.codec) > 0 }.ifEmpty { streams }
        val capped = decodable.filter { it.height <= MAX_HEIGHT }
        return capped.maxWithOrNull(compareBy<VideoCandidate> { it.height }.thenBy { codecRank(it.codec) })
            ?: decodable.minByOrNull { it.height }
    }

    private fun codecRank(codec: String?): Int = when {
        codec == null -> 1
        codec.startsWith("avc") -> 3
        codec.startsWith("vp") -> 2
        codec.startsWith("av01") -> 0
        else -> 1
    }

    private fun String.isHttps() = startsWith("https://", ignoreCase = true)
}
