package com.bgtube.overlay

/** What the YouTube app is playing right now. Fields are best-effort: YouTube exposes no video id. */
data class DetectedVideo(
    /** Session title; null when the session carries no (or blank) metadata. */
    val title: String?,
    /** Session artist, which for YouTube is the channel name; null when absent. */
    val channel: String?,
)

enum class SessionPlayback { PLAYING, PAUSED, STOPPED, OTHER }

/**
 * The only facts we copy out of a MediaSession: package, playback state, title, artist.
 * Deliberately nothing else, so no other app's content can leak through this type.
 */
data class SessionSnapshot(
    val packageName: String,
    val playback: SessionPlayback,
    val title: CharSequence? = null,
    val artist: CharSequence? = null,
)

/** Pure decision: sessions in -> "is YouTube playing, and what" out. */
object YouTubePlaybackDetector {
    const val YOUTUBE_PACKAGE = "com.google.android.youtube"

    fun detect(sessions: List<SessionSnapshot>): DetectedVideo? {
        val playing = sessions.firstOrNull {
            it.packageName == YOUTUBE_PACKAGE && it.playback == SessionPlayback.PLAYING
        } ?: return null
        return DetectedVideo(
            title = playing.title?.toString()?.trim()?.takeIf { it.isNotEmpty() },
            channel = playing.artist?.toString()?.trim()?.takeIf { it.isNotEmpty() },
        )
    }
}
