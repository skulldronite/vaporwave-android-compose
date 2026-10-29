package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.screens.search.SearchScreen

/**
 * Search card: rendered as a top-level overlay rather than nested inside the Scaffold's content
 * slot, so it owns its own status bar / IME insets outright instead of inheriting Scaffold's
 * innerPadding (topBar and mini player height) -- mixing the two was the source of the
 * double-reservation bugs the previous version had.
 */
@Composable
fun SearchOverlay(
    viewModel: MusicViewModel,
    handoff: NowPlayingHandoff,
    sheet: SheetController
) {
    val isSearchOpen by viewModel.navigation.isSearchOpen.collectAsStateWithLifecycle()
    val searchQuery by viewModel.navigation.searchQuery.collectAsStateWithLifecycle()
    val tracks by viewModel.library.filteredTracks.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val searchOpenSequence by viewModel.navigation.searchOpenSequence.collectAsStateWithLifecycle()
    val searchHistory by viewModel.navigation.searchHistory.collectAsStateWithLifecycle()
    val progressProvider = rememberProgressProvider(viewModel)

    AnimatedVisibility(
        visible = isSearchOpen && !handoff.searchParked,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        SearchScreen(
            query = searchQuery,
            results = tracks,
            currentTrack = currentTrack,
            isPlaying = isPlaying,
            progress = progressProvider,
            openSequence = searchOpenSequence,
            autoFocus = !handoff.searchSkipAutoFocus,
            searchHistory = searchHistory,
            onQueryChange = { viewModel.navigation.setSearchQuery(it) },
            onHistoryEntryClick = { viewModel.navigation.setSearchQuery(it) },
            onRemoveHistoryEntry = { viewModel.navigation.removeSearchHistoryEntry(it) },
            onClearHistory = { viewModel.navigation.clearSearchHistory() },
            onTrackClick = { track -> viewModel.playbackQueue.playTrack(track, tracks) },
            onShufflePlay = { pool -> viewModel.transport.playRandomAndShuffle(pool) },
            onAddToPlaylist = { track -> viewModel.userData.openPlaylistPicker(track) },
            onAddToQueue = { track -> viewModel.playbackQueue.addToQueue(track) },
            onBack = { viewModel.navigation.closeSearch() },
            onPlayPauseClick = { viewModel.transport.togglePlayPause() },
            onSkipNextClick = { viewModel.transport.skipToNext() },
            onSkipPreviousClick = { viewModel.transport.skipToPrevious() },
            onExpandNowPlaying = { viewModel.navigation.setNowPlayingExpanded(true) },
            onNowPlayingDragDelta = { delta -> sheet.dragBy(delta) },
            onNowPlayingDragStopped = { velocity -> sheet.settle(velocity) }
        )
    }
}
