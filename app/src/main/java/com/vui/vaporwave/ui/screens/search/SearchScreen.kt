package com.vui.vaporwave.ui.screens.search

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.AddToChoiceDialog
import com.vui.vaporwave.ui.components.MiniPlayer
import com.vui.vaporwave.ui.rememberIsLandscape

/**
 * Full-screen search "card", rendered as a top-level overlay (a sibling of the Scaffold, not
 * nested inside its content slot) so it owns its own status bar and IME insets rather than
 * inheriting Scaffold's innerPadding -- avoiding the double-reservation bugs that came from
 * mixing the two last time. Uses the ambient [MaterialTheme.colorScheme] inherited from the
 * app's own VaporwaveTheme wrapper, so it follows dark mode and the vaporwave/dynamic-color
 * toggle exactly like every other screen instead of a fixed light palette.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    query: String,
    results: List<AudioTrack>,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    /** Read lazily so the position tick doesn't recompose the whole search card -- see [MiniPlayer]. */
    progress: () -> Float,
    /**
     * Bumped by the ViewModel every time openSearch() is called. Used to key the placeholder
     * joke pick below -- see the comment there for why relying on this card's own composition
     * lifetime isn't reliable for that.
     */
    openSequence: Int,
    /** False when this card is being brought back (not freshly opened), so it shouldn't raise the keyboard. */
    autoFocus: Boolean = true,
    /** Most-recent-first list of previously completed searches, shown while [query] is blank. */
    searchHistory: List<String> = emptyList(),
    onHistoryEntryClick: (String) -> Unit = {},
    onRemoveHistoryEntry: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
    onQueryChange: (String) -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    /** From a result's plus button's "Playlist" choice. */
    onAddToPlaylist: (AudioTrack) -> Unit,
    /** From a result's plus button's "Queue" choice (plays after the current song). */
    onAddToQueue: (AudioTrack) -> Unit,
    onBack: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    onNowPlayingDragDelta: (Float) -> Unit,
    onNowPlayingDragStopped: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    // Opening the card should put the cursor straight in the field -- the user tapped search
    // because they intend to type immediately.
    LaunchedEffect(Unit) {
        if (autoFocus) focusRequester.requestFocus()
    }

    var sortOption by remember { mutableStateOf(SearchSortOption.TRACK_NAME) }
    var sortDirection by remember { mutableStateOf(SearchSortDirection.ASCENDING) }
    val sortedResults = remember(results, sortOption, sortDirection) {
        sortSearchResults(results, sortOption, sortDirection)
    }
    val closestMatchId = remember(results, query) { findClosestMatch(results, query)?.id }
    // The closest-match highlight is meant to point at a suggestion, not track what's actually
    // playing -- once the user has tapped *any* row (including the highlighted one itself),
    // it's served its purpose and should stop drawing attention to itself. Reset per query so a
    // fresh search can highlight again.
    var dismissedHighlightId by remember(query) { mutableStateOf<Long?>(null) }

    // Tracks which rows have already played their entrance animation, for as long as this
    // search card stays open -- LazyColumn only keeps a small buffer of off-screen items
    // composed, so scrolling a row far enough away and back disposes and recreates its
    // remember{} state, which would otherwise replay the animation every time it's scrolled
    // back into view. A plain mutable set (not observable state) is enough here: it's only ever
    // read once, at the moment a row's own remember block runs.
    val animatedTrackIds = remember { mutableSetOf<Long>() }

    // Picked once per time the card opens rather than per keystroke -- a joke that changes out
    // from under you while you're still typing would just be distracting. Keyed on openSequence
    // (bumped by the ViewModel on every openSearch() call) rather than plain remember{} --
    // AnimatedVisibility can keep this card's composition alive across a close immediately
    // followed by a reopen (its exit transition hasn't finished tearing the content down yet),
    // which meant a plain remember{} never actually re-ran and the same line stuck around no
    // matter how many times the card was reopened. Also excludes whatever was shown last time
    // (tracked outside composition so it survives across opens) so consecutive genuine opens
    // don't have a real chance of repeating the same line back to back.
    val placeholderJoke = remember(openSequence) { pickPlaceholderJoke() }

    // Measured (not a fixed guess) so the list's real bottom padding always matches the mini
    // player's actual rendered height -- see the matching pattern/comment in LibraryScreen's
    // DetailTrackList, which this mirrors.
    val miniPlayerDensity = LocalDensity.current
    // The result whose plus button was tapped -- the add-to chooser is open while this is set.
    var addTarget by remember { mutableStateOf<AudioTrack?>(null) }
    val toastContext = LocalContext.current
    val isLandscape = rememberIsLandscape()
    val imeInsets = WindowInsets.ime
    val isImeOpen by remember { derivedStateOf { imeInsets.getBottom(miniPlayerDensity) > 0 } }
    var miniPlayerHeight by remember { mutableStateOf(0.dp) }

    addTarget?.let { target ->
        AddToChoiceDialog(
            track = target,
            onAddToPlaylist = { onAddToPlaylist(target) },
            onAddToQueue = {
                onAddToQueue(target)
                Toast.makeText(toastContext, "Added to queue", Toast.LENGTH_SHORT).show()
            },
            onDismiss = { addTarget = null }
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        // Only the top corners round off, since this covers the full screen and its bottom
        // edge sits flush with the device's own bottom edge -- rounding there would just cut
        // into content for no visual reason.
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        // Boxed rather than a single Column: the search card fully covers the Scaffold's own
        // mini player underneath it, so without one drawn in here too, playing a track while
        // the search card is open leaves no visible player at all until it's closed.
        Box(modifier = Modifier.fillMaxSize()) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    // Landscape punch-hole/notch sits on a side edge -- keep the whole card clear of it.
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    // Full-screen overlay, so it never gets Scaffold's own bottom-bar inset handling
                    // -- without this, the last search result can end up behind a legacy 3-button
                    // nav bar (e.g. the Galaxy S9), which is tall and opaque unlike gesture nav's
                    // thin inset. Only needed when there's no MiniPlayer below to provide that
                    // clearance itself: MiniPlayer already applies its own navigationBarsPadding
                    // internally, which miniPlayerHeight's measurement (see below) already includes --
                    // applying it again here on top of that double-counted the inset, reserving a
                    // visibly-too-thick opaque gap above the mini player once the IME padding below
                    // stopped covering up the extra amount.
                    .then(if (currentTrack == null) Modifier.navigationBarsPadding() else Modifier)
                    .imePadding()
            ) {
                SearchHeader(
                    query = query,
                    placeholder = placeholderJoke,
                    focusRequester = focusRequester,
                    onQueryChange = onQueryChange,
                    onBack = onBack
                )
                when {
                    query.isBlank() && searchHistory.isNotEmpty() -> RecentSearches(
                        history = searchHistory,
                        onEntryClick = onHistoryEntryClick,
                        onRemoveEntry = onRemoveHistoryEntry,
                        onClearAll = onClearHistory,
                        bottomContentPadding = miniPlayerHeight
                    )

                    query.isBlank() -> SearchPrompt("Search your library by song, artist, album or format")

                    results.isEmpty() -> SearchPrompt("No tracks match \"$query\"")

                    else -> SearchResults(
                        sortedResults = sortedResults,
                        currentTrack = currentTrack,
                        closestMatchId = closestMatchId,
                        dismissedHighlightId = dismissedHighlightId,
                        animatedTrackIds = animatedTrackIds,
                        sortOption = sortOption,
                        onSortOptionSelected = { sortOption = it },
                        sortDirection = sortDirection,
                        onSortDirectionSelected = { sortDirection = it },
                        bottomPadding = if (isLandscape && isImeOpen) 0.dp else miniPlayerHeight,
                        onResultClick = { track ->
                            keyboardController?.hide()
                            dismissedHighlightId = closestMatchId
                            onTrackClick(track)
                        },
                        onResultAdd = { track ->
                            keyboardController?.hide()
                            addTarget = track
                        },
                        onShuffleClick = {
                            keyboardController?.hide()
                            onShufflePlay(sortedResults)
                        }
                    )
                }
            }

            if (currentTrack != null) {
                MiniPlayer(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    progress = progress,
                    onPlayPauseClick = onPlayPauseClick,
                    onSkipNextClick = onSkipNextClick,
                    onSkipPreviousClick = onSkipPreviousClick,
                    onExpandClick = onExpandNowPlaying,
                    onDragDelta = onNowPlayingDragDelta,
                    onDragStopped = onNowPlayingDragStopped,
                    // imePadding() here (not just on the Column above) -- without it, this sits
                    // outside the Column's own imePadding scope, so opening the keyboard shifted the
                    // list's content up (reserving a gap at its bottom for this) while this bar itself
                    // stayed pinned at the screen's true bottom, hidden behind the keyboard. That left
                    // the reserved gap sitting empty/unoccupied directly above the keyboard, showing
                    // as a plain solid-colour (background) bar where the mini player should have been.
                    // Landscape: the keyboard takes most of the screen, so the player stays put behind
                    // it instead of riding up on top of the little room that's left for results.
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // Keeps the player clear of a landscape punch-hole/notch, like the rest of the card.
                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                        .then(if (isLandscape) Modifier else Modifier.imePadding())
                        .onSizeChanged { size ->
                            miniPlayerHeight = with(miniPlayerDensity) { size.height.toDp() }
                        }
                )
            }
        }
    }
}
