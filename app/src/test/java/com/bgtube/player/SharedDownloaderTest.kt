package com.bgtube.player

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe

class SharedDownloaderTest {
    /** The overlay's search has no downloader of its own: `App.onCreate` touching the launcher is it. */
    @Test
    fun theLauncherInstallsTheDownloaderTheSearchUses() {
        assertNotNull(BgTubePlayerLauncher)
        assertTrue(NewPipe.getDownloader() is OkHttpDownloader)
    }
}
