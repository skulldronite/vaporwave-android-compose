package com.vui.vaporwave.ui.state

import android.app.Application
import android.content.IntentSender
import android.os.Build
import android.provider.MediaStore
import androidx.activity.result.IntentSenderRequest
import androidx.compose.runtime.Stable
import com.vui.vaporwave.ArtworkCache
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.data.tagging.TagSaveResult
import com.vui.vaporwave.data.tagging.forAlbumTrack
import com.vui.vaporwave.mediaAccess
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.model.MetadataSaveState
import com.vui.vaporwave.model.metadataSaveOutcome
import kotlinx.coroutines.CancellableContinuation
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine

/** Metadata editing and the write-consent flow scoped storage requires. */
@Stable
class MetadataEditing(
    private val application: Application,
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val onLibraryChanged: () -> Unit,
) {
    private val _metadataEditTarget = MutableStateFlow<MetadataEditTarget?>(null)

    val metadataEditTarget: StateFlow<MetadataEditTarget?> = _metadataEditTarget.asStateFlow()

    private val _metadataSaveState = MutableStateFlow<MetadataSaveState>(MetadataSaveState.Idle)

    val metadataSaveState: StateFlow<MetadataSaveState> = _metadataSaveState.asStateFlow()

    // Surfaced to AppLaunchers, which is the only place that can actually launch an IntentSender
    // (createWriteRequest's consent dialog, or the recoverable-access dialog Android hands back
    // when a write is denied) -- the coroutine driving saveMetadata suspends on
    // writeRequestContinuation until AppLaunchers reports back via onWriteRequestResult.
    private val _pendingWriteRequest = MutableStateFlow<IntentSenderRequest?>(null)

    val pendingWriteRequest: StateFlow<IntentSenderRequest?> = _pendingWriteRequest.asStateFlow()

    private var writeRequestContinuation: CancellableContinuation<Boolean>? = null

    fun openMetadataEditor(target: MetadataEditTarget) {
        // A result left over from the previous edit must not close or colour the new editor.
        _metadataSaveState.value = MetadataSaveState.Idle
        _metadataEditTarget.value = target
    }

    fun closeMetadataEditor() {
        _metadataEditTarget.value = null
        _metadataSaveState.value = MetadataSaveState.Idle
    }

    /**
     * Writes [fields] into the file(s) behind [target] -- one track, or (for an album/artist edit)
     * every track under it. Requests write access first where the platform supports asking for it
     * up front (API 30+'s createWriteRequest), and otherwise falls back to the per-file recoverable
     * access prompt Android hands back when a write is denied (API 29). Either way the actual
     * IntentSender launch has to happen from the UI (only an Activity can do that), so this
     * suspends on [pendingWriteRequest] being resolved via [onWriteRequestResult].
     */
    fun saveMetadata(
        target: MetadataEditTarget,
        fields: MetadataFields,
        baseline: MetadataFields,
    ) {
        // A second save while one is running would fight it over the permission dialog.
        if (_metadataSaveState.value is MetadataSaveState.Saving) return
        scope.launch {
            val tracks =
                when (target) {
                    is MetadataEditTarget.Track -> listOf(target.track)
                    is MetadataEditTarget.Album -> target.tracks
                }
            _metadataSaveState.value = MetadataSaveState.Saving(done = 0, total = tracks.size)
            if (!requestWriteAccess(tracks)) return@launch

            var successCount = 0
            val errors = mutableListOf<String>()
            for ((index, track) in tracks.withIndex()) {
                // An album edit only applies what the user changed: every other field (and the
                // title and track/disc numbers, which the form doesn't offer) stays that track's own.
                val perTrackFields =
                    when (target) {
                        is MetadataEditTarget.Track -> {
                            fields.forTrackEdit(baseline)
                        }

                        is MetadataEditTarget.Album -> {
                            fields.forAlbumTrack(baseline, track, repository.resolver.fetchExtendedMetadata(track))
                        }
                    }
                val result = saveWithConsent(track, perTrackFields)
                when (result) {
                    is TagSaveResult.Success -> successCount++
                    is TagSaveResult.Failure -> errors += result.message
                    is TagSaveResult.NeedsPermission -> errors += "${track.title}: permission denied"
                }
                _metadataSaveState.value = MetadataSaveState.Saving(done = index + 1, total = tracks.size)
            }

            if (successCount > 0) {
                // New cover art keeps the same art URI, so every cached copy of the old one is retired.
                if (fields.artworkJpeg != null) ArtworkCache.bump()
                onLibraryChanged()
            }
            _metadataSaveState.value = metadataSaveOutcome(successCount, tracks.size, errors)
        }
    }

    private suspend fun requestWriteAccess(tracks: List<AudioTrack>): Boolean {
        // Only MediaStore files support an upfront write request.
        val uris = tracks.mapNotNull { it.contentUri }.filter { it.authority == MediaStore.AUTHORITY }
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R || uris.isEmpty()) return true
        val request =
            mediaAccess("Request metadata write consent") {
                MediaStore.createWriteRequest(application.contentResolver, uris)
            }.getOrNull()
        val granted = request != null && awaitIntentSender(request.intentSender)
        if (!granted) {
            val reason = if (request == null) "Couldn't ask for permission to edit these files" else "Permission denied"
            _metadataSaveState.value = MetadataSaveState.Error(reason)
        }
        return granted
    }

    private suspend fun saveWithConsent(
        track: AudioTrack,
        fields: MetadataFields,
    ): TagSaveResult {
        val result = repository.editor.saveTrackMetadata(track, fields)
        if (result !is TagSaveResult.NeedsPermission) return result
        return if (awaitIntentSender(result.intentSender)) {
            repository.editor.saveTrackMetadata(track, fields)
        } else {
            TagSaveResult.Failure("${track.title}: permission denied")
        }
    }

    /** Called by AppLaunchers once it's launched the IntentSender from [pendingWriteRequest] and gotten a result. */
    fun onWriteRequestResult(granted: Boolean) {
        _pendingWriteRequest.value = null
        writeRequestContinuation?.let { if (it.isActive) it.resume(granted) { _, _, _ -> } }
        writeRequestContinuation = null
    }

    /**
     * Shows the system consent dialog for [intentSender] and waits for the answer. Only one dialog can
     * be open at a time: while another is, this answers "denied" at once instead of replacing it.
     */
    suspend fun awaitIntentSender(intentSender: IntentSender): Boolean {
        if (writeRequestContinuation != null) return false
        return suspendCancellableCoroutine { continuation ->
            writeRequestContinuation = continuation
            continuation.invokeOnCancellation {
                if (writeRequestContinuation === continuation) {
                    writeRequestContinuation = null
                    _pendingWriteRequest.value = null
                }
            }
            _pendingWriteRequest.value = IntentSenderRequest.Builder(intentSender).build()
        }
    }
}
