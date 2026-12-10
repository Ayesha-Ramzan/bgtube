package com.bgtube.player

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.stream.AudioTrackType
import org.schabi.newpipe.extractor.stream.DeliveryMethod
import org.schabi.newpipe.extractor.stream.Stream
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.extractor.stream.StreamType

/** Thin adapter from NewPipeExtractor's model to [StreamCandidates]; all choices live elsewhere. */
object NewPipeSource {
    private val initialised by lazy { NewPipe.init(OkHttpDownloader()) }

    /**
     * NewPipe's downloader is process-global. Installing ours at process start makes the overlay's
     * search and our resolving share one client, so a hand-off reuses the open connection.
     */
    fun init() = initialised

    /** Blocking; call off the main thread. */
    fun fetch(canonicalUrl: String): StreamCandidates {
        init()
        val info = StreamInfo.getInfo(ServiceList.YouTube, canonicalUrl)
        val video = (info.videoOnlyStreams + info.videoStreams)
            .filter { it.isPlainUrl() }
            .map { VideoCandidate(it.content, qualityOf(it.getResolution(), it.width, it.height), it.codec, muxed = !it.isVideoOnly()) }
        val audio = info.audioStreams
            .filter { it.isPlainUrl() }
            .map {
                AudioCandidate(
                    url = it.content,
                    bitrate = it.averageBitrate,
                    original = it.audioTrackType == null || it.audioTrackType == AudioTrackType.ORIGINAL,
                )
            }
        val live = info.streamType == StreamType.LIVE_STREAM || info.streamType == StreamType.AUDIO_LIVE_STREAM
        return StreamCandidates(info.name, live, video, audio)
    }

    // DASH/HLS entries carry manifests, which need Media3 modules the app does not ship yet.
    private fun Stream.isPlainUrl() = isUrl && deliveryMethod == DeliveryMethod.PROGRESSIVE_HTTP
}
