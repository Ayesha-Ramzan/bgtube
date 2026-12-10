package com.bgtube.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class YouTubeUrlParserTest {
    private val id = "dQw4w9WgXcQ"

    private fun ok(url: String, start: Int = 0) =
        assertEquals(url, VideoRef(id, start), YouTubeUrlParser.parse(url))

    private fun rejected(url: String) = assertNull(url, YouTubeUrlParser.parse(url))

    @Test fun watch() = ok("https://www.youtube.com/watch?v=$id")
    @Test fun watchWithoutWww() = ok("https://youtube.com/watch?v=$id")
    @Test fun mobile() = ok("https://m.youtube.com/watch?v=$id")
    @Test fun music() = ok("https://music.youtube.com/watch?v=$id&si=abc")
    @Test fun shortLink() = ok("https://youtu.be/$id")
    @Test fun shortLinkWithTrackingParam() = ok("https://youtu.be/$id?si=xyz")
    @Test fun shorts() = ok("https://www.youtube.com/shorts/$id")
    @Test fun live() = ok("https://www.youtube.com/live/$id")
    @Test fun embed() = ok("https://www.youtube.com/embed/$id")
    @Test fun surroundingWhitespaceIsTrimmed() = ok("  https://youtu.be/$id\n")
    @Test fun hostIsCaseInsensitive() = ok("https://WWW.YouTube.com/watch?v=$id")

    @Test fun playlistParamIgnored() = ok("https://www.youtube.com/watch?v=$id&list=PL123&index=2")
    @Test fun idMayComeAfterOtherParams() = ok("https://www.youtube.com/watch?feature=share&v=$id")

    @Test fun timestampSeconds() = ok("https://youtu.be/$id?t=90", 90)
    @Test fun timestampWithSuffix() = ok("https://www.youtube.com/watch?v=$id&t=90s", 90)
    @Test fun timestampHms() = ok("https://www.youtube.com/watch?v=$id&t=1h2m3s", 3723)
    @Test fun timestampMinutesSeconds() = ok("https://youtu.be/$id?t=1m30s", 90)
    @Test fun startParam() = ok("https://www.youtube.com/embed/$id?start=15", 15)
    @Test fun garbageTimestampIsZero() = ok("https://youtu.be/$id?t=abc")
    @Test fun negativeTimestampIsZero() = ok("https://youtu.be/$id?t=-5")
    @Test fun hugeTimestampIsClamped() =
        assertEquals(86_400 * 7, YouTubeUrlParser.parse("https://youtu.be/$id?t=99999999999")!!.startSeconds)

    @Test fun duplicateVParamFirstWins() = ok("https://www.youtube.com/watch?v=$id&v=AAAAAAAAAAA")

    @Test fun canonicalUrl() =
        assertEquals("https://www.youtube.com/watch?v=$id", VideoRef(id).canonicalUrl)

    @Test fun rejectsHttp() = rejected("http://www.youtube.com/watch?v=$id")
    @Test fun rejectsOtherHost() = rejected("https://example.com/watch?v=$id")
    @Test fun rejectsLookalikeHost() = rejected("https://youtube.com.evil.com/watch?v=$id")
    @Test fun rejectsSuffixLookalike() = rejected("https://notyoutube.com/watch?v=$id")
    @Test fun rejectsUserinfoTrick() = rejected("https://youtube.com@evil.com/watch?v=$id")
    @Test fun rejectsPlaylistOnly() = rejected("https://www.youtube.com/playlist?list=PL123")
    @Test fun rejectsChannel() = rejected("https://www.youtube.com/@someone")
    @Test fun rejectsMissingId() = rejected("https://www.youtube.com/watch")
    @Test fun rejectsShortId() = rejected("https://youtu.be/abc")
    @Test fun rejectsBadIdChars() = rejected("https://youtu.be/dQw4w9WgXc!")
    @Test fun rejectsEmpty() = rejected("")
    @Test fun rejectsBlank() = rejected("   ")
    @Test fun rejectsPlainText() = rejected("not a link")
    @Test fun rejectsInnerWhitespace() = rejected("https://youtu.be/$id extra")
    @Test fun rejectsJavascriptScheme() = rejected("javascript:alert(1)")
    @Test fun rejectsFileScheme() = rejected("file:///sdcard/a.mp4")
    @Test fun rejectsOversizedInput() = rejected("https://youtu.be/$id?x=" + "a".repeat(3000))
}
