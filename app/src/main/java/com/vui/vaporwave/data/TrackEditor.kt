package com.vui.vaporwave.data

import android.app.RecoverableSecurityException
import android.content.Context
import android.content.IntentSender
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.ParcelFileDescriptor
import android.util.Log
import com.vui.vaporwave.data.tagging.AudioTagWriter
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.data.tagging.TagSaveResult
import com.vui.vaporwave.mediaAccess
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import java.io.DataInputStream
import java.io.FileNotFoundException
import kotlin.coroutines.resume

private const val SCAN_TIMEOUT_MS = 5_000L

/** Writes tags back to a track's file and deletes tracks, including the user-consent flows scoped storage requires. */
class TrackEditor(
    private val context: Context,
) {
    /**
     * Writes [fields] into the track's actual file, replacing its existing tags for the fields
     * this editor supports. Requires the caller to already hold (or have just been granted) write
     * access to [AudioTrack.contentUri] -- this makes no permission requests itself, it only
     * surfaces [TagSaveResult.NeedsPermission] with the recoverable intent Android hands back
     * when it doesn't have that access, so the caller (which owns the Activity needed to launch
     * that intent) can ask and retry.
     *
     * The file is truncated before it is rewritten, so a failure part-way through would otherwise
     * leave the user's song empty or cut short: on a write error the original bytes, which are
     * still held in memory, are written back.
     */
    suspend fun saveTrackMetadata(
        track: AudioTrack,
        fields: MetadataFields,
    ): TagSaveResult =
        withContext(Dispatchers.IO) {
            val uri =
                track.contentUri
                    ?: return@withContext TagSaveResult.Failure("${track.title}: no file location")
            if (track.formatBadge in AudioTagWriter.unsupportedFormats) {
                return@withContext TagSaveResult.Failure(
                    "${track.title}: editing ${track.formatBadge} tags isn't supported",
                )
            }
            try {
                mediaAccess("Write track metadata") {
                    val original =
                        readFile(uri)
                            ?: return@withContext TagSaveResult.Failure("${track.title}: couldn't read file")
                    val rewritten = AudioTagWriter.rewrite(original, track.formatBadge, fields)
                    if (!writeRestoringOnFailure(original, rewritten) { overwrite(uri, it) }) {
                        return@withContext TagSaveResult.Failure("${track.title}: couldn't open file for writing")
                    }
                    // The rewrite above only touches the raw bytes -- MediaStore's cached row (title,
                    // artist, album, etc.) and other apps' views of the file stay stale until something
                    // tells the scanner to re-index it, so force that now rather than waiting on a full
                    // library rescan. Must be awaited: scanFile is async, and the caller's follow-up
                    // loadTracks(force = true) would otherwise race it and re-query MediaStore before the
                    // scan actually lands, reloading the same stale row it was meant to fix.
                    context.resolveFilePath(uri)?.let { path ->
                        withTimeoutOrNull(SCAN_TIMEOUT_MS) {
                            suspendCancellableCoroutine<Unit> { continuation ->
                                MediaScannerConnection.scanFile(context, arrayOf(path), null) { _, _ ->
                                    if (continuation.isActive) continuation.resume(Unit)
                                }
                            }
                        }
                    }
                    TagSaveResult.Success
                }.getOrElse { failure -> saveFailure(track, failure) }
            } catch (error: OutOfMemoryError) {
                Log.d("VaporwaveMetadata", "Insufficient memory for metadata rewrite", error)
                TagSaveResult.Failure("${track.title}: file is too large to edit")
            }
        }

    private fun saveFailure(
        track: AudioTrack,
        error: Throwable,
    ): TagSaveResult =
        when (error) {
            is RecoverableSecurityException -> TagSaveResult.NeedsPermission(error.userAction.actionIntent.intentSender)
            else -> TagSaveResult.Failure("${track.title}: ${error.message ?: "failed to save"}")
        }

    /** The whole file in one exactly-sized array (no growing-buffer copies), or null if it can't be opened. */
    private fun readFile(uri: Uri): ByteArray? =
        context.contentResolver.openFileDescriptor(uri, "r")?.let { descriptor ->
            ParcelFileDescriptor.AutoCloseInputStream(descriptor).use { stream ->
                val size = stream.channel.size()
                if (size in 1..Int.MAX_VALUE.toLong()) {
                    ByteArray(size.toInt()).also { DataInputStream(stream).readFully(it) }
                } else {
                    stream.readBytes()
                }
            }
        }

    // "rwt" truncates existing content before writing -- this is always a full replacement, never
    // an in-place patch, so there's nothing stale left over.
    private fun overwrite(
        uri: Uri,
        bytes: ByteArray,
    ): Boolean {
        // A file that cannot even be opened has not been truncated, so this is not a half-written save.
        val descriptor =
            try {
                context.contentResolver.openFileDescriptor(uri, "rwt")
            } catch (error: FileNotFoundException) {
                Log.d("VaporwaveMetadata", "Could not open the file for writing", error)
                null
            } ?: return false
        ParcelFileDescriptor.AutoCloseOutputStream(descriptor).use { out ->
            out.write(bytes)
            out.fd.sync()
        }
        return true
    }

    /**
     * Deletes the track's own file from MediaStore. Just attempts the delete and surfaces
     * [TrackDeleteResult.NeedsPermission] with the recoverable intent Android hands back when it
     * doesn't already have write access (same RecoverableSecurityException every write path in
     * this app already handles) -- unlike [saveTrackMetadata]'s batch edits, a single-track delete
     * has no need for the upfront createWriteRequest dance, since there's only ever one file to
     * ask permission for.
     */
    suspend fun deleteTrack(track: AudioTrack): TrackDeleteResult =
        withContext(Dispatchers.IO) {
            val uri =
                track.contentUri
                    ?: return@withContext TrackDeleteResult.Failure("${track.title}: no file location")
            mediaAccess("Delete track file") {
                val deleted = context.contentResolver.delete(uri, null, null)
                if (deleted > 0) TrackDeleteResult.Success else TrackDeleteResult.Failure("File was not deleted")
            }.getOrElse { error ->
                if (error is RecoverableSecurityException) {
                    TrackDeleteResult.NeedsPermission(error.userAction.actionIntent.intentSender)
                } else {
                    TrackDeleteResult.Failure(error.message ?: "failed to delete")
                }
            }
        }
}

sealed class TrackDeleteResult {
    object Success : TrackDeleteResult()

    data class NeedsPermission(
        val intentSender: IntentSender,
    ) : TrackDeleteResult()

    data class Failure(
        val message: String,
    ) : TrackDeleteResult()
}
