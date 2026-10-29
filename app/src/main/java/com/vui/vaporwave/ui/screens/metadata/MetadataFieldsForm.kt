package com.vui.vaporwave.ui.screens.metadata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** The text fields. An album edit shares the album-wide ones and has no per-track fields. */
@Composable
internal fun MetadataFieldsForm(
    form: MetadataFormState,
    isAlbumTarget: Boolean,
    isSaving: Boolean,
    encodingType: String?
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (!isAlbumTarget) {
            LabeledField(label = "Title", value = form.title, onValueChange = { form.title = it }, enabled = !isSaving)
        }
        LabeledField(label = "Artist", value = form.artist, onValueChange = { form.artist = it }, enabled = !isSaving)
        LabeledField(label = "Album", value = form.album, onValueChange = { form.album = it }, enabled = !isSaving)
        LabeledField(
            label = "Album Artist",
            value = form.albumArtist,
            onValueChange = { form.albumArtist = it },
            enabled = !isSaving
        )
        LabeledField(label = "Genre", value = form.genre, onValueChange = { form.genre = it }, enabled = !isSaving)
        LabeledField(
            label = "Recording Date",
            value = form.recordingDate,
            onValueChange = { form.recordingDate = it },
            enabled = !isSaving
        )
        if (!isAlbumTarget) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LabeledField(
                    label = "Track Number",
                    value = form.trackNumber,
                    onValueChange = { form.trackNumber = it.filter(Char::isDigit) },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f)
                )
                LabeledField(
                    label = "Disk Number",
                    value = form.discNumber,
                    onValueChange = { form.discNumber = it.filter(Char::isDigit) },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f)
                )
            }
            if (encodingType != null) {
                Column {
                    Text(
                        text = "Encoding Type",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = encodingType,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = "Read-only -- changing this would mean re-encoding the audio itself, not just its tags.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun LabeledField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        modifier = modifier.fillMaxWidth()
    )
}
