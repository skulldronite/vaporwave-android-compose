package com.vui.vaporwave.ui.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.ThemeMode
import com.vui.vaporwave.ui.components.MiniPlayer
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.NavigationState

/**
 * Playback progress as a 0..1 fraction, read lazily. The position ticks four times a second, so it
 * is held as a State and read inside the returned lambda only: just the composables that actually
 * draw the position (the mini player's bar, the Now Playing slider) invalidate, not the caller.
 */
@Composable
fun rememberProgressProvider(playback: PlaybackStatus): () -> Float {
    val duration by playback.duration.collectAsStateWithLifecycle()
    val positionState = playback.playbackPosition.collectAsStateWithLifecycle()
    return remember(duration) {
        {
            if (duration > 0) (positionState.value.toFloat() / duration.toFloat()).coerceIn(0f, 1f) else 0f
        }
    }
}

/** The mini player wired to the ViewModel and the Now Playing sheet's drag handling. */
@Composable
fun AppMiniPlayer(
    playback: PlaybackStatus,
    navigation: NavigationState,
    transport: TransportControls,
    sheet: SheetController,
    modifier: Modifier = Modifier,
) {
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by playback.isPlaying.collectAsStateWithLifecycle()
    MiniPlayer(
        track = currentTrack,
        isPlaying = isPlaying,
        progress = rememberProgressProvider(playback),
        onPlayPauseClick = { transport.togglePlayPause() },
        onSkipNextClick = { transport.skipToNext() },
        onSkipPreviousClick = { transport.skipToPrevious() },
        onExpandClick = { navigation.setNowPlayingExpanded(true) },
        onDragDelta = { delta -> sheet.dragBy(delta) },
        onDragStop = { velocity -> sheet.settle(velocity) },
        modifier = modifier,
    )
}

/** Whether the app is currently drawn in its dark palette, given the user's in-app theme mode. */
@Composable
@ReadOnlyComposable
fun ThemeMode.isEffectivelyDark(): Boolean =
    when (this) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
