package com.vui.vaporwave.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.AddToChoiceDialog
import com.vui.vaporwave.ui.components.MiniPlayer
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.showAddedToQueueToast
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/**
 * Full-screen search "card", rendered as a top-level overlay (a sibling of the Scaffold, not
 * nested inside its content slot) so it owns its own status bar and IME insets rather than
 * inheriting Scaffold's innerPadding. Uses the ambient [MaterialTheme.colorScheme], so it follows
 * dark mode and the theme toggles like every other screen.
 */
@OptIn(ExperimentalComposeUiApi::class)
@Composable
fun SearchScreen(
    query: String,
    results: ImmutableList<AudioTrack>,
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    /** Read lazily so the position tick doesn't recompose the whole search card -- see [MiniPlayer]. */
    progress: () -> Float,
    /** Bumped by the ViewModel every time openSearch() is called; keys the placeholder pick below. */
    openSequence: Int,
    onQueryChange: (String) -> Unit,
    /** The tapped result and the results in the order shown, which is the order they should play in. */
    onTrackClick: (AudioTrack, List<AudioTrack>) -> Unit,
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
    onNowPlayingDragStop: (Float) -> Unit,
    modifier: Modifier = Modifier,
    /** False while [results] still belong to an earlier query (the search is debounced). */
    isSettled: Boolean = true,
    /** False when this card is being brought back (not freshly opened), so it shouldn't raise the keyboard. */
    autoFocus: Boolean = true,
    /** Most-recent-first list of previously completed searches, shown while [query] is blank. */
    searchHistory: ImmutableList<String> = persistentListOf(),
    onHistoryEntryClick: (String) -> Unit = {},
    onRemoveHistoryEntry: (String) -> Unit = {},
    onClearHistory: () -> Unit = {},
) {
    val focusRequester = remember { FocusRequester() }

    // Opening the card should put the cursor straight in the field -- the user tapped search
    // because they intend to type immediately.
    LaunchedEffect(Unit) {
        if (autoFocus) focusRequester.requestFocus()
    }

    // Picked once per open, not per keystroke. Keyed on openSequence rather than a plain remember{}:
    // AnimatedVisibility can keep this composition alive across a close-then-reopen, which would
    // keep the same line forever.
    val placeholderHint = remember(openSequence) { pickPlaceholderHint() }

    // The result whose plus button was tapped -- the add-to chooser is open while this is set.
    var addTarget by remember { mutableStateOf<AudioTrack?>(null) }
    val isLandscape = rememberIsLandscape()
    val isImeOpen = rememberIsImeOpen()
    // The mini player's measured height, so the list's bottom padding always matches it.
    var miniPlayerHeight by remember { mutableStateOf(0.dp) }

    SearchAddChoice(addTarget, onAddToPlaylist, onAddToQueue, onDismiss = { addTarget = null })

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
        // Only the top corners round off, since this covers the full screen and its bottom
        // edge sits flush with the device's own bottom edge -- rounding there would just cut
        // into content for no visual reason.
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        // The card covers the Scaffold's own mini player, so it draws its own (below).
        Box(modifier = Modifier.fillMaxSize()) {
            val cutout = WindowInsets.displayCutout
            Column(modifier = Modifier.searchCardColumn(cutout, hasMiniPlayer = currentTrack != null)) {
                SearchHeader(
                    query = query,
                    placeholder = placeholderHint,
                    focusRequester = focusRequester,
                    onQueryChange = onQueryChange,
                    onBack = onBack,
                )
                SearchResultsBody(
                    query,
                    results,
                    currentTrack,
                    isSettled,
                    searchHistory,
                    openSequence,
                    miniPlayerHeight,
                    if (isLandscape && isImeOpen) 0.dp else miniPlayerHeight,
                    onHistoryEntryClick,
                    onRemoveHistoryEntry,
                    onClearHistory,
                    onTrackClick,
                    onShufflePlay,
                    onResultAdd = { addTarget = it },
                )
            }

            SearchMiniPlayer(
                currentTrack,
                isPlaying,
                progress,
                isLandscape,
                onPlayPauseClick,
                onSkipNextClick,
                onSkipPreviousClick,
                onExpandNowPlaying,
                onNowPlayingDragDelta,
                onNowPlayingDragStop,
                onHeightChange = { miniPlayerHeight = it },
            )
        }
    }
}

@Composable
private fun SearchAddChoice(
    target: AudioTrack?,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onDismiss: () -> Unit,
) {
    val toastContext = LocalContext.current
    target?.let { target ->
        AddToChoiceDialog(
            track = target,
            onAddToPlaylist = { onAddToPlaylist(target) },
            onAddToQueue = {
                onAddToQueue(target)
                toastContext.showAddedToQueueToast()
            },
            onDismiss = { onDismiss() },
        )
    }
}

@Composable
private fun BoxScope.SearchMiniPlayer(
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    progress: () -> Float,
    isLandscape: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onExpandNowPlaying: () -> Unit,
    onNowPlayingDragDelta: (Float) -> Unit,
    onNowPlayingDragStop: (Float) -> Unit,
    onHeightChange: (Dp) -> Unit,
) {
    val miniPlayerDensity = LocalDensity.current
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
            onDragStop = onNowPlayingDragStop,
            // imePadding() here too: this sits outside the Column's imePadding scope, so
            // without it the player stays behind the keyboard while the list reserves room
            // for it. Landscape: the keyboard takes most of the screen, so the player stays
            // put behind it instead of using up the little room left for results.
            modifier =
                Modifier
                    .align(Alignment.BottomCenter)
                    // Keeps the player clear of a landscape punch-hole/notch, like the rest of the card.
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .then(if (isLandscape) Modifier else Modifier.imePadding())
                    .onSizeChanged { size ->
                        onHeightChange(with(miniPlayerDensity) { size.height.toDp() })
                    },
        )
    }
}

@Composable
private fun rememberIsImeOpen(): Boolean {
    val density = LocalDensity.current
    val imeInsets = WindowInsets.ime
    val isOpen by remember(density) { derivedStateOf { imeInsets.getBottom(density) > 0 } }
    return isOpen
}

private fun Modifier.searchCardColumn(
    cutout: WindowInsets,
    hasMiniPlayer: Boolean,
): Modifier =
    fillMaxSize()
        .statusBarsPadding()
        // Landscape punch-hole/notch sits on a side edge -- keep the whole card clear of it.
        .windowInsetsPadding(cutout.only(WindowInsetsSides.Horizontal))
        // A full-screen overlay gets no Scaffold bottom-bar inset, so the last result could sit behind a legacy
        // 3-button nav bar. Only needed without a MiniPlayer, which applies the inset itself (and the measured
        // mini player height already includes it).
        .then(if (hasMiniPlayer) Modifier else Modifier.navigationBarsPadding())
        .imePadding()
