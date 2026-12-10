package com.bgtube.overlay

import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/** Relies on the process-global NewPipe downloader the player installs at process start. */
class NewPipeVideoSearch : VideoSearch {

    override fun search(query: String): List<SearchCandidate> {
        val extractor = ServiceList.YouTube.getSearchExtractor(
            query, listOf(YoutubeSearchQueryHandlerFactory.VIDEOS), "",
        )
        extractor.fetchPage()
        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .take(MAX_RESULTS)
            .map { SearchCandidate(it.name, it.uploaderName, it.url) }
    }

    private companion object {
        const val MAX_RESULTS = 20
    }
}
