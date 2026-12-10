package com.bgtube.overlay

/** Best effort: YouTube exposes no video id. */
data class DetectedVideo(
    val title: String?,
    /** YouTube puts the channel name in the session artist. */
    val channel: String?,
)

enum class SessionPlayback { PLAYING, PAUSED, STOPPED, OTHER }

/** Deliberately nothing more, so no other app's content can leak through this type. */
data class SessionSnapshot(
    val packageName: String,
    val playback: SessionPlayback,
    val title: CharSequence? = null,
    val artist: CharSequence? = null,
)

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
