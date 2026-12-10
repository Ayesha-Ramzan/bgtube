package com.bgtube

/** A resolved, directly playable YouTube video. URLs are secrets-adjacent: never log them. */
data class ResolvedStreams(
    val title: String,
    val videoUrl: String?,
    val audioUrl: String,
    /** Choices for the quality picker, highest first; empty when there is no video. */
    val qualities: List<VideoQuality> = emptyList(),
)

/** One pickable quality ("720p" is 720). A muxed stream has `videoUrl == audioUrl`. */
data class VideoQuality(val height: Int, val videoUrl: String, val audioUrl: String)

/**
 * Extractor boundary so unit tests never touch the network. The NewPipeExtractor-backed
 * implementation lives in player/ (M1).
 */
interface StreamExtractor {
    suspend fun resolve(url: String): ResolvedStreams
}
