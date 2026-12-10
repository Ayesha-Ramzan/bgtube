package com.bgtube.player

import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.schabi.newpipe.extractor.NewPipe

class SharedDownloaderTest {
    /** The overlay's search depends on this; `App.onCreate` touching the launcher triggers it. */
    @Test
    fun theLauncherInstallsTheDownloaderTheSearchUses() {
        assertNotNull(BgTubePlayerLauncher)
        assertTrue(NewPipe.getDownloader() is OkHttpDownloader)
    }
}
