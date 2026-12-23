package com.vui.vaporwave.ui.screens.metadata

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.data.tagging.AudioTagWriter
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.data.tagging.MetadataPreparation
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.model.MetadataSaveState
import com.vui.vaporwave.ui.components.ImageCropperDialog
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Metadata editor for a single track, or (via [MetadataEditTarget.Album]) the shared fields of
 * every track in an album at once. Saving actually rewrites the underlying file's tags (see
 * com.vui.vaporwave.data.tagging) -- AppLaunchers owns the write-permission consent flow (only an
 * Activity can launch that), surfaced here purely as [saveState].
 *
 * [extended] must already be resolved (genre/recording date/album artist) before this is shown --
 * TrackInfoOverlays fetches it and only composes this screen once it's ready, so these fields are
 * always prefilled with the track's *current* values rather than blank placeholders. That matters
 * because every field here is a literal overwrite, not a diff: an untouched blank field would
 * silently wipe that tag on save.
 */
@Composable
fun MetadataEditorScreen(
    target: MetadataEditTarget,
    extended: ExtendedTrackMetadata,
    saveState: MetadataSaveState,
    onSave: (edited: MetadataFields, baseline: MetadataFields) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val isAlbumTarget = target is MetadataEditTarget.Album
    val headerTitle = if (isAlbumTarget) "Edit Album" else "Edit Track"
    val initialArtworkUri =
        when (target) {
            is MetadataEditTarget.Track -> target.track.artworkUri
            is MetadataEditTarget.Album -> target.artworkUri
        }
    val unsupportedFormat =
        (target as? MetadataEditTarget.Track)
            ?.track
            ?.formatBadge
            ?.takeIf { it in AudioTagWriter.unsupportedFormats }
    val encodingType = (target as? MetadataEditTarget.Track)?.track?.technicalDetails

    val form = rememberMetadataFormState(target, extended)
    var pickedImageUri by remember(target) { mutableStateOf<Uri?>(null) }

    val imagePickerLauncher =
        rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) pickedImageUri = uri
        }

    val isSaving = saveState is MetadataSaveState.Saving
    val preparation = rememberSavePreparation(target, form, onSave)
    val canSave = unsupportedFormat == null && !isSaving && !preparation.isPreparing
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding(),
    ) {
        MetadataEditorToolbar(headerTitle, isSaving, preparation.isPreparing, canSave, onBack, preparation::save)

        MetadataSaveStatus(unsupportedFormat, preparation.error, saveState)
        MetadataEditorBody(
            form,
            initialArtworkUri,
            isSaving,
            isAlbumTarget,
            encodingType,
            onPickImage = { imagePickerLauncher.launch("image/*") },
        )
    }

    MetadataCropDialog(pickedImageUri, onCrop = { bitmap ->
        form.croppedArtwork = bitmap
        pickedImageUri = null
    }, onDismiss = { pickedImageUri = null })
}

/** Turns the form into the fields to write (decoding artwork takes time) before handing them to [onSave]. */
@Stable
private class SavePreparation(
    private val scope: CoroutineScope,
    private val form: MetadataFormState,
    private val onSave: State<(MetadataFields, MetadataFields) -> Unit>,
) {
    var isPreparing by mutableStateOf(false)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    fun save() {
        scope.launch {
            isPreparing = true
            error = null
            try {
                when (val result = form.prepareForSave()) {
                    is MetadataPreparation.Ready -> onSave.value(result.fields, form.baseline)
                    is MetadataPreparation.Failed -> error = result.message
                }
            } finally {
                isPreparing = false
            }
        }
    }
}

@Composable
private fun rememberSavePreparation(
    target: MetadataEditTarget,
    form: MetadataFormState,
    onSave: (edited: MetadataFields, baseline: MetadataFields) -> Unit,
): SavePreparation {
    val scope = rememberCoroutineScope()
    val latestOnSave = rememberUpdatedState(onSave)
    return remember(target, form) { SavePreparation(scope, form, latestOnSave) }
}

@Composable
private fun ErrorLine(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 4.dp),
    )
}

@Composable
private fun MetadataEditorToolbar(
    headerTitle: String,
    isSaving: Boolean,
    isPreparing: Boolean,
    canSave: Boolean,
    onBack: () -> Unit,
    onSave: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onBack, enabled = !isSaving) { Text("Close") }
        Text(
            text = headerTitle,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        TextButton(
            enabled = canSave,
            onClick = onSave,
        ) {
            if (isSaving || isPreparing) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
            } else {
                Text("Save")
            }
        }
    }
}

@Composable
private fun ColumnScope.MetadataSaveStatus(
    unsupportedFormat: String?,
    preparationError: String?,
    saveState: MetadataSaveState,
) {
    if (unsupportedFormat != null) {
        ErrorLine("Editing $unsupportedFormat tags isn't supported.")
    }
    preparationError?.let { ErrorLine(it) }
    if (preparationError == null && saveState is MetadataSaveState.Error) {
        ErrorLine(saveState.message)
    }
    if (saveState is MetadataSaveState.Saving && saveState.total > 1) {
        Text(
            text = "Saving ${saveState.done} of ${saveState.total}\u2026",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
        )
    }
}

@Composable
private fun MetadataCropDialog(
    pickedImageUri: Uri?,
    onCrop: (Bitmap) -> Unit,
    onDismiss: () -> Unit,
) {
    pickedImageUri?.let { picked ->
        ImageCropperDialog(
            imageUri = picked,
            onCrop = onCrop,
            onDismiss = onDismiss,
        )
    }
}
