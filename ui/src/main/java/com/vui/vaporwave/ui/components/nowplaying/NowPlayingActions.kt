package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.runtime.Immutable

/** Everything the Now Playing sheet can ask its host to do, grouped so the sheet takes one parameter for them. */
@Immutable
class NowPlayingActions(
    val onToggleFavourite: () -> Unit,
    val onAddToPlaylist: () -> Unit,
    val onQueueEntryClick: (position: Int) -> Unit,
    val onQueueMove: (from: Int, to: Int) -> Unit,
    /** Called when the queue panel is opened, so a cold-launch (empty) queue can be filled first. */
    val onQueueOpened: () -> Unit,
    val onToggleOneHandedMode: () -> Unit,
    val onDismiss: () -> Unit,
    val onPlayPause: () -> Unit,
    val onSeekTo: (Long) -> Unit,
    val onSeekBy: (Long) -> Unit,
    val onSkipNext: () -> Unit,
    val onSkipPrevious: () -> Unit,
    val onToggleRepeat: () -> Unit,
    val onToggleShuffle: () -> Unit,
    val onSetSpeedAndPitch: (Float, Float) -> Unit,
    val onOpenEffects: () -> Unit,
    val onOpenAlbum: () -> Unit,
    val onOpenArtist: () -> Unit,
    val onOpenGenre: () -> Unit,
    val onOpenSettings: () -> Unit,
    val onOpenTrackDetails: () -> Unit,
    val onShare: () -> Unit,
    val onDeleteTrack: () -> Unit,
)
