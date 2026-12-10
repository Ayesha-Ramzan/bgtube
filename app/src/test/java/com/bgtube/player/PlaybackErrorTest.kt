package com.bgtube.player

import org.junit.Assert.assertEquals
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.ExtractionException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import java.io.IOException
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class PlaybackErrorTest {
    private fun check(expected: PlaybackError, thrown: Throwable) =
        assertEquals(thrown.javaClass.simpleName, expected, thrown.toPlaybackError())

    @Test
    fun contentRestrictions() {
        check(PlaybackError.AGE_RESTRICTED, AgeRestrictedContentException("x"))
        check(PlaybackError.PRIVATE, PrivateContentException("x"))
        check(PlaybackError.GEO_BLOCKED, GeographicRestrictionException("x"))
        check(PlaybackError.PAID, PaidContentException("x"))
        check(PlaybackError.UNAVAILABLE, ContentNotAvailableException("x"))
    }

    @Test
    fun youtubeRefusingUs() {
        check(PlaybackError.BLOCKED, ReCaptchaException("x", "https://youtube.com"))
        check(PlaybackError.BLOCKED, SignInConfirmNotBotException("x"))
    }

    @Test
    fun networkAndTimeouts() {
        check(PlaybackError.NETWORK, UnknownHostException())
        check(PlaybackError.NETWORK, IOException())
        check(PlaybackError.TIMEOUT, SocketTimeoutException())
        check(PlaybackError.NETWORK, ExtractionException("x", IOException()))
    }

    @Test
    fun everythingElseIsAnExtractionFailure() {
        check(PlaybackError.EXTRACTION, ExtractionException("x"))
        check(PlaybackError.EXTRACTION, IllegalStateException())
    }
}
