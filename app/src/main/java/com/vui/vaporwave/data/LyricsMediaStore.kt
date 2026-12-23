package com.vui.vaporwave.data

import android.content.ContentUris
import android.content.Context
import android.media.MediaScannerConnection
import android.net.Uri
import android.provider.MediaStore
import com.vui.vaporwave.mediaAccess
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

private const val SCAN_TIMEOUT_MS = 2_000L

/** MediaStore and scanner fallbacks for files that direct access cannot read. */
internal class LyricsMediaStore(
    private val context: Context,
    private val files: LyricsFileAccess,
) {
    private class ScanOutcome(
        val uri: Uri?,
    )

    private val scannedPaths = HashSet<String>()

    fun clearScannedPaths() = synchronized(scannedPaths) { scannedPaths.clear() }

    suspend fun read(path: String): String? {
        queryLrcContentUri(path, MediaStore.VOLUME_EXTERNAL)?.let { return files.readText(it) }

        return scanUnindexed(path) ?: readOtherVolumes(path)
    }

    private suspend fun scanUnindexed(path: String): String? {
        // Not indexed yet (a .lrc dropped in after the last media scan, or an OEM scanner that
        // skips unrecognized extensions entirely) -- ask MediaScannerConnection to index just
        // this one file, once. Use the Uri the scan callback hands back directly instead of
        // re-querying: on a removable volume that Uri's authority is the volume's own id, and on
        // API 29 the "external" collection only covers primary storage, so a re-query would miss it.
        if (synchronized(scannedPaths) { path !in scannedPaths }) {
            val scan =
                withTimeoutOrNull(SCAN_TIMEOUT_MS) {
                    suspendCancellableCoroutine<ScanOutcome> { continuation ->
                        MediaScannerConnection.scanFile(context, arrayOf(path), null) { _, resultUri ->
                            if (continuation.isActive) continuation.resume(ScanOutcome(resultUri))
                        }
                    }
                }
            // A scan that timed out is not remembered, so the next lookup tries it again.
            if (scan != null) {
                synchronized(scannedPaths) { scannedPaths.add(path) }
                return scan.uri?.let(files::readText)
            }
        }

        return null
    }

    private fun readOtherVolumes(path: String): String? {
        // Last resort: the first query only checked the default collection, which misses secondary
        // volumes before API 30 -- try every volume MediaStore actually knows about.
        val volumes =
            mediaAccess("List lyric storage volumes") {
                MediaStore.getExternalVolumeNames(context)
            }.getOrDefault(emptySet())
        for (volume in volumes) {
            queryLrcContentUri(path, volume)?.let { return files.readText(it) }
        }
        return null
    }

    private fun queryLrcContentUri(
        path: String,
        volume: String,
    ): Uri? {
        val collection = MediaStore.Files.getContentUri(volume)
        return mediaAccess("Query sibling lyric file") {
            context.contentResolver
                .query(
                    collection,
                    arrayOf(MediaStore.Files.FileColumns._ID),
                    "${MediaStore.Files.FileColumns.DATA} = ?",
                    arrayOf(path),
                    null,
                )?.use { cursor ->
                    if (cursor.moveToFirst()) ContentUris.withAppendedId(collection, cursor.getLong(0)) else null
                }
        }.getOrNull()
    }
}
