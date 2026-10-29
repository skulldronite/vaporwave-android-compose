package com.vui.vaporwave.ui.screens.metadata

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.data.tagging.AudioTagWriter
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.ui.MetadataEditTarget
import com.vui.vaporwave.ui.MetadataSaveState
import com.vui.vaporwave.ui.components.ImageCropperDialog
import com.vui.vaporwave.ui.rememberIsLandscape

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
    onSave: (MetadataFields) -> Unit,
    onBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isAlbumTarget = target is MetadataEditTarget.Album
    val headerTitle = if (isAlbumTarget) "Edit Album" else "Edit Track"
    val initialArtworkUri = when (target) {
        is MetadataEditTarget.Track -> target.track.artworkUri
        is MetadataEditTarget.Album -> target.artworkUri
    }
    val unsupportedFormat = (target as? MetadataEditTarget.Track)
        ?.track?.formatBadge
        ?.takeIf { it in AudioTagWriter.unsupportedFormats }
    val encodingType = (target as? MetadataEditTarget.Track)?.track?.technicalDetails

    val form = rememberMetadataFormState(target, extended)
    var pickedImageUri by remember(target) { mutableStateOf<Uri?>(null) }

    val imagePickerLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) pickedImageUri = uri
    }

    val isSaving = saveState is MetadataSaveState.Saving
    val canSave = unsupportedFormat == null && !isSaving

    Column(
        modifier = modifier
            .fillMaxSize()
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            TextButton(onClick = onBack, enabled = !isSaving) { Text("Close") }
            Text(
                text = headerTitle,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            TextButton(enabled = canSave, onClick = { onSave(form.toFields()) }) {
                if (isSaving) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                } else {
                    Text("Save")
                }
            }
        }

        if (unsupportedFormat != null) {
            ErrorLine("Editing $unsupportedFormat tags isn't supported.")
        }
        if (saveState is MetadataSaveState.Error) {
            ErrorLine(saveState.message)
        }

        // Artwork with its pencil badge, and the field list, as lambdas so portrait (one scrolling
        // list) and landscape (artwork left, fields right) share a single definition of each.
        val artworkEditor: @Composable (Dp) -> Unit = { artSize ->
            MetadataArtworkEditor(
                artSize = artSize,
                croppedArtwork = form.croppedArtwork,
                initialArtworkUri = initialArtworkUri,
                isSaving = isSaving,
                onPickImage = { imagePickerLauncher.launch("image/*") }
            )
        }
        val fieldsContent: @Composable () -> Unit = {
            MetadataFieldsForm(form, isAlbumTarget, isSaving, encodingType)
        }

        if (rememberIsLandscape()) {
            Row(modifier = Modifier.fillMaxSize()) {
                Column(
                    modifier = Modifier
                        .weight(0.42f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    artworkEditor(220.dp)
                }
                Column(
                    modifier = Modifier
                        .weight(0.58f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(bottom = 16.dp)
                ) {
                    fieldsContent()
                }
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp)
            ) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        artworkEditor(200.dp)
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                item { fieldsContent() }
            }
        }
    }

    if (pickedImageUri != null) {
        ImageCropperDialog(
            imageUri = pickedImageUri!!,
            onCropped = { bitmap ->
                form.croppedArtwork = bitmap
                pickedImageUri = null
            },
            onDismiss = { pickedImageUri = null }
        )
    }
}

@Composable
private fun ErrorLine(message: String) {
    Text(
        text = message,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.error,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 4.dp)
    )
}
