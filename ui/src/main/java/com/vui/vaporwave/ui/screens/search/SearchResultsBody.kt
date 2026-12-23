package com.vui.vaporwave.ui.screens.search

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.Dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.screens.library.rememberSorted
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

@Composable
internal fun SearchResultsBody(
    query: String,
    results: ImmutableList<AudioTrack>,
    currentTrack: AudioTrack?,
    isSettled: Boolean,
    searchHistory: ImmutableList<String>,
    openSequence: Int,
    historyBottomPadding: Dp,
    resultBottomPadding: Dp,
    onHistoryEntryClick: (String) -> Unit,
    onRemoveHistoryEntry: (String) -> Unit,
    onClearHistory: () -> Unit,
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onResultAdd: (AudioTrack) -> Unit,
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var sortOption by remember { mutableStateOf(SearchSortOption.TRACK_NAME) }
    var sortDirection by remember { mutableStateOf(SearchSortDirection.ASCENDING) }
    // Sorted off the main thread when the list is long: a one-letter query can match thousands.
    val sortedResults =
        rememberSorted(results, sortOption to sortDirection) {
            sortSearchResults(it, sortOption, sortDirection)
        }
    val closestMatchId = remember(results, query) { findClosestMatch(results, query)?.id }
    // The closest-match highlight points at a suggestion: once any row has been tapped it stops.
    // Reset per query so a fresh search can highlight again.
    var dismissedHighlightId by remember(query) { mutableStateOf<Long?>(null) }

    val rowEntrances = remember { RowEntranceTracker() }
    LaunchedEffect(openSequence) { rowEntrances.clear() }

    when {
        query.isBlank() && searchHistory.isNotEmpty() -> {
            RecentSearches(
                history = searchHistory,
                onEntryClick = onHistoryEntryClick,
                onRemoveEntry = onRemoveHistoryEntry,
                onClearAll = onClearHistory,
                bottomContentPadding = historyBottomPadding,
            )
        }

        query.isBlank() -> {
            SearchPrompt("Search your library by song, artist, album or format")
        }

        // The first results for this query are still being worked out.
        results.isEmpty() && !isSettled -> {
            Box(modifier = Modifier.fillMaxSize())
        }

        results.isEmpty() -> {
            SearchPrompt("No tracks match \"$query\"")
        }

        else -> {
            SearchResults(
                sortedResults = remember(sortedResults) { (sortedResults).toImmutableList() },
                currentTrack = currentTrack,
                closestMatchId = closestMatchId,
                dismissedHighlightId = dismissedHighlightId,
                rowEntrances = rowEntrances,
                sortOption = sortOption,
                onSortOptionSelect = { sortOption = it },
                sortDirection = sortDirection,
                onSortDirectionSelect = { sortDirection = it },
                bottomPadding = resultBottomPadding,
                onResultClick = { track ->
                    keyboardController?.hide()
                    dismissedHighlightId = closestMatchId
                    onTrackClick(track, sortedResults)
                },
                onResultAdd = { track ->
                    keyboardController?.hide()
                    onResultAdd(track)
                },
                onShuffleClick = {
                    keyboardController?.hide()
                    onShufflePlay(sortedResults)
                },
            )
        }
    }
}
