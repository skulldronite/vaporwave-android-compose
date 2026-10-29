package com.vui.vaporwave.ui.app

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.ThemeMode
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.components.MiniPlayer

/**
 * Playback progress as a 0..1 fraction, read lazily. The position ticks four times a second, so it
 * is held as a State and read inside the returned lambda only: just the composables that actually
 * draw the position (the mini player's bar, the Now Playing slider) invalidate, not the caller.
 */
@Composable
fun rememberProgressProvider(viewModel: MusicViewModel): () -> Float {
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val positionState = viewModel.playbackPosition.collectAsStateWithLifecycle()
    return remember(duration) {
        {
            if (duration > 0) positionState.value.toFloat() / duration.toFloat() else 0f
        }
    }
}

/** The mini player wired to the ViewModel and the Now Playing sheet's drag handling. */
@Composable
fun AppMiniPlayer(
    viewModel: MusicViewModel,
    sheet: SheetController,
    modifier: Modifier = Modifier
) {
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    MiniPlayer(
        track = currentTrack,
        isPlaying = isPlaying,
        progress = rememberProgressProvider(viewModel),
        onPlayPauseClick = { viewModel.transport.togglePlayPause() },
        onSkipNextClick = { viewModel.transport.skipToNext() },
        onSkipPreviousClick = { viewModel.transport.skipToPrevious() },
        onExpandClick = { viewModel.navigation.setNowPlayingExpanded(true) },
        onDragDelta = { delta -> sheet.dragBy(delta) },
        onDragStopped = { velocity -> sheet.settle(velocity) },
        modifier = modifier
    )
}

/** Whether the app is currently drawn in its dark palette, given the user's in-app theme mode. */
@Composable
fun ThemeMode.isEffectivelyDark(): Boolean = when (this) {
    ThemeMode.SYSTEM -> isSystemInDarkTheme()
    ThemeMode.LIGHT -> false
    ThemeMode.DARK -> true
}
