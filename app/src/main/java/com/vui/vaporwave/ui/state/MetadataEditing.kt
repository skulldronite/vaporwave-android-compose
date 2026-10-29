package com.vui.vaporwave.ui.state

import android.app.Application
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.data.tagging.TagSaveResult
import com.vui.vaporwave.ui.MetadataEditTarget
import com.vui.vaporwave.ui.MetadataSaveState
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** Metadata editing and the write-consent flow scoped storage requires. */
class MetadataEditing(
    private val application: Application,
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val onLibraryChanged: () -> Unit
) {
    private val _metadataEditTarget = MutableStateFlow<MetadataEditTarget?>(null)

    val metadataEditTarget: StateFlow<MetadataEditTarget?> = _metadataEditTarget.asStateFlow()

    private val _metadataSaveState = MutableStateFlow<MetadataSaveState>(MetadataSaveState.Idle)

    val metadataSaveState: StateFlow<MetadataSaveState> = _metadataSaveState.asStateFlow()

    // Surfaced to MainActivity, which is the only place that can actually launch an IntentSender
    // (createWriteRequest's consent dialog, or the recoverable-access dialog Android hands back
    // when a write is denied) -- the coroutine driving saveMetadata suspends on
    // writeRequestContinuation until MainActivity reports back via onWriteRequestResult.
    private val _pendingWriteRequest = MutableStateFlow<IntentSenderRequest?>(null)

    val pendingWriteRequest: StateFlow<IntentSenderRequest?> = _pendingWriteRequest.asStateFlow()

    private var writeRequestContinuation: CancellableContinuation<Boolean>? = null

    fun openMetadataEditor(target: MetadataEditTarget) {
        _metadataEditTarget.value = target
    }

    fun closeMetadataEditor() {
        _metadataEditTarget.value = null
        _metadataSaveState.value = MetadataSaveState.Idle
    }

    fun resetMetadataSaveState() {
        _metadataSaveState.value = MetadataSaveState.Idle
    }

    /**
     * Writes [fields] into the file(s) behind [target] -- one track, or (for an album/artist edit)
     * every track under it. Requests write access first where the platform supports asking for it
     * up front (API 30+'s createWriteRequest), and otherwise falls back to the per-file recoverable
     * access prompt Android hands back when a write is denied (API 29). Either way the actual
     * IntentSender launch has to happen from MainActivity (only an Activity can do that), so this
     * suspends on [pendingWriteRequest] being resolved via [onWriteRequestResult].
     */
    fun saveMetadata(target: MetadataEditTarget, fields: MetadataFields) {
        scope.launch {
            _metadataSaveState.value = MetadataSaveState.Saving
            val tracks = when (target) {
                is MetadataEditTarget.Track -> listOf(target.track)
                is MetadataEditTarget.Album -> target.tracks
            }
            val uris = tracks.mapNotNull { it.contentUri }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && uris.isNotEmpty()) {
                val pending = MediaStore.createWriteRequest(application.contentResolver, uris)
                val granted = awaitIntentSender(pending.intentSender)
                if (!granted) {
                    _metadataSaveState.value = MetadataSaveState.Error("Permission denied")
                    return@launch
                }
            }

            var successCount = 0
            var lastError: String? = null
            for (track in tracks) {
                // An album batch edit only ever changes the fields shared across the whole album --
                // title and track/disc number are always that one track's own. Without this,
                // saving with those fields left blank in the editor (they're hidden there for
                // exactly this reason) would blank those tags on every track in the album instead
                // of leaving them alone.
                val perTrackFields = when (target) {
                    is MetadataEditTarget.Track -> fields

                    is MetadataEditTarget.Album -> fields.copy(
                        title = track.title,
                        trackNumber = track.trackNumber,
                        discNumber = track.discNumber
                    )
                }
                var result = repository.editor.saveTrackMetadata(track, perTrackFields)
                if (result is TagSaveResult.NeedsPermission) {
                    val granted = awaitIntentSender(result.intentSender)
                    result = if (granted) {
                        repository.editor.saveTrackMetadata(track, perTrackFields)
                    } else {
                        TagSaveResult.Failure("${track.title}: permission denied")
                    }
                }
                when (result) {
                    is TagSaveResult.Success -> successCount++
                    is TagSaveResult.Failure -> lastError = result.message
                    is TagSaveResult.NeedsPermission -> lastError = "${track.title}: permission denied"
                }
            }

            if (successCount > 0) onLibraryChanged()
            _metadataSaveState.value = when {
                lastError == null -> MetadataSaveState.Done(successCount, tracks.size)
                successCount > 0 -> MetadataSaveState.Error("Saved $successCount of ${tracks.size} -- $lastError")
                else -> MetadataSaveState.Error(lastError)
            }
        }
    }

    /** Called by MainActivity once it's launched the IntentSender from [pendingWriteRequest] and gotten a result. */
    fun onWriteRequestResult(granted: Boolean) {
        _pendingWriteRequest.value = null
        writeRequestContinuation?.let { if (it.isActive) it.resume(granted) { _, _, _ -> } }
        writeRequestContinuation = null
    }

    suspend fun awaitIntentSender(intentSender: android.content.IntentSender): Boolean = suspendCancellableCoroutine { continuation ->
        writeRequestContinuation = continuation
        _pendingWriteRequest.value = IntentSenderRequest.Builder(intentSender).build()
    }
}
