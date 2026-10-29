package com.vui.vaporwave.ui.screens.library

import android.content.Context
import android.content.Intent
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Portrait leaves generous room under the last row; landscape can't spare that much of its short
// viewport (Scaffold already keeps the list clear of the mini player).
@Composable
internal fun rememberListBottomPadding(): Dp = if (rememberIsLandscape()) 16.dp else 120.dp

/** How many different letters (A-Z, with everything else as one '#') the labels start with. */
internal fun distinctStartLetters(labels: List<String>): Int = labels.map { label ->
    val first = label.firstOrNull()?.uppercaseChar()
    if (first != null && first in 'A'..'Z') first else '#'
}.distinct().size

internal fun trackLabelsFor(tracks: List<AudioTrack>, sortOption: LibrarySortOption): List<String> = if (sortOption == LibrarySortOption.ARTIST) tracks.map { it.artist } else tracks.map { it.title }

/**
 * Shared alphabet-scrollbar jump behaviour for a track list: scrolls to the target row *and*
 * briefly flashes it, so the highlight is actually visible even when the target isn't already on
 * screen (a highlight with no scroll is invisible off-screen -- the whole point of an A-Z index
 * is jumping to rows you can't currently see). Returns the currently highlighted track id (if
 * any, for TrackItem's isHighlighted) and the (index) -> Unit callback to hand the scrollbar.
 * Centralized so every track list -- Tracks, Favourites, and album/artist detail -- shares one
 * implementation instead of three near-identical copies.
 *
 * [indexOffset] shifts the scrollToItem target only -- album/artist detail's header now lives as
 * a real item 0 in the same LazyColumn, so a track at position N in [tracks] is list item N + 1;
 * Tracks/Favourites have no such header item and leave this at the default 0. Highlighting still
 * indexes into [tracks] directly (untouched by the offset), since that list has no header entry.
 */
@Composable
internal fun rememberTrackHighlight(
    tracks: List<AudioTrack>,
    listState: LazyListState,
    indexOffset: Int = 0
): Pair<Long?, (Int) -> Unit> {
    val coroutineScope = rememberCoroutineScope()
    var highlightedTrackId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(highlightedTrackId) {
        if (highlightedTrackId != null) {
            delay(900)
            highlightedTrackId = null
        }
    }
    val onJump: (Int) -> Unit = { index ->
        highlightedTrackId = tracks.getOrNull(index)?.id
        coroutineScope.launch { listState.scrollToItem(index + indexOffset) }
    }
    return highlightedTrackId to onJump
}

/**
 * Same jump-and-flash behaviour as [rememberTrackHighlight], for the Albums/Artists lists, which
 * have no numeric id to key off -- their own display name (already unique enough to key the
 * LazyColumn's items()) doubles as the highlight key here.
 */
@Composable
internal fun rememberNameHighlight(
    names: List<String>,
    listState: LazyListState,
    indexOffset: Int = 0
): Pair<String?, (Int) -> Unit> {
    val coroutineScope = rememberCoroutineScope()
    var highlightedName by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(highlightedName) {
        if (highlightedName != null) {
            delay(900)
            highlightedName = null
        }
    }
    val onJump: (Int) -> Unit = { index ->
        highlightedName = names.getOrNull(index)
        coroutineScope.launch { listState.scrollToItem(index + indexOffset) }
    }
    return highlightedName to onJump
}

/** Hands the track's own file off to whatever the user picks from the system share sheet. */
fun shareTrack(context: Context, track: AudioTrack) {
    val uri = track.contentUri ?: return
    val intent = Intent(Intent.ACTION_SEND).apply {
        type = track.mimeType ?: "audio/*"
        putExtra(Intent.EXTRA_STREAM, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(intent, track.title))
}
