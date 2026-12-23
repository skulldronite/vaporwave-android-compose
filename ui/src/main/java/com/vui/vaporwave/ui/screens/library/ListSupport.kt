package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.nameInitial
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

// How long a row stays highlighted after an alphabet-scrollbar jump to it.
private const val HIGHLIGHT_MS = 900L

// Portrait leaves generous room under the last row; landscape can't spare that much of its short
// viewport (Scaffold already keeps the list clear of the mini player).
@Composable
@ReadOnlyComposable
internal fun rememberListBottomPadding(): Dp = if (rememberIsLandscape()) 16.dp else 120.dp

/** How many different letters (A-Z, with everything else as one '#') the labels start with. */
internal fun distinctStartLetters(labels: List<String>): Int = labels.map(::nameInitial).distinct().size

internal fun trackLabelsFor(
    tracks: List<AudioTrack>,
    sortOption: LibrarySortOption,
): List<String> =
    if (sortOption ==
        LibrarySortOption.ARTIST
    ) {
        tracks.map { it.artist }
    } else {
        tracks.map { it.title }
    }

/**
 * Jump-and-flash behaviour for an alphabet scrollbar: scrolls to the target row *and* briefly
 * highlights it, so the highlight is visible even when the target isn't on screen. Returns the
 * highlighted key (if any) and the (index) -> Unit callback to hand the scrollbar. [keyAt] says
 * which key the row at an index has; [indexOffset] is the number of list items before the first row
 * (a header), which shifts the scroll target but not the key lookup.
 */
@Composable
private fun <K : Any> rememberHighlight(
    listState: LazyListState,
    indexOffset: Int,
    keyAt: (Int) -> K?,
): Pair<K?, (Int) -> Unit> {
    val coroutineScope = rememberCoroutineScope()
    var highlighted by remember { mutableStateOf<K?>(null) }
    LaunchedEffect(highlighted) {
        if (highlighted != null) {
            delay(HIGHLIGHT_MS)
            highlighted = null
        }
    }
    val onJump: (Int) -> Unit = { index ->
        highlighted = keyAt(index)
        coroutineScope.launch { listState.scrollToItem(index + indexOffset) }
    }
    return highlighted to onJump
}

/** [rememberHighlight] for a track list, keyed by track id. Track N of [tracks] is list item N + [indexOffset]. */
@Composable
internal fun rememberTrackHighlight(
    tracks: ImmutableList<AudioTrack>,
    listState: LazyListState,
    indexOffset: Int = 0,
): Pair<Long?, (Int) -> Unit> = rememberHighlight(listState, indexOffset) { tracks.getOrNull(it)?.id }

/** [rememberHighlight] for the Albums / Artists lists, which have no numeric id: the display name is the key. */
@Composable
internal fun rememberNameHighlight(
    names: ImmutableList<String>,
    listState: LazyListState,
    indexOffset: Int = 0,
): Pair<String?, (Int) -> Unit> = rememberHighlight(listState, indexOffset) { names.getOrNull(it) }
