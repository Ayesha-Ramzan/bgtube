package com.bgtube.overlay

import java.text.Normalizer

/** One search result. [url] is never logged. */
data class SearchCandidate(val title: String, val channel: String?, val url: String)

/** Strict, because YouTube exposes no video id and a wrong video is worse than none. */
object VideoMatcher {

    fun match(video: DetectedVideo, candidates: List<SearchCandidate>): SearchCandidate? {
        val title = video.title?.let(::normalise) ?: return null
        val channel = video.channel?.let(::normalise) ?: return null
        return candidates
            .filter { normalise(it.title) == title && it.channel?.let(::normalise) == channel }
            .distinctBy { it.url }
            // Same title twice on one channel (re-uploads, series): nothing tells them apart.
            .singleOrNull()
    }

    // Punctuation stays: "C", "C++" and "C#" are different videos.
    private fun normalise(text: String): String =
        Normalizer.normalize(text, Normalizer.Form.NFKC)
            .lowercase()
            .split(WHITESPACE)
            .filter { it.isNotEmpty() }
            .joinToString(" ")

    private val WHITESPACE = Regex("[\\s\\p{Z}]+")
}
