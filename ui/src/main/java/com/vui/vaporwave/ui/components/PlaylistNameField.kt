package com.vui.vaporwave.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp

/** The longest playlist name the dialogs accept; longer ones break the tiles and rows they appear in. */
internal const val MAX_PLAYLIST_NAME_LENGTH = 60

/**
 * The name box of the create and rename dialogs: sentence capitals, a length limit, Done submits
 * through [onDone], and [takenName] is reported when [isTaken] says another playlist has it.
 */
@Composable
internal fun PlaylistNameField(
    value: TextFieldValue,
    onValueChange: (TextFieldValue) -> Unit,
    isTaken: Boolean,
    takenName: String,
    onDone: () -> Unit,
    focusRequester: FocusRequester,
    modifier: Modifier = Modifier,
) {
    Column(modifier = modifier) {
        OutlinedTextField(
            value = value,
            onValueChange = { if (it.text.length <= MAX_PLAYLIST_NAME_LENGTH) onValueChange(it) },
            placeholder = { Text("Playlist name") },
            singleLine = true,
            isError = isTaken,
            keyboardOptions =
                KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done,
                ),
            keyboardActions = KeyboardActions(onDone = { onDone() }),
            modifier =
                Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester),
        )
        if (isTaken) {
            Text(
                text = "A playlist named \"$takenName\" already exists",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.error,
                modifier = Modifier.padding(top = 4.dp, start = 4.dp),
            )
        }
    }
}
