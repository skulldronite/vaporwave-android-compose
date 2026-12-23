package com.vui.vaporwave.ui.screens.metadata

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp

// A track or disc number is at most this many digits: longer would not fit an Int and would be saved as 0.
private const val MAX_NUMBER_DIGITS = 4

private val NAME_KEYBOARD = KeyboardOptions(capitalization = KeyboardCapitalization.Words, imeAction = ImeAction.Next)
private val NUMBER_KEYBOARD = KeyboardOptions(keyboardType = KeyboardType.Number, imeAction = ImeAction.Next)

/** The text fields. An album edit shares the album-wide ones and has no per-track fields. */
@Composable
internal fun MetadataFieldsForm(
    form: MetadataFormState,
    isAlbumTarget: Boolean,
    isSaving: Boolean,
    encodingType: String?,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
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
            enabled = !isSaving,
        )
        LabeledField(label = "Genre", value = form.genre, onValueChange = { form.genre = it }, enabled = !isSaving)
        LabeledField(
            label = "Recording Date",
            value = form.recordingDate,
            onValueChange = { form.recordingDate = it },
            enabled = !isSaving,
            // The last field of an album edit: Done instead of Next.
            keyboardOptions = KeyboardOptions(imeAction = if (isAlbumTarget) ImeAction.Done else ImeAction.Next),
        )
        if (!isAlbumTarget) {
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                LabeledField(
                    label = "Track Number",
                    value = form.trackNumber,
                    onValueChange = { form.trackNumber = it.filter(Char::isDigit).take(MAX_NUMBER_DIGITS) },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = NUMBER_KEYBOARD,
                )
                LabeledField(
                    label = "Disc Number",
                    value = form.discNumber,
                    onValueChange = { form.discNumber = it.filter(Char::isDigit).take(MAX_NUMBER_DIGITS) },
                    enabled = !isSaving,
                    modifier = Modifier.weight(1f),
                    keyboardOptions = NUMBER_KEYBOARD.copy(imeAction = ImeAction.Done),
                )
            }
            if (encodingType != null) {
                EncodingDetails(encodingType)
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
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = NAME_KEYBOARD,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        singleLine = true,
        enabled = enabled,
        keyboardOptions = keyboardOptions,
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun EncodingDetails(encodingType: String) {
    Column {
        Text(
            text = "Encoding Type",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = encodingType,
            style = MaterialTheme.typography.bodyLarge,
        )
        Text(
            text = "Read-only -- changing this would mean re-encoding the audio itself, not just its tags.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
