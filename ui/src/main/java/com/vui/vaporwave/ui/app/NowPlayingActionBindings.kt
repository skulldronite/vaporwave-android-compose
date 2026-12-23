package com.vui.vaporwave.ui.app

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.platform.LocalContext
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.model.UNKNOWN_GENRE
import com.vui.vaporwave.ui.components.nowplaying.NowPlayingActions
import com.vui.vaporwave.ui.playback.PlaybackEffects
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.screens.library.shareTrack
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData

/** Reads the latest track when an action executes, including after a queue transition. */
@Composable
internal fun rememberNowPlayingActions(
    currentTrack: () -> AudioTrack?,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    effects: PlaybackEffects,
    playbackQueue: QueueController,
    transport: TransportControls,
    onDeleteTrack: (AudioTrack) -> Unit,
    sheet: SheetController,
    reachability: ReachabilityState,
    handoff: NowPlayingHandoff,
): NowPlayingActions {
    val context = LocalContext.current
    val trackProvider by rememberUpdatedState(currentTrack)
    val pages = remember(navigation, handoff) { NowPlayingPageActions(navigation, handoff) { trackProvider() } }
    return remember(
        playback,
        navigation,
        userData,
        effects,
        playbackQueue,
        transport,
        onDeleteTrack,
        sheet,
        reachability,
        handoff,
        context,
    ) {
        NowPlayingActions(
            onToggleFavourite = { trackProvider()?.let { userData.toggleFavourite(it.id) } },
            onAddToPlaylist = { trackProvider()?.let { userData.openPlaylistPicker(it) } },
            onQueueEntryClick = { position -> playbackQueue.playQueueEntry(position) },
            onQueueMove = { from, to -> playbackQueue.moveQueueItem(from, to) },
            onQueueOpened = { playbackQueue.ensureQueueLoaded() },
            onToggleOneHandedMode = { reachability.toggleLocked() },
            onDismiss = { navigation.setNowPlayingExpanded(false) },
            onPlayPause = { transport.togglePlayPause() },
            onSeekTo = { transport.seekTo(it) },
            onSeekBy = { transport.seekBy(it) },
            onSkipNext = { transport.skipToNext() },
            onSkipPrevious = { transport.skipToPrevious() },
            onToggleRepeat = { transport.cycleRepeatMode() },
            onToggleShuffle = { transport.toggleShuffle() },
            onSetSpeedAndPitch = { speed, pitch -> effects.setSpeedAndPitch(speed, pitch) },
            onOpenEffects = pages::openEffects,
            onOpenAlbum = pages::openAlbum,
            onOpenArtist = pages::openArtist,
            onOpenGenre = pages::openGenre,
            onOpenSettings = pages::openSettings,
            onOpenTrackDetails = pages::openTrackDetails,
            onShare = { trackProvider()?.let { shareTrack(context, it) } },
            onDeleteTrack = { trackProvider()?.let { onDeleteTrack(it) } },
        )
    }
}

private class NowPlayingPageActions(
    private val navigation: NavigationState,
    private val handoff: NowPlayingHandoff,
    private val track: () -> AudioTrack?,
) {
    fun openEffects() {
        handoff.openFullPage(navigation, AppDestination.EFFECTS)
    }

    fun openSettings() {
        handoff.openFullPage(navigation, AppDestination.SETTINGS)
    }

    fun openTrackDetails() {
        track()?.let { handoff.openTrackDetails(navigation, it) }
    }

    fun openAlbum() {
        track()?.let { handoff.openDetail(navigation, LibraryDetail.Album(it.album, it.albumKey)) }
    }

    fun openArtist() {
        track()?.let { handoff.openDetail(navigation, LibraryDetail.Artist(it.artist)) }
    }

    fun openGenre() {
        track()?.let { handoff.openDetail(navigation, LibraryDetail.Genre(it.genres.firstOrNull() ?: UNKNOWN_GENRE)) }
    }
}
