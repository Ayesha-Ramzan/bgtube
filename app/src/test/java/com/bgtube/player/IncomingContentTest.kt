package com.bgtube.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class IncomingContentTest {
    private fun incoming(
        action: String? = SEND,
        type: String? = null,
        data: String? = null,
        stream: String? = null,
        text: String? = null,
        overlayUrl: String? = null,
    ) = incomingContent(action, type, data, stream, text, overlayUrl)

    @Test
    fun aNormalLaunchPlaysNothing() {
        assertNull(incoming(action = "android.intent.action.MAIN"))
        assertNull(incoming(action = null))
        assertNull(incoming(action = VIEW))
    }

    @Test
    fun openWithAndShareGiveTheFile() {
        assertEquals(Incoming.File(FILE), incoming(action = VIEW, type = "video/mp4", data = FILE))
        assertEquals(Incoming.File(FILE), incoming(type = "audio/mpeg", stream = FILE))
        // Refused later, with a message, by the controller.
        assertEquals(Incoming.File(""), incoming(type = "video/mp4"))
    }

    @Test
    fun sharedTextGivesTheLinkInIt() {
        val link = "https://youtu.be/dQw4w9WgXcQ?si=abc"

        assertEquals(Incoming.Link(link), incoming(type = "text/plain", text = "Watch this\n$link"))
        assertEquals(Incoming.Link("hello"), incoming(type = "text/plain", text = "hello"))
        assertEquals(Incoming.Link(""), incoming(type = "text/plain"))
    }

    @Test
    fun theOverlayLinkWinsAndIsPassedOnAsItIs() {
        assertEquals(Incoming.Link("x"), incoming(action = null, overlayUrl = "x"))
    }

    @Test
    fun onlyContentUrisAreReadable() {
        assertEquals(true, isContentUri(FILE))
        listOf("file:///sdcard/a.mp4", "http://a/b", "android.resource://x/1", "content://", "/sdcard/a", "")
            .forEach { assertEquals(it, false, isContentUri(it)) }
    }

    private companion object {
        const val VIEW = "android.intent.action.VIEW"
        const val SEND = "android.intent.action.SEND"
        const val FILE = "content://media/external/video/1"
    }
}
