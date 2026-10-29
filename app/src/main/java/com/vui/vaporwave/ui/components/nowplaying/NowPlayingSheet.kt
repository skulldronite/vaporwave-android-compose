package com.vui.vaporwave.ui.components.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.ui.rememberIsLandscape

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
    repeatMode: Int,
    isShuffle: Boolean,
    isFavourite: Boolean,
    onToggleFavourite: () -> Unit,
    onAddToPlaylist: () -> Unit,
    /** The playback queue in play order -- shown in place of the album art when its button is toggled. */
    queue: List<QueueEntry>,
    onQueueEntryClick: (position: Int) -> Unit,
    onQueueMove: (from: Int, to: Int) -> Unit,
    /** Called when the queue panel is opened, so a cold-launch (empty) queue can be filled first. */
    onQueueOpened: () -> Unit,
    /** Tint the glow, play button and active toggles with the artwork's colour (false: theme colours). */
    useArtworkColors: Boolean,
    /** Neon / Material You / a custom colour is active: the glow takes the theme's colours, not pink and cyan. */
    useThemeGlow: Boolean,
    /** Whether the shared reachability pull (see [ReachabilityPullBox]) is currently forced fully open. */
    isOneHandedModeEnabled: Boolean,
    onToggleOneHandedMode: () -> Unit,
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSeekBy: (Long) -> Unit,
    onSkipNext: () -> Unit,
    onSkipPrevious: () -> Unit,
    onToggleRepeat: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    onOpenEffects: () -> Unit,
    onOpenAlbum: () -> Unit,
    onOpenArtist: () -> Unit,
    onOpenGenre: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenTrackDetails: () -> Unit,
    onShare: () -> Unit,
    onDeleteTrack: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Applied to the sheet's header row so the caller can make it draggable. The sheet is no
     * longer a ModalBottomSheet -- its position is driven by the caller so that a drag starting
     * on the mini player can carry straight through into moving this sheet.
     */
    headerDragModifier: Modifier = Modifier
) {
    if (track == null) return

    var showDeleteConfirmation by remember { mutableStateOf(false) }
    var showLyrics by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }

    LaunchedEffect(showQueue) { if (showQueue) onQueueOpened() }

    // Back peels off the top layer first -- the queue, then lyrics -- before the sheet itself
    // closes (AppBackHandlers' own handler, which this one takes priority over while enabled).
    BackHandler(enabled = showQueue || (showLyrics && lyrics != null)) {
        if (showQueue) showQueue = false else showLyrics = false
    }
    // Back to album art on every track change, rather than carrying "showing lyrics" over onto
    // whatever plays next.
    LaunchedEffect(track.id) { showLyrics = false }

    if (showDeleteConfirmation) {
        NowPlayingDeleteDialog(
            trackTitle = track.title,
            onConfirm = {
                showDeleteConfirmation = false
                onDeleteTrack()
            },
            onDismiss = { showDeleteConfirmation = false }
        )
    }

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
            onDismiss = onDismiss,
            onOpenEffects = onOpenEffects,
            onOpenAlbum = onOpenAlbum,
            onOpenArtist = onOpenArtist,
            onOpenGenre = onOpenGenre,
            onOpenSettings = onOpenSettings,
            onOpenTrackDetails = onOpenTrackDetails,
            onShare = onShare,
            onRequestDelete = { showDeleteConfirmation = true },
            modifier = headerDragModifier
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
            showLyrics = showLyrics,
            showQueue = showQueue,
            positionProvider = positionProvider,
            onToggleLyrics = { showLyrics = !showLyrics },
            onToggleQueue = { showQueue = !showQueue },
            onSeekTo = onSeekTo,
            onQueueEntryClick = onQueueEntryClick,
            onQueueMove = onQueueMove,
            modifier = artSizeModifier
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
            onToggleOneHandedMode = onToggleOneHandedMode,
            onToggleFavourite = onToggleFavourite,
            onAddToPlaylist = onAddToPlaylist,
            onSetSpeedAndPitch = onSetSpeedAndPitch,
            onSeekTo = onSeekTo,
            onSeekBy = onSeekBy,
            onPlayPause = onPlayPause,
            onSkipNext = onSkipNext,
            onSkipPrevious = onSkipPrevious,
            onToggleRepeat = onToggleRepeat,
            onToggleShuffle = onToggleShuffle
        )
    }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.surface
    ) {
        if (isLandscape) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp)
            ) {
                // Left half: just the artwork, centred in its half of the screen.
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.Center
                ) {
                    val artSize = (maxHeight - 48.dp).coerceIn(96.dp, minOf(maxWidth, 250.dp))
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        artSection(Modifier.size(artSize))
                    }
                }

                Spacer(modifier = Modifier.width(24.dp))

                // Right half: header actions, title and artist, then presets, seek bar and
                // transport controls.
                Column(
                    modifier = Modifier
                        .weight(0.5f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    headerSection()
                    titleSection()
                    Spacer(modifier = Modifier.height(8.dp))
                    controlsSection()
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .systemBarsPadding()
                    .padding(horizontal = 24.dp)
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                headerSection()

                Spacer(modifier = Modifier.height(16.dp))

                artSection(Modifier.fillMaxWidth(0.85f).aspectRatio(1f))

                Spacer(modifier = Modifier.height(28.dp))

                titleSection()

                Spacer(modifier = Modifier.height(20.dp))

                controlsSection()

                Spacer(modifier = Modifier.height(10.dp))
            }
        }
    }
}
