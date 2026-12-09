package com.bgtube.player

import java.net.URI
import java.net.URLDecoder

/** A validated reference to a single YouTube video. [startSeconds] comes from `t=` / `start=`. */
data class VideoRef(val videoId: String, val startSeconds: Int = 0) {
    /** Canonical watch URL handed to the extractor, so it never sees user-supplied extras. */
    val canonicalUrl: String get() = "https://www.youtube.com/watch?v=$videoId"
}

/**
 * Pure-Kotlin link parser. Input is untrusted (clipboard, other apps): only https links on known
 * YouTube hosts with a well-formed 11-char video id are accepted; `list=` and other params are ignored.
 */
object YouTubeUrlParser {
    private const val MAX_INPUT_LENGTH = 2048
    private val ID = Regex("^[A-Za-z0-9_-]{11}$")
    private val YOUTUBE_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com", "music.youtube.com")
    private val SHORT_HOST = "youtu.be"
    private val ID_PATH_PREFIXES = setOf("shorts", "live", "embed", "v")

    /** Returns null when [input] is not a single-video YouTube link. */
    fun parse(input: String): VideoRef? {
        val text = input.trim()
        if (text.isEmpty() || text.length > MAX_INPUT_LENGTH || text.any { it.isWhitespace() }) return null
        val uri = try {
            URI(text)
        } catch (_: Exception) {
            return null
        }
        if (uri.scheme?.lowercase() != "https") return null
        val host = uri.host?.lowercase() ?: return null
        val segments = uri.rawPath.orEmpty().split('/').filter { it.isNotEmpty() }
        val query = parseQuery(uri.rawQuery)

        val id = when {
            host == SHORT_HOST -> segments.firstOrNull()
            host in YOUTUBE_HOSTS -> when {
                segments.firstOrNull() == "watch" -> query["v"]
                segments.size >= 2 && segments[0] in ID_PATH_PREFIXES -> segments[1]
                else -> null
            }
            else -> null
        }
        if (id == null || !ID.matches(id)) return null
        val start = parseTimestamp(query["t"] ?: query["start"] ?: uri.rawFragment?.removePrefix("t="))
        return VideoRef(id, start)
    }

    private fun parseQuery(raw: String?): Map<String, String> {
        if (raw.isNullOrEmpty()) return emptyMap()
        val out = LinkedHashMap<String, String>()
        for (pair in raw.split('&')) {
            val i = pair.indexOf('=')
            if (i <= 0) continue
            val key = decode(pair.substring(0, i))
            // First occurrence wins so a smuggled duplicate cannot override the real value.
            out.putIfAbsent(key, decode(pair.substring(i + 1)))
        }
        return out
    }

    private fun decode(s: String) = try {
        URLDecoder.decode(s, "UTF-8")
    } catch (_: Exception) {
        s
    }

    /** Accepts `90`, `90s`, `1m30s`, `1h2m3s`; anything else (or negative/huge) is 0. */
    internal fun parseTimestamp(raw: String?): Int {
        if (raw.isNullOrEmpty()) return 0
        // Long, not Int: an overflowing number must clamp, not silently fall through to 0.
        raw.toLongOrNull()?.let { return it.coerceIn(0, MAX_SECONDS.toLong()).toInt() }
        val m = Regex("^(?:(\\d{1,3})h)?(?:(\\d{1,4})m)?(?:(\\d{1,6})s)?$").matchEntire(raw) ?: return 0
        val (h, min, s) = m.destructured
        if (h.isEmpty() && min.isEmpty() && s.isEmpty()) return 0
        val total = (h.toLongOrNull() ?: 0) * 3600 + (min.toLongOrNull() ?: 0) * 60 + (s.toLongOrNull() ?: 0)
        return total.coerceIn(0, MAX_SECONDS.toLong()).toInt()
    }

    private const val MAX_SECONDS = 86_400 * 7
}
