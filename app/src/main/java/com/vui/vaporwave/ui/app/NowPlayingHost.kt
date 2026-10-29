package com.vui.vaporwave.ui.app

import android.os.Build
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.material.icons.filled.Album
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.UNKNOWN_GENRE
import com.vui.vaporwave.ui.AppDestination
import com.vui.vaporwave.ui.LibraryDetail
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.components.nowplaying.NowPlayingSheet
import com.vui.vaporwave.ui.screens.library.shareTrack
import kotlin.math.roundToInt

/**
 * The full screen Now Playing sheet, positioned by [SheetController.progress] so it can sit
 * anywhere between docked and fully open. Only composed once it starts moving (or is open), to
 * keep it off the critical path while the user is just browsing the library. Rendered last (on
 * top of the search / library-detail overlays) so expanding it from the mini player docked inside
 * one of those overlays is actually visible above it.
 */
@Composable
fun NowPlayingHost(
    viewModel: MusicViewModel,
    sheet: SheetController,
    reachability: ReachabilityState,
    handoff: NowPlayingHandoff
) {
    val context = LocalContext.current
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    val isNowPlayingExpanded by viewModel.navigation.isNowPlayingExpanded.collectAsStateWithLifecycle()

    // derivedStateOf so this only recomposes when the sheet actually appears/disappears --
    // reading progress.value directly here would invalidate the whole host on every frame of the
    // drag, which is exactly what the offset lambda below exists to avoid.
    val isSheetVisible by remember { derivedStateOf { sheet.progress.value > 0f } }
    if (currentTrack == null || !(isSheetVisible || isNowPlayingExpanded)) return

    val isPlaying by viewModel.isPlaying.collectAsStateWithLifecycle()
    val playbackPositionState = viewModel.playbackPosition.collectAsStateWithLifecycle()
    val duration by viewModel.duration.collectAsStateWithLifecycle()
    val lyrics by viewModel.lyricsState.lyrics.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.effects.playbackSpeed.collectAsStateWithLifecycle()
    val isSlowedAndReverb by viewModel.effects.isSlowedAndReverb.collectAsStateWithLifecycle()
    val repeatMode by viewModel.repeatMode.collectAsStateWithLifecycle()
    val isShuffle by viewModel.isShuffleEnabled.collectAsStateWithLifecycle()
    val favouriteTrackIds by viewModel.userData.favouriteTrackIds.collectAsStateWithLifecycle()
    val queue by viewModel.playbackQueue.queue.collectAsStateWithLifecycle()
    val useArtworkColors by viewModel.theme.useArtworkColors.collectAsStateWithLifecycle()
    val useVaporwaveTheme by viewModel.theme.useVaporwaveTheme.collectAsStateWithLifecycle()
    val useMaterialYou by viewModel.theme.useMaterialYou.collectAsStateWithLifecycle()
    val customTheme by viewModel.theme.customTheme.collectAsStateWithLifecycle()
    val themeMode by viewModel.theme.themeMode.collectAsStateWithLifecycle()
    val isEffectivelyDark = themeMode.isEffectivelyDark()

    NowPlayingSheet(
        modifier = Modifier
            .nestedScroll(sheet.nestedScroll)
            .offset {
                // Read inside the lambda so the drag moves the sheet in the layout
                // phase, without recomposing its (large) content on every frame.
                IntOffset(0, ((1f - sheet.progress.value) * sheet.containerHeightPx).roundToInt())
            },
        headerDragModifier = Modifier.draggable(
            orientation = Orientation.Vertical,
            state = rememberDraggableState { delta -> sheet.dragBy(delta) },
            onDragStopped = { velocity -> sheet.settle(velocity) }
        ),
        track = currentTrack,
        isPlaying = isPlaying,
        positionProvider = { playbackPositionState.value },
        durationMs = duration,
        lyrics = lyrics,
        playbackSpeed = playbackSpeed,
        isSlowedAndReverb = isSlowedAndReverb,
        repeatMode = repeatMode,
        isShuffle = isShuffle,
        isFavourite = currentTrack?.id in favouriteTrackIds,
        onToggleFavourite = { currentTrack?.let { viewModel.userData.toggleFavourite(it.id) } },
        onAddToPlaylist = { currentTrack?.let { viewModel.userData.openPlaylistPicker(it) } },
        queue = queue,
        useArtworkColors = useArtworkColors && !useVaporwaveTheme &&
            !(useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S),
        // Neon, Material You or a custom colour is theming the app: the art's glow takes its
        // colours instead of the default pink and cyan.
        useThemeGlow = useVaporwaveTheme ||
            (useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) ||
            customTheme.colorFor(isEffectivelyDark) != null,
        onQueueEntryClick = { position -> viewModel.playbackQueue.playQueueEntry(position) },
        onQueueMove = { from, to -> viewModel.playbackQueue.moveQueueItem(from, to) },
        onQueueOpened = { viewModel.playbackQueue.ensureQueueLoaded() },
        isOneHandedModeEnabled = reachability.isLocked,
        onToggleOneHandedMode = { reachability.toggleLocked() },
        onDismiss = { viewModel.navigation.setNowPlayingExpanded(false) },
        onPlayPause = { viewModel.transport.togglePlayPause() },
        onSeekTo = { viewModel.transport.seekTo(it) },
        onSeekBy = { viewModel.transport.seekBy(it) },
        onSkipNext = { viewModel.transport.skipToNext() },
        onSkipPrevious = { viewModel.transport.skipToPrevious() },
        onToggleRepeat = { viewModel.transport.cycleRepeatMode() },
        onToggleShuffle = { viewModel.transport.toggleShuffle() },
        onSetSpeedAndPitch = { speed, pitch -> viewModel.effects.setSpeedAndPitch(speed, pitch) },
        onOpenEffects = { handoff.openFullPage(viewModel, AppDestination.EFFECTS) },
        onOpenAlbum = {
            currentTrack?.let { handoff.openDetail(viewModel, LibraryDetail.Album(it.album)) }
        },
        onOpenArtist = {
            currentTrack?.let { handoff.openDetail(viewModel, LibraryDetail.Artist(it.artist)) }
        },
        // Opens the track's (first) genre -- same hand-off as Album/Artist, so back returns here.
        onOpenGenre = {
            currentTrack?.let {
                handoff.openDetail(viewModel, LibraryDetail.Genre(it.genres.firstOrNull() ?: UNKNOWN_GENRE))
            }
        },
        onOpenSettings = { handoff.openFullPage(viewModel, AppDestination.SETTINGS) },
        onOpenTrackDetails = {
            currentTrack?.let { handoff.openTrackDetails(viewModel, it) }
        },
        onShare = { currentTrack?.let { shareTrack(context, it) } },
        onDeleteTrack = { currentTrack?.let { viewModel.deleteTrack(it) } }
    )
}
