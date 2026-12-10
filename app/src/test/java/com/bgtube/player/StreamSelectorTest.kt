package com.bgtube.player

import com.bgtube.VideoQuality
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Test

class StreamSelectorTest {
    private fun video(name: String, height: Int, codec: String? = "avc1.64", muxed: Boolean = false) =
        VideoCandidate("https://v/$name", height, codec, muxed)

    private fun audio(name: String, bitrate: Int, original: Boolean = true) =
        AudioCandidate("https://a/$name", bitrate, original)

    private fun select(
        video: List<VideoCandidate> = emptyList(),
        audio: List<AudioCandidate> = emptyList(),
        live: Boolean = false,
    ) = StreamSelector.select(StreamCandidates("title", live, video, audio))

    @Test
    fun mergesBestVideoUpToTheCapWithBestAudio() {
        val result = select(
            listOf(video("4k", 2160), video("fhd", 1080), video("hd", 720), video("sd", 360, muxed = true)),
            listOf(audio("low", 48), audio("high", 128)),
        )
        assertEquals("https://v/hd", result.videoUrl)
        assertEquals("https://a/high", result.audioUrl)
        assertEquals("title", result.title)
    }

    @Test
    fun takesTheSmallestStreamWhenAllAreAboveTheCap() {
        val result = select(listOf(video("4k", 2160), video("fhd", 1080)), listOf(audio("a", 128)))
        assertEquals("https://v/fhd", result.videoUrl)
    }

    @Test
    fun qualityIsTheLabelledTierThenTheShortSide() {
        assertEquals(720, qualityOf("720p60", width = 1280, height = 546))
        assertEquals(720, qualityOf("", width = 720, height = 1280))
        // Unknown width: keep what is known.
        assertEquals(480, qualityOf(null, width = 0, height = 480))
    }

    @Test
    fun offersOnlyTheQualitiesTheVideoHas() {
        val result = select(
            listOf(video("4k", 2160), video("fhd", 1080), video("hd", 720), video("sd", 360, muxed = true)),
            listOf(audio("a", 128)),
        )
        assertEquals(
            listOf(
                VideoQuality(1080, "https://v/fhd", "https://a/a"),
                VideoQuality(720, "https://v/hd", "https://a/a"),
                VideoQuality(360, "https://v/sd", "https://v/sd"),
            ),
            result.qualities,
        )
        assertEquals("https://v/hd", result.videoUrl)
    }

    @Test
    fun anAudioOnlyVideoOffersNoQuality() {
        assertEquals(emptyList<VideoQuality>(), select(audio = listOf(audio("a", 128))).qualities)
    }

    @Test
    fun prefersHardwareFriendlyCodecs() {
        val result = select(
            listOf(video("av1", 720, "av01.0"), video("vp9", 720, "vp9"), video("h264", 720)),
            listOf(audio("a", 128)),
        )
        assertEquals("https://v/h264", result.videoUrl)
    }

    @Test
    fun keepsTheOriginalLanguage() {
        val result = select(
            listOf(video("hd", 720)),
            listOf(audio("dub", 160, original = false), audio("orig", 128)),
        )
        assertEquals("https://a/orig", result.audioUrl)
    }

    @Test
    fun fallsBackToTheMuxedStream() {
        val result = select(listOf(video("sd", 360, muxed = true), video("hd", 1080)))
        assertEquals("https://v/sd", result.videoUrl)
        assertEquals("https://v/sd", result.audioUrl)
    }

    @Test
    fun audioOnlyHasNoVideo() {
        val result = select(audio = listOf(audio("a", 128)))
        assertNull(result.videoUrl)
        assertEquals("https://a/a", result.audioUrl)
    }

    @Test
    fun ignoresNonHttpsStreams() {
        val error = assertThrows(PlaybackException::class.java) {
            select(audio = listOf(AudioCandidate("http://a/a", 128, true)))
        }
        assertEquals(PlaybackError.UNAVAILABLE, error.error)
    }

    @Test
    fun liveIsReportedAsUnsupported() {
        val error = assertThrows(PlaybackException::class.java) {
            select(audio = listOf(audio("a", 128)), live = true)
        }
        assertEquals(PlaybackError.LIVE, error.error)
    }
}
