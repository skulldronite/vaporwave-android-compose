package com.vui.vaporwave.ui.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import com.vui.vaporwave.model.AudioTrack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

// Up to this many tracks a sort costs less than a frame, so it is done inline and the first frame
// is already in order; a larger list is sorted off the main thread.
private const val INLINE_SORT_LIMIT = 500

/**
 * [tracks] ordered by [sortOption], or as given when [enabled] is false. A long list keeps showing
 * the previous order until the new one is ready instead of blocking composition on the sort.
 */
@Composable
internal fun rememberSortedTracks(
    tracks: ImmutableList<AudioTrack>,
    sortOption: LibrarySortOption,
    enabled: Boolean,
): ImmutableList<AudioTrack> {
    if (!enabled) return tracks
    return rememberSorted(tracks, sortOption) { sortTracks(it, sortOption) }
}

/** [tracks] put in order by [sort], redone whenever [tracks] or [key] changes; see [rememberSortedTracks]. */
@Composable
internal fun <K> rememberSorted(
    tracks: ImmutableList<AudioTrack>,
    key: K,
    sort: (List<AudioTrack>) -> List<AudioTrack>,
): ImmutableList<AudioTrack> {
    if (tracks.size <= INLINE_SORT_LIMIT) {
        return remember(tracks, key) { sort(tracks).toImmutableList() }
    }
    var sorted by remember { mutableStateOf(tracks) }
    val currentSort by rememberUpdatedState(sort)
    LaunchedEffect(tracks, key) {
        val sortSnapshot = currentSort
        sorted = withContext(Dispatchers.Default) { sortSnapshot(tracks).toImmutableList() }
    }
    return sorted
}
