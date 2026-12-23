package com.vui.vaporwave.ui.screens.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.vui.vaporwave.model.AudioTrack

/** What a track row's menu can do, bundled so the list builders take one parameter instead of four. */
@Stable
internal class TrackRowActions(
    val onAddToQueue: (AudioTrack) -> Unit,
    val onAddToPlaylist: (AudioTrack) -> Unit,
    val onShare: (AudioTrack) -> Unit,
    val onOpenTrackDetails: (AudioTrack) -> Unit,
)

/** The actions for a screen's rows, with sharing wired to the system share sheet. */
@Composable
internal fun rememberTrackRowActions(
    onAddToQueue: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenTrackDetails: (AudioTrack) -> Unit,
): TrackRowActions {
    val context = LocalContext.current
    return remember(onAddToQueue, onAddToPlaylist, onOpenTrackDetails, context) {
        TrackRowActions(onAddToQueue, onAddToPlaylist, { track -> shareTrack(context, track) }, onOpenTrackDetails)
    }
}

/** The number on a row's left edge: the stable display number where there is one, else the tag (0 shows blank). */
internal fun leadingNumberFor(
    track: AudioTrack,
    trackNumbers: Map<Long, Int>,
): Int = trackNumbers[track.id] ?: track.trackNumber
