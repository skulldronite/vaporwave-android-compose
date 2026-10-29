package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
internal fun TracksList(
    tracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    searchQuery: String,
    onTrackClick: (AudioTrack) -> Unit,
    onOpenFileClick: () -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit = {},
    onAddToPlaylist: (AudioTrack) -> Unit = {},
    onShare: (AudioTrack) -> Unit = {},
    onOpenTrackDetails: (AudioTrack) -> Unit = {},
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState()
) {
    if (tracks.isEmpty()) {
        Box(
            modifier = modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.size(64.dp)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text(
                    text = if (searchQuery.isNotEmpty()) "No tracks match '$searchQuery'" else "No tracks found",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenFileClick) {
                    Text("Pick Audio File from Device")
                }
            }
        }
    } else {
        var sortOption by remember { mutableStateOf(LibrarySortOption.NAME) }
        // Sorting runs off the main thread and keeps the previous ordering on screen until the
        // new one is ready, rather than blocking composition -- a several-thousand-track library
        // sorted synchronously here was landing squarely on the frames the pager needs to settle
        // its swipe animation on, which is what made switching tabs (this list is torn down and
        // re-sorted from scratch every time it's re-entered) read as janky/stuck.
        var sortedTracks by remember { mutableStateOf(tracks) }
        LaunchedEffect(tracks, sortOption) {
            sortedTracks = withContext(Dispatchers.Default) { sortTracks(tracks, sortOption) }
        }

        val canScroll by remember {
            derivedStateOf { listState.layoutInfo.totalItemsCount > listState.layoutInfo.visibleItemsInfo.size }
        }
        val (highlightedTrackId, onAlphabetJump) = rememberTrackHighlight(sortedTracks, listState, indexOffset = 1)

        // Brings the now-playing track into view when returning to this tab after it was started
        // somewhere this list isn't visible from (Search in particular -- playing a result there
        // and backing out used to land back on whatever scroll position this list happened to be
        // at, with no indication of where the playing track actually was). +1 to land on the
        // right list item: index 0 is the toolbar (see item(key = "toolbar") below), not a track.
        // Skipped when the row's already on screen so this can't fight the user's own scroll on
        // every ordinary track change (e.g. skip next/previous while idly browsing this list).
        LaunchedEffect(currentTrack?.id) {
            val targetId = currentTrack?.id ?: return@LaunchedEffect
            val trackIndex = sortedTracks.indexOfFirst { it.id == targetId }
            if (trackIndex < 0) return@LaunchedEffect
            val listIndex = trackIndex + 1
            val alreadyVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == listIndex }
            if (!alreadyVisible) {
                listState.animateScrollToItem(listIndex)
            }
        }

        // The toolbar is a real item (index 0) in the LazyColumn below rather than a separate
        // AnimatedVisibility sibling of a Modifier.weight(1f) list. That older pattern meant the
        // list's own height constraint changed on every frame of the toolbar's collapse
        // animation (weight resolves against the sibling's current measured size), forcing a full
        // re-measure of the LazyColumn's visible item window each frame -- exactly the moment
        // scrolling starts, which is when jank is most noticeable. Making the toolbar scroll away
        // as ordinary list content means the LazyColumn's own size never changes.
        Box(modifier = modifier.fillMaxSize()) {
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    bottom = rememberListBottomPadding(),
                    top = 4.dp,
                    end = if (canScroll) alphabetScrollbarReserve() else 8.dp
                ),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item(key = "toolbar", contentType = "toolbar") {
                    LibraryToolbar(
                        sortOption = sortOption,
                        onSortOptionSelected = { sortOption = it },
                        onShuffleClick = { onShufflePlay(sortedTracks) },
                        availableSortOptions = TRACK_LIST_SORT_OPTIONS
                    )
                }

                items(
                    items = sortedTracks,
                    key = { it.id }
                ) { track ->
                    val isPlayingThis = currentTrack?.id == track.id
                    TrackItem(
                        track = track,
                        isPlayingThisTrack = isPlayingThis,
                        onClick = { onTrackClick(track) },
                        modifier = Modifier.padding(start = 8.dp),
                        isHighlighted = track.id == highlightedTrackId,
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onShare = { onShare(track) },
                        onTrackDetails = { onOpenTrackDetails(track) }
                    )
                }
            }

            if (canScroll) {
                AlphabetScrollbar(
                    labels = remember(sortedTracks, sortOption) { trackLabelsFor(sortedTracks, sortOption) },
                    onJump = onAlphabetJump,
                    modifier = Modifier
                        .align(Alignment.CenterEnd)
                        .fillMaxHeight()
                )
            }
        }
    }
}
