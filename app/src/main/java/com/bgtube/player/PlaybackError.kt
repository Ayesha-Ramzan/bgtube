package com.bgtube.player

import org.schabi.newpipe.extractor.exceptions.AgeRestrictedContentException
import org.schabi.newpipe.extractor.exceptions.ContentNotAvailableException
import org.schabi.newpipe.extractor.exceptions.GeographicRestrictionException
import org.schabi.newpipe.extractor.exceptions.PaidContentException
import org.schabi.newpipe.extractor.exceptions.PrivateContentException
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import org.schabi.newpipe.extractor.exceptions.SignInConfirmNotBotException
import org.schabi.newpipe.extractor.exceptions.UnsupportedContentInCountryException
import org.schabi.newpipe.extractor.exceptions.YoutubeMusicPremiumContentException
import java.io.IOException
import java.io.InterruptedIOException

/** Everything that can go wrong between a link or file and a playing video. */
enum class PlaybackError {
    INVALID_LINK,
    AGE_RESTRICTED,
    PRIVATE,
    GEO_BLOCKED,
    PAID,
    UNAVAILABLE,
    LIVE,
    BLOCKED,
    NETWORK,
    TIMEOUT,
    EXTRACTION,
    PLAYBACK,
    FILE_UNAVAILABLE,
    FILE_UNSUPPORTED,
}

/**
 * Carries only the typed [error]. The original throwable is deliberately dropped: extractor and
 * HTTP exceptions embed request URLs, which must never reach a log or a crash report.
 */
class PlaybackException(val error: PlaybackError) : Exception(error.name)

fun Throwable.toPlaybackError(): PlaybackError = when (this) {
    is PlaybackException -> error
    // Specific subclasses first: most of them extend ContentNotAvailableException.
    is AgeRestrictedContentException -> PlaybackError.AGE_RESTRICTED
    is PrivateContentException -> PlaybackError.PRIVATE
    is GeographicRestrictionException, is UnsupportedContentInCountryException -> PlaybackError.GEO_BLOCKED
    is PaidContentException, is YoutubeMusicPremiumContentException -> PlaybackError.PAID
    is SignInConfirmNotBotException, is ReCaptchaException -> PlaybackError.BLOCKED
    is ContentNotAvailableException -> PlaybackError.UNAVAILABLE
    is InterruptedIOException -> PlaybackError.TIMEOUT
    is IOException -> PlaybackError.NETWORK
    // The extractor often wraps a dropped connection in a parsing exception.
    else -> if (causes().any { it is IOException }) PlaybackError.NETWORK else PlaybackError.EXTRACTION
}

private fun Throwable.causes() = generateSequence(cause) { it.cause }.take(10)
