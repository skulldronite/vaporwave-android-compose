package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.screens.search.SearchScreen
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/**
 * Search card: rendered as a top-level overlay rather than nested inside the Scaffold's content
 * slot, so it owns its own status bar / IME insets outright instead of inheriting Scaffold's
 * innerPadding (topBar and mini player height) -- mixing the two was the source of the
 * double-reservation bugs the previous version had.
 */
@Composable
fun SearchOverlay(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    handoff: NowPlayingHandoff,
    sheet: SheetController,
) {
    val isSearchOpen by navigation.isSearchOpen.collectAsStateWithLifecycle()

    AnimatedVisibility(
        visible = isSearchOpen && !handoff.searchParked,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
    ) {
        // Everything else is collected in here, so a closed search costs nothing when the library,
        // the playing track or the play state changes.
        SearchOverlayContent(
            playback,
            navigation,
            userData,
            library,
            playbackQueue,
            transport,
            handoff,
            sheet,
        )
    }
}

@Composable
private fun SearchOverlayContent(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    handoff: NowPlayingHandoff,
    sheet: SheetController,
) {
    val searchQuery by navigation.searchQuery.collectAsStateWithLifecycle()
    val outcome by library.searchOutcome.collectAsStateWithLifecycle()
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by playback.isPlaying.collectAsStateWithLifecycle()
    val searchOpenSequence by navigation.searchOpenSequence.collectAsStateWithLifecycle()
    val searchHistory by navigation.searchHistory.collectAsStateWithLifecycle()
    val progressProvider = rememberProgressProvider(playback)

    SearchScreen(
        query = searchQuery,
        // A blank query has no results of its own (the Tracks tab shows the library); and results
        // from an earlier query stay until the new ones arrive instead of flashing the whole library.
        results =
            remember(if (outcome.query.isBlank()) NO_RESULTS else outcome.tracks) {
                if (outcome.query.isBlank()) NO_RESULTS else outcome.tracks
            },
        isSettled = outcome.query == searchQuery,
        currentTrack = currentTrack,
        isPlaying = isPlaying,
        progress = progressProvider,
        openSequence = searchOpenSequence,
        autoFocus = !handoff.searchSkipAutoFocus,
        searchHistory = remember(searchHistory) { (searchHistory).toImmutableList() },
        onQueryChange = { navigation.setSearchQuery(it) },
        onHistoryEntryClick = { navigation.setSearchQuery(it) },
        onRemoveHistoryEntry = { navigation.removeSearchHistoryEntry(it) },
        onClearHistory = { navigation.clearSearchHistory() },
        onTrackClick = { track, shownOrder -> playbackQueue.playTrack(track, shownOrder) },
        onShufflePlay = { pool -> transport.playRandomAndShuffle(pool) },
        onAddToPlaylist = { track -> userData.openPlaylistPicker(track) },
        onAddToQueue = { track -> playbackQueue.addToQueue(track) },
        onBack = { navigation.closeSearch() },
        onPlayPauseClick = { transport.togglePlayPause() },
        onSkipNextClick = { transport.skipToNext() },
        onSkipPreviousClick = { transport.skipToPrevious() },
        onExpandNowPlaying = { navigation.setNowPlayingExpanded(true) },
        onNowPlayingDragDelta = { delta -> sheet.dragBy(delta) },
        onNowPlayingDragStop = { velocity -> sheet.settle(velocity) },
    )
}

private val NO_RESULTS = persistentListOf<AudioTrack>()
