package com.vui.vaporwave.ui.components

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.ui.state.named
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Asks for a new name for [playlist]; Rename stays disabled for a blank name or one another playlist has. */
@Composable
internal fun RenamePlaylistDialog(
    playlist: Playlist,
    playlists: ImmutableList<Playlist>,
    onRename: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    // Opens with the whole name selected and the keyboard up, so typing replaces it.
    var name by remember { mutableStateOf(TextFieldValue(playlist.name, TextRange(0, playlist.name.length))) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) { focusRequester.requestFocus() }

    val trimmed = name.text.trim()
    val isTaken = trimmed.isNotEmpty() && playlists.named(trimmed, exceptId = playlist.id) != null
    val canRename = trimmed.isNotEmpty() && !isTaken && trimmed != playlist.name

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Rename Playlist") },
        text = {
            PlaylistNameField(
                value = name,
                onValueChange = { name = it },
                isTaken = isTaken,
                takenName = trimmed,
                onDone = { if (canRename) onRename(trimmed) },
                focusRequester = focusRequester,
            )
        },
        confirmButton = {
            TextButton(onClick = { onRename(trimmed) }, enabled = canRename) {
                Text("Rename")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

/** Confirms deleting [playlist]. Only the playlist goes: the songs in it stay on the device and in the library. */
@Composable
internal fun DeletePlaylistDialog(
    playlist: Playlist,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Playlist?") },
        text = { Text("\"${playlist.name}\" will be deleted. The songs in it are not removed from your device.") },
        confirmButton = {
            TextButton(onClick = onDelete) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}
