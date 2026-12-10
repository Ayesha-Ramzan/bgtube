package com.bgtube.player

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.FileNotFoundException

/** The phone's files, behind an interface so [PlayerController] is tested with a fake. */
interface LocalFiles {
    /** The display name of a readable file. Throws when it cannot be read. */
    suspend fun title(uri: String): String
}

class ContentLocalFiles(context: Context) : LocalFiles {
    private val resolver = context.applicationContext.contentResolver

    // Another app's provider answers these calls, and it may be slow.
    override suspend fun title(uri: String): String = withContext(Dispatchers.IO) {
        val parsed = Uri.parse(uri)
        // A revoked or deleted file fails here, with a clearer message than a player error.
        (resolver.openAssetFileDescriptor(parsed, "r") ?: throw FileNotFoundException()).close()
        // Some providers have no names; that must not stop a readable file from playing.
        val name = runCatching {
            resolver.query(parsed, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use {
                if (it.moveToFirst()) it.getString(0) else null
            }
        }.getOrNull()
        name?.takeIf { it.isNotBlank() }?.take(MAX_TITLE_LENGTH) ?: "Local file"
    }

    private companion object {
        const val MAX_TITLE_LENGTH = 200
    }
}
