package com.bgtube.player

import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Test
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException

class OkHttpDownloaderTest {
    /** An interceptor answers every call, so nothing leaves the process. */
    private fun downloader(code: Int = 200, body: String = "ok", maxBytes: Long = 16) = OkHttpDownloader(
        OkHttpClient.Builder().addInterceptor { chain ->
            okhttp3.Response.Builder()
                .request(chain.request())
                .protocol(Protocol.HTTP_1_1)
                .code(code)
                .message("m")
                .body(body.toResponseBody())
                .build()
        }.build(),
        maxBytes,
    )

    @Test
    fun returnsTheBody() {
        val response = downloader().get("https://www.youtube.com/")
        assertEquals(200, response.responseCode())
        assertEquals("ok", response.responseBody())
    }

    @Test
    fun refusesPlainHttp() {
        assertThrows(IOException::class.java) { downloader().get("http://www.youtube.com/") }
    }

    @Test
    fun refusesOversizedResponses() {
        assertThrows(IOException::class.java) {
            downloader(body = "x".repeat(17)).get("https://www.youtube.com/")
        }
    }

    @Test
    fun rateLimitIsReportedAsCaptcha() {
        assertThrows(ReCaptchaException::class.java) {
            downloader(code = 429).get("https://www.youtube.com/")
        }
    }
}
