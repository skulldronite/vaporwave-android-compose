package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.SpotlightCategory
import com.vui.vaporwave.model.sortedByName
import com.vui.vaporwave.ui.components.DeletePlaylistDialog
import com.vui.vaporwave.ui.components.RenamePlaylistDialog
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

internal class PlaylistDialogActions(
    val onRename: (Playlist) -> Unit,
    val onDelete: (Playlist) -> Unit,
)

@Composable
internal fun rememberPlaylistDialogs(
    playlists: ImmutableList<Playlist>,
    onRenamePlaylist: (Playlist, String) -> Unit,
    onDeletePlaylist: (Playlist) -> Unit,
): PlaylistDialogActions {
    // Ids rather than playlists, so an open dialog survives rotation.
    var renamingId by rememberSaveable { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable { mutableStateOf<Long?>(null) }
    playlists.find { it.id == renamingId }?.let { playlist ->
        RenamePlaylistDialog(
            playlist = playlist,
            playlists = playlists,
            onRename = { name ->
                renamingId = null
                onRenamePlaylist(playlist, name)
            },
            onDismiss = { renamingId = null },
        )
    }
    playlists.find { it.id == deletingId }?.let { playlist ->
        DeletePlaylistDialog(
            playlist = playlist,
            onDelete = {
                deletingId = null
                onDeletePlaylist(playlist)
            },
            onDismiss = { deletingId = null },
        )
    }

    return remember {
        PlaylistDialogActions(onRename = { renamingId = it.id }, onDelete = { deletingId = it.id })
    }
}
