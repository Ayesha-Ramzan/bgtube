package com.bgtube.player

import okhttp3.OkHttpClient
import okhttp3.RequestBody.Companion.toRequestBody
import org.schabi.newpipe.extractor.downloader.Downloader
import org.schabi.newpipe.extractor.downloader.Request
import org.schabi.newpipe.extractor.downloader.Response
import org.schabi.newpipe.extractor.exceptions.ReCaptchaException
import java.io.IOException
import java.util.concurrent.TimeUnit

/** NewPipeExtractor's HTTP layer: https only, bounded time and bounded response size. */
class OkHttpDownloader(
    private val client: OkHttpClient = defaultClient(),
    private val maxBodyBytes: Long = MAX_BODY_BYTES,
) : Downloader() {

    override fun execute(request: Request): Response {
        val url = request.url()
        if (!url.startsWith("https://", ignoreCase = true)) throw IOException("Refusing non-https request")

        val method = request.httpMethod()
        val data = request.dataToSend() ?: if (method == "POST") ByteArray(0) else null
        val builder = okhttp3.Request.Builder()
            .url(url)
            .method(method, data?.toRequestBody())
            .header("User-Agent", USER_AGENT)
        for ((name, values) in request.headers()) {
            builder.removeHeader(name)
            values.forEach { builder.addHeader(name, it) }
        }

        client.newCall(builder.build()).execute().use { response ->
            if (response.code == 429) throw ReCaptchaException("Rate limited", url)
            val source = response.body?.source()
            // request(n) is true when at least n bytes exist, i.e. the body is over the limit.
            if (source != null && source.request(maxBodyBytes + 1)) throw IOException("Response too large")
            return Response(
                response.code,
                response.message,
                response.headers.toMultimap(),
                source?.buffer?.readUtf8().orEmpty(),
                response.request.url.toString(),
            )
        }
    }

    companion object {
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64; rv:128.0) Gecko/20100101 Firefox/128.0"
        private const val MAX_BODY_BYTES = 10L * 1024 * 1024

        private fun defaultClient() = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(10, TimeUnit.SECONDS)
            .callTimeout(20, TimeUnit.SECONDS)
            // Never follow a redirect that downgrades to http.
            .followSslRedirects(false)
            .build()
    }
}
