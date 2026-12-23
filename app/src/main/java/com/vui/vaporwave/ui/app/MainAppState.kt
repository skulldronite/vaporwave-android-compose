package com.vui.vaporwave.ui.app

import android.net.Uri
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState

/** What [MainApp] itself holds: the pieces its pages and overlays share. */
@Stable
internal class MainAppState(
    val launchers: AppLaunchers,
    val reachability: ReachabilityState,
    val sheet: SheetController,
    val handoff: NowPlayingHandoff,
    // Hoisted this high (rather than rememberLazyListState() inside TracksList itself) because LibraryScreen is
    // disposed and recomposed from scratch whenever the user navigates to another destination and back; a list
    // state owned inside that composition would silently reset to the top every time.
    val tracksListState: LazyListState,
) {
    var showColourPicker by mutableStateOf(false)

    // Bumped (any distinct value) by the "jump to Tracks" back handler -- see LibraryScreen's scrollToTracksSignal
    // for why this is its own one-shot signal rather than just setting the current library tab.
    var tracksJumpSignal by mutableIntStateOf(0)
}

@Composable
internal fun rememberMainAppState(
    playback: PlaybackStatus,
    metadata: MetadataEditing,
    lyrics: LyricsState,
    navigation: NavigationState,
    loadTracks: (Boolean) -> Unit,
    openAndPlayUri: (Uri) -> Unit,
): MainAppState {
    val launchers = rememberAppLaunchers(playback, metadata, lyrics, loadTracks, openAndPlayUri)
    val reachability = rememberReachabilityState()
    val sheet = rememberSheetController(navigation)
    val handoff = remember { NowPlayingHandoff() }
    val tracksListState = rememberLazyListState()
    return remember(launchers, reachability, sheet, handoff, tracksListState) {
        MainAppState(launchers, reachability, sheet, handoff, tracksListState)
    }
}
