package com.vui.vaporwave.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.ui.songCountLabel
import com.vui.vaporwave.ui.state.named
import kotlinx.collections.immutable.ImmutableList

/**
 * Playlist chooser for adding a track. If no playlists exist yet, it opens straight into the
 * create-playlist form; otherwise it lists existing playlists with an option to create a new one.
 */
@Composable
fun PlaylistPickerDialog(
    playlists: ImmutableList<Playlist>,
    onSelectPlaylist: (Long) -> Unit,
    onCreatePlaylist: (String) -> Unit,
    onDismiss: () -> Unit,
) {
    var isCreating by remember { mutableStateOf(playlists.isEmpty()) }
    var newName by remember { mutableStateOf(TextFieldValue("")) }
    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(isCreating) { if (isCreating) focusRequester.requestFocus() }

    val trimmedNewName = newName.text.trim()
    val isDuplicateName = trimmedNewName.isNotEmpty() && playlists.named(trimmedNewName) != null
    val canCreate = trimmedNewName.isNotEmpty() && !isDuplicateName

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(if (isCreating) "New Playlist" else "Add to Playlist")
        },
        text = {
            if (isCreating) {
                PlaylistNameField(
                    value = newName,
                    onValueChange = { newName = it },
                    isTaken = isDuplicateName,
                    takenName = trimmedNewName,
                    onDone = { if (canCreate) onCreatePlaylist(trimmedNewName) },
                    focusRequester = focusRequester,
                )
            } else {
                PlaylistChoices(playlists, onSelectPlaylist, onCreate = { isCreating = true })
            }
        },
        confirmButton = {
            if (isCreating) {
                TextButton(
                    onClick = { onCreatePlaylist(trimmedNewName) },
                    enabled = canCreate,
                ) {
                    Text("Create & Add")
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun PlaylistChoices(
    playlists: ImmutableList<Playlist>,
    onSelectPlaylist: (Long) -> Unit,
    onCreate: () -> Unit,
) {
    Column {
        LazyColumn(modifier = Modifier.fillMaxWidth()) {
            items(playlists, key = { it.id }) { playlist ->
                PlaylistChoiceRow(playlist, onSelectPlaylist)
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer)
                    .clickable(onClick = onCreate)
                    .padding(vertical = 12.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center,
        ) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.size(8.dp))
            Text(
                text = "New Playlist",
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                fontWeight = FontWeight.Bold,
            )
        }
    }
}

@Composable
private fun PlaylistChoiceRow(
    playlist: Playlist,
    onSelectPlaylist: (Long) -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(12.dp))
                .clickable { onSelectPlaylist(playlist.id) }
                .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = Icons.AutoMirrored.Filled.QueueMusic,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
        )
        Spacer(modifier = Modifier.size(12.dp))
        Column {
            Text(playlist.name, fontWeight = FontWeight.SemiBold)
            Text(
                text = songCountLabel(playlist.trackIds.size),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
