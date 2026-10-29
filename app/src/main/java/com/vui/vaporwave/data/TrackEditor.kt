package com.vui.vaporwave.data

import android.content.Context
import android.media.MediaScannerConnection
import com.vui.vaporwave.data.tagging.AudioTagWriter
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.data.tagging.TagSaveResult
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

/** Writes tags back to a track's file and deletes tracks, including the user-consent flows scoped storage requires. */
class TrackEditor(private val context: Context) {

    /**
     * Writes [fields] into the track's actual file, replacing its existing tags for the fields
     * this editor supports. Requires the caller to already hold (or have just been granted) write
     * access to [AudioTrack.contentUri] -- this makes no permission requests itself, it only
     * surfaces [TagSaveResult.NeedsPermission] with the recoverable intent Android hands back
     * when it doesn't have that access, so the caller (which owns the Activity needed to launch
     * that intent) can ask and retry.
     */
    suspend fun saveTrackMetadata(track: AudioTrack, fields: MetadataFields): TagSaveResult = withContext(Dispatchers.IO) {
        val uri = track.contentUri
            ?: return@withContext TagSaveResult.Failure("${track.title}: no file location")
        if (track.formatBadge in AudioTagWriter.unsupportedFormats) {
            return@withContext TagSaveResult.Failure("${track.title}: editing ${track.formatBadge} tags isn't supported")
        }
        try {
            val original = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return@withContext TagSaveResult.Failure("${track.title}: couldn't read file")
            val rewritten = AudioTagWriter.rewrite(original, track.formatBadge, fields)
            // "rwt" truncates existing content before writing -- this is always a full
            // replacement, never an in-place patch, so there's nothing stale left over.
            context.contentResolver.openFileDescriptor(uri, "rwt")?.use { pfd ->
                java.io.FileOutputStream(pfd.fileDescriptor).use { it.write(rewritten) }
            } ?: return@withContext TagSaveResult.Failure("${track.title}: couldn't open file for writing")
            // The rewrite above only touches the raw bytes -- MediaStore's cached row (title,
            // artist, album, etc.) and other apps' views of the file stay stale until something
            // tells the scanner to re-index it, so force that now rather than waiting on a full
            // library rescan. Must be awaited: scanFile is async, and the caller's follow-up
            // loadTracks(force = true) would otherwise race it and re-query MediaStore before the
            // scan actually lands, reloading the same stale row it was meant to fix.
            context.resolveFilePath(uri)?.let { path ->
                suspendCancellableCoroutine<Unit> { continuation ->
                    MediaScannerConnection.scanFile(context, arrayOf(path), null) { _, _ ->
                        if (continuation.isActive) continuation.resume(Unit)
                    }
                }
            }
            TagSaveResult.Success
        } catch (e: android.app.RecoverableSecurityException) {
            TagSaveResult.NeedsPermission(e.userAction.actionIntent.intentSender)
        } catch (e: UnsupportedOperationException) {
            TagSaveResult.Failure("${track.title}: ${e.message}")
        } catch (e: Exception) {
            e.printStackTrace()
            TagSaveResult.Failure("${track.title}: ${e.message ?: "failed to save"}")
        }
    }

    /**
     * Deletes the track's own file from MediaStore. Just attempts the delete and surfaces
     * [TrackDeleteResult.NeedsPermission] with the recoverable intent Android hands back when it
     * doesn't already have write access (same RecoverableSecurityException every write path in
     * this app already handles) -- unlike [saveTrackMetadata]'s batch edits, a single-track delete
     * has no need for the upfront createWriteRequest dance, since there's only ever one file to
     * ask permission for.
     */
    suspend fun deleteTrack(track: AudioTrack): TrackDeleteResult = withContext(Dispatchers.IO) {
        val uri = track.contentUri
            ?: return@withContext TrackDeleteResult.Failure("${track.title}: no file location")
        try {
            context.contentResolver.delete(uri, null, null)
            TrackDeleteResult.Success
        } catch (e: android.app.RecoverableSecurityException) {
            TrackDeleteResult.NeedsPermission(e.userAction.actionIntent.intentSender)
        } catch (e: Exception) {
            TrackDeleteResult.Failure(e.message ?: "failed to delete")
        }
    }
}

sealed class TrackDeleteResult {
    object Success : TrackDeleteResult()
    data class NeedsPermission(val intentSender: android.content.IntentSender) : TrackDeleteResult()
    data class Failure(val message: String) : TrackDeleteResult()
}
