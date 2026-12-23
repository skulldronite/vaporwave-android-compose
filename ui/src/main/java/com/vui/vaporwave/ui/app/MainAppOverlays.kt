package com.vui.vaporwave.ui.app

import androidx.compose.runtime.Composable
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackEffects
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData

/** Overlays are listed in their drawing order, from search to the full Now Playing sheet. */
@Composable
internal fun MainAppOverlays(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    theme: ThemeSettings,
    lyricsState: LyricsState,
    effects: PlaybackEffects,
    playbackQueue: QueueController,
    transport: TransportControls,
    metadata: MetadataEditing,
    onFetchExtendedMetadata: suspend (AudioTrack) -> ExtendedTrackMetadata,
    onDeleteTrack: (AudioTrack) -> Unit,
    sheet: SheetController,
    reachability: ReachabilityState,
    handoff: NowPlayingHandoff,
) {
    SearchOverlay(
        playback,
        navigation,
        userData,
        library,
        playbackQueue,
        transport,
        handoff,
        sheet,
    )
    LibraryDetailOverlay(
        playback,
        navigation,
        userData,
        library,
        metadata,
        playbackQueue,
        transport,
        sheet,
    )
    TrackInfoOverlays(
        navigation,
        metadata,
        onFetchExtendedMetadata,
    )
    NowPlayingHost(
        playback,
        theme,
        navigation,
        userData,
        lyricsState,
        effects,
        playbackQueue,
        transport,
        onDeleteTrack,
        sheet,
        reachability,
        handoff,
    )
}
