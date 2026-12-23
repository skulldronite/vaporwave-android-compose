package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NowPlayingSheet(
    track: AudioTrack?,
    isPlaying: Boolean,
    /** Read lazily so the position tick doesn't recompose the whole sheet -- see [SeekSection]. */
    positionProvider: () -> Long,
    durationMs: Long,
    /** Null means no lyrics (synced or embedded) for [track] -- tapping the album art does nothing. */
    lyrics: LyricsResult?,
    playbackSpeed: Float,
    isSlowedAndReverb: Boolean,
    volumePercent: Int,
    repeatMode: Int,
    isShuffle: Boolean,
    isFavourite: Boolean,
    /** The playback queue in play order -- shown in place of the album art when its button is toggled. */
    queue: ImmutableList<QueueEntry>,
    /** Tint the glow, play button and active toggles with the artwork's colour (false: theme colours). */
    useArtworkColors: Boolean,
    /** Neon / Material You / a custom colour is active: the glow takes the theme's colours, not pink and cyan. */
    useThemeGlow: Boolean,
    /** Whether the shared reachability pull (see [ReachabilityPullBox]) is currently forced fully open. */
    isOneHandedModeEnabled: Boolean,
    actions: NowPlayingActions,
    modifier: Modifier = Modifier,
    /**
     * Applied to the sheet's header row so the caller can make it draggable. The sheet's position
     * is driven by the caller so that a drag starting on the mini player can carry straight
     * through into moving this sheet.
     */
    headerDragModifier: Modifier = Modifier,
) {
    if (track == null) return

    val panels = rememberNowPlayingPanels(track.id, lyrics, actions)

    NowPlayingConfirmation(track.title, panels, actions)

    val isLandscape = rememberIsLandscape()
    val colors = rememberNowPlayingColors(track, useArtworkColors, useThemeGlow)

    // The sheet's sections are lambdas so portrait (one scrolling column) and landscape (artwork
    // and title on the left, everything else on the right) lay out the very same content.
    val headerSection: @Composable ColumnScope.() -> Unit = {
        NowPlayingHeader(
            isLandscape = isLandscape,
            isPlaying = isPlaying,
            playbackSpeed = playbackSpeed,
            isSlowedAndReverb = isSlowedAndReverb,
            volumePercent = volumePercent,
            onRequestDelete = { panels.showDeleteConfirmation = true },
            modifier = headerDragModifier,
            actions = actions,
        )
    }

    val artSection: @Composable ColumnScope.(Modifier) -> Unit = { artSizeModifier ->
        NowPlayingArtwork(
            track = track,
            isPlaying = isPlaying,
            isShuffle = isShuffle,
            isLandscape = isLandscape,
            isLightSurface = colors.isLightSurface,
            glowAmbientColor = colors.glowAmbient,
            glowSpotColor = colors.glowSpot,
            lyrics = lyrics,
            queue = queue,
            showLyrics = panels.showLyrics,
            showQueue = panels.showQueue,
            positionProvider = positionProvider,
            onToggleLyrics = { panels.showLyrics = !panels.showLyrics },
            onToggleQueue = { panels.showQueue = !panels.showQueue },
            onSeekTo = actions.onSeekTo,
            onQueueEntryClick = actions.onQueueEntryClick,
            onQueueMove = actions.onQueueMove,
            modifier = artSizeModifier,
        )
    }

    val titleSection: @Composable ColumnScope.() -> Unit = { NowPlayingTitle(track, isLandscape) }

    val controlsSection: @Composable ColumnScope.() -> Unit = {
        NowPlayingControls(
            isPlaying = isPlaying,
            isFavourite = isFavourite,
            isShuffle = isShuffle,
            isLandscape = isLandscape,
            isOneHandedModeEnabled = isOneHandedModeEnabled,
            repeatMode = repeatMode,
            playbackSpeed = playbackSpeed,
            durationMs = durationMs,
            colors = colors,
            positionProvider = positionProvider,
            actions = actions,
        )
    }

    NowPlayingLayout(isLandscape, headerSection, artSection, titleSection, controlsSection, modifier)
}

@Composable
private fun NowPlayingConfirmation(
    trackTitle: String,
    panels: NowPlayingPanels,
    actions: NowPlayingActions,
) {
    if (panels.showDeleteConfirmation) {
        NowPlayingDeleteDialog(
            trackTitle = trackTitle,
            onConfirm = {
                panels.showDeleteConfirmation = false
                actions.onDeleteTrack()
            },
            onDismiss = { panels.showDeleteConfirmation = false },
        )
    }
}
