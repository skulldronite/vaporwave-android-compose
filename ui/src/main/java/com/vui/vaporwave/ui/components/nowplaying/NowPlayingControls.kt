package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

/** Everything under the title: presets and favourite, the seek bar, and the transport buttons. */
@Composable
internal fun ColumnScope.NowPlayingControls(
    isPlaying: Boolean,
    isFavourite: Boolean,
    isShuffle: Boolean,
    isLandscape: Boolean,
    isOneHandedModeEnabled: Boolean,
    repeatMode: Int,
    playbackSpeed: Float,
    durationMs: Long,
    colors: NowPlayingColors,
    positionProvider: () -> Long,
    actions: NowPlayingActions,
) {
    val accent = colors.accent
    NowPlayingPresets(
        isLandscape,
        isOneHandedModeEnabled,
        playbackSpeed,
        isFavourite,
        colors,
        actions.onToggleOneHandedMode,
        actions.onToggleFavourite,
        actions.onAddToPlaylist,
        actions.onSetSpeedAndPitch,
    )

    Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 20.dp))

    // Progress Slider & Timestamps. Split into its own composable so the position tick
    // recomposes only this row rather than the entire sheet (artwork, marquees, chips
    // and transport buttons all sit in this same function).
    SeekSection(
        positionProvider = positionProvider,
        durationMs = durationMs,
        onSeekTo = actions.onSeekTo,
        accent = accent,
    )

    Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 16.dp))

    NowPlayingTransport(
        isPlaying = isPlaying,
        isShuffle = isShuffle,
        isLandscape = isLandscape,
        repeatMode = repeatMode,
        colors = colors,
        onSeekBy = actions.onSeekBy,
        onPlayPause = actions.onPlayPause,
        onSkipNext = actions.onSkipNext,
        onSkipPrevious = actions.onSkipPrevious,
        onToggleRepeat = actions.onToggleRepeat,
        onToggleShuffle = actions.onToggleShuffle,
    )
}
