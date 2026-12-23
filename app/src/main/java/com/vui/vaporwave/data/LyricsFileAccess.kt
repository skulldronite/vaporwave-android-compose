package com.vui.vaporwave.data

import android.content.Context
import android.net.Uri
import android.os.ParcelFileDescriptor
import com.vui.vaporwave.data.lyrics.ChannelSource
import com.vui.vaporwave.data.lyrics.EmbeddedLyricsReader
import com.vui.vaporwave.data.lyrics.readLyricsText
import com.vui.vaporwave.mediaAccess
import com.vui.vaporwave.model.BADGE_FLAC
import com.vui.vaporwave.model.BADGE_M4A
import com.vui.vaporwave.model.BADGE_MP3
import java.io.File

private val EMBEDDED_FORMATS = setOf(BADGE_MP3, BADGE_FLAC, BADGE_M4A)

/** A temporary open failure must not be cached as a track having no lyrics. */
internal class LyricsLookupFailed(
    cause: Throwable,
) : Exception(cause)

internal class LyricsFileAccess(
    private val context: Context,
) {
    fun readEmbedded(
        uri: Uri,
        formatBadge: String,
    ): String? {
        val descriptor = if (formatBadge in EMBEDDED_FORMATS) openDescriptor(uri) else null
        return descriptor?.let { readTags(it, formatBadge) }
    }

    private fun openDescriptor(uri: Uri): ParcelFileDescriptor? =
        mediaAccess("Open embedded lyrics") {
            context.contentResolver.openFileDescriptor(uri, "r")
        }.getOrElse { throw LyricsLookupFailed(it) }

    private fun readTags(
        descriptor: ParcelFileDescriptor,
        formatBadge: String,
    ): String? =
        mediaAccess("Read embedded lyrics") {
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream ->
                EmbeddedLyricsReader.read(ChannelSource(stream.channel), formatBadge)
            }
        }.getOrNull()

    fun readSidecar(path: String): String? =
        mediaAccess("Read sibling lyric file") {
            File(path).takeIf { it.isFile }?.bufferedReader()?.use { it.readLyricsText() }
        }.getOrNull()

    fun readText(uri: Uri): String? =
        mediaAccess("Read lyric content") {
            context.contentResolver.openInputStream(uri)?.use { it.bufferedReader().readLyricsText() }
        }.getOrNull()
}
