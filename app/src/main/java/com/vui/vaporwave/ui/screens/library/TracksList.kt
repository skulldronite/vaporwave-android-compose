package com.vui.vaporwave.ui.screens.library

import android.os.SystemClock
import androidx.compose.foundation.interaction.DragInteraction
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

// How long after the user last dragged or jumped in the list it stops following the playing song.
private const val RECENT_BROWSE_MS = 15_000L

/**
 * A sortable list of tracks with the sort / shuffle toolbar and an A-Z scrollbar: the Tracks tab, and
 * the Favourites tab with its own empty state ([emptyIcon], [emptyMessage]). [onTrackClick] receives the
 * list as shown, which is the order it plays in. The open-file button shows only when [onOpenFileClick]
 * is given and no search is active; [onOpenSettingsClick] adds a button to Settings for when the audio
 * permission was refused.
 */
@Composable
internal fun TracksList(
    tracks: ImmutableList<AudioTrack>,
    currentTrack: AudioTrack?,
    searchQuery: String,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    modifier: Modifier = Modifier,
    onOpenFileClick: (() -> Unit)? = null,
    onOpenSettingsClick: (() -> Unit)? = null,
    onAddToQueue: (AudioTrack) -> Unit = {},
    onAddToPlaylist: (AudioTrack) -> Unit = {},
    onShare: (AudioTrack) -> Unit = {},
    onOpenTrackDetails: (AudioTrack) -> Unit = {},
    emptyIcon: ImageVector = Icons.Default.MusicNote,
    emptyMessage: String? = null,
    showDuration: Boolean = false,
    listState: LazyListState = rememberLazyListState(),
) {
    // Declared before the empty check, so a search with no matches does not reset the chosen sort.
    var sortOption by rememberSaveable { mutableStateOf(LibrarySortOption.NAME) }
    if (tracks.isEmpty()) {
        EmptyTracks(
            icon = emptyIcon,
            message =
                emptyMessage ?: if (searchQuery.isNotEmpty()) "No tracks match '$searchQuery'" else "No tracks found",
            onOpenFileClick = onOpenFileClick.takeIf { searchQuery.isEmpty() },
            onOpenSettingsClick = onOpenSettingsClick,
            modifier = modifier,
        )
        return
    }

    val sortedTracks = rememberSortedTracks(tracks, sortOption, enabled = true)
    val canScroll by rememberListCanScroll(listState)

    val (highlightedTrackId, onAlphabetJump) = rememberTrackBrowsing(listState, sortedTracks, currentTrack?.id)

    // The toolbar is a real list item rather than a sibling above a weighted list: a sibling that
    // animates its height changes the list's own constraints every frame, re-measuring it exactly
    // when scrolling starts. As ordinary content it scrolls away and the list's size never changes.
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    bottom = rememberListBottomPadding(),
                    top = 4.dp,
                    end = if (canScroll) alphabetScrollbarReserve() else 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "toolbar", contentType = "toolbar") {
                LibraryToolbar(
                    sortOption = sortOption,
                    onSortOptionSelect = { sortOption = it },
                    onShuffleClick = { onShufflePlay(sortedTracks) },
                    availableSortOptions =
                        remember(TRACK_LIST_SORT_OPTIONS) {
                            (TRACK_LIST_SORT_OPTIONS).toImmutableList()
                        },
                )
            }

            items(items = sortedTracks, key = { it.id }) { track ->
                BrowsingTrackRow(
                    track,
                    currentTrack?.id,
                    highlightedTrackId,
                    showDuration,
                    onClick = { onTrackClick(track, sortedTracks) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onShare = { onShare(track) },
                    onOpenTrackDetails = { onOpenTrackDetails(track) },
                )
            }
        }

        if (canScroll) {
            TrackAlphabetScrollbar(sortedTracks, sortOption, onAlphabetJump)
        }
    }
}

@Composable
private fun BoxScope.TrackAlphabetScrollbar(
    sortedTracks: ImmutableList<AudioTrack>,
    sortOption: LibrarySortOption,
    onJump: (Int) -> Unit,
) {
    AlphabetScrollbar(
        labels = remember(sortedTracks, sortOption) { trackLabelsFor(sortedTracks, sortOption).toImmutableList() },
        onJump = onJump,
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
    )
}

@Composable
private fun EmptyTracks(
    icon: ImageVector,
    message: String,
    onOpenFileClick: (() -> Unit)?,
    onOpenSettingsClick: (() -> Unit)?,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.outline,
                modifier = Modifier.size(64.dp),
            )
            Spacer(modifier = Modifier.height(16.dp))
            Text(
                text = message,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
            if (onOpenSettingsClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenSettingsClick) {
                    Text("Open app settings")
                }
            }
            if (onOpenFileClick != null) {
                Spacer(modifier = Modifier.height(12.dp))
                Button(onClick = onOpenFileClick) {
                    Text("Pick Audio File from Device")
                }
            }
        }
    }
}

@Composable
private fun rememberTrackBrowsing(
    listState: LazyListState,
    sortedTracks: ImmutableList<AudioTrack>,
    currentTrackId: Long?,
): Pair<Long?, (Int) -> Unit> {
    // When the user last dragged or jumped in this list, so following the playing song (below) leaves
    // a list they are browsing alone.
    val lastBrowsedAt = remember { LongArray(1) }
    LaunchedEffect(listState) {
        listState.interactionSource.interactions.collect {
            if (it is DragInteraction.Start) lastBrowsedAt[0] = SystemClock.elapsedRealtime()
        }
    }
    val (highlightedTrackId, jumpToTrack) =
        rememberTrackHighlight(
            remember(sortedTracks) {
                (sortedTracks).toImmutableList()
            },
            listState,
            indexOffset = 1,
        )
    val onAlphabetJump: (Int) -> Unit = { index ->
        lastBrowsedAt[0] = SystemClock.elapsedRealtime()
        jumpToTrack(index)
    }

    // Brings the playing track into view when it changes somewhere this list is not being used --
    // Search in particular, where playing a result and backing out should land on that song. +1 for
    // the toolbar, which is list item 0. Skipped while the row is already on screen, and while the
    // user is browsing, so a song ending never pulls the list away from where they are looking.
    LaunchedEffect(currentTrackId) {
        val targetId = currentTrackId ?: return@LaunchedEffect
        if (SystemClock.elapsedRealtime() - lastBrowsedAt[0] < RECENT_BROWSE_MS) return@LaunchedEffect
        val trackIndex = sortedTracks.indexOfFirst { it.id == targetId }
        if (trackIndex < 0) return@LaunchedEffect
        val listIndex = trackIndex + 1
        val alreadyVisible = listState.layoutInfo.visibleItemsInfo.any { it.index == listIndex }
        if (!alreadyVisible) {
            listState.animateScrollToItem(listIndex)
        }
    }

    return highlightedTrackId to onAlphabetJump
}

@Composable
private fun BrowsingTrackRow(
    track: AudioTrack,
    currentTrackId: Long?,
    highlightedTrackId: Long?,
    showDuration: Boolean,
    onClick: () -> Unit,
    onAddToQueue: () -> Unit,
    onAddToPlaylist: () -> Unit,
    onShare: () -> Unit,
    onOpenTrackDetails: () -> Unit,
) {
    TrackItem(
        track = track,
        isPlayingThisTrack = currentTrackId == track.id,
        onClick = onClick,
        modifier = Modifier.padding(start = 8.dp),
        isHighlighted = track.id == highlightedTrackId,
        showDuration = showDuration,
        onAddToQueue = onAddToQueue,
        onAddToPlaylist = onAddToPlaylist,
        onShare = onShare,
        onTrackDetails = onOpenTrackDetails,
    )
}
