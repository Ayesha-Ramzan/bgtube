package com.bgtube.player

/** What another app (or the overlay) asked BGTube to play. */
sealed interface Incoming {
    data class Link(val url: String) : Incoming

    /** [uri] is unchecked; [PlayerController.openFile] refuses anything it must not read. */
    data class File(val uri: String) : Incoming
}

/**
 * Decides what an incoming intent means. Takes plain strings so it runs in JVM tests; every one of
 * them is untrusted. Null means there is nothing to play (a normal launch).
 */
fun incomingContent(
    action: String?,
    type: String?,
    data: String?,
    stream: String?,
    text: String?,
    overlayUrl: String?,
): Incoming? = when {
    overlayUrl != null -> Incoming.Link(overlayUrl)
    // The values of Intent.ACTION_VIEW and Intent.ACTION_SEND.
    action == "android.intent.action.VIEW" -> data?.let { Incoming.File(it) }
    action != "android.intent.action.SEND" -> null
    type?.startsWith("text/") == true -> Incoming.Link(linkIn(text.orEmpty()))
    else -> Incoming.File(stream.orEmpty())
}

/** Only content URIs: a `file://` path could point into our own private files. */
fun isContentUri(uri: String): Boolean = uri.startsWith("content://") && uri.length > "content://".length

/** Shared text is often "title, then link"; without a link it is passed on to be refused. */
private fun linkIn(text: String): String {
    val shared = text.take(MAX_SHARED_TEXT)
    return shared.split(Regex("\\s+")).firstOrNull { YouTubeUrlParser.parse(it) != null } ?: shared
}

private const val MAX_SHARED_TEXT = 4096
