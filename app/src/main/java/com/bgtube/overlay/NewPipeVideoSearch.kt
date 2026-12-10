package com.bgtube.overlay

import org.schabi.newpipe.extractor.NewPipe
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.extractor.services.youtube.linkHandler.YoutubeSearchQueryHandlerFactory
import org.schabi.newpipe.extractor.stream.StreamInfoItem

/** Thin adapter from NewPipeExtractor's YouTube search to [SearchCandidate]; first page only. */
class NewPipeVideoSearch : VideoSearch {

    override fun search(query: String): List<SearchCandidate> {
        ensureInitialised()
        val extractor = ServiceList.YouTube.getSearchExtractor(
            query, listOf(YoutubeSearchQueryHandlerFactory.VIDEOS), "",
        )
        extractor.fetchPage()
        return extractor.initialPage.items
            .filterIsInstance<StreamInfoItem>()
            .take(MAX_RESULTS)
            .map { SearchCandidate(it.name, it.uploaderName, it.url) }
    }

    internal companion object {
        private const val MAX_RESULTS = 20

        /**
         * NewPipe's downloader is process-global. The player installs its own at process start, so
         * the search shares its client; ours only fills an empty slot and has the same guarantees
         * (https only, bounded).
         */
        @Synchronized
        fun ensureInitialised() {
            if (NewPipe.getDownloader() == null) NewPipe.init(SearchDownloader())
        }
    }
}
