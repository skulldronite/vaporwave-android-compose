package com.vui.vaporwave.ui.app

import android.os.Build
import androidx.compose.foundation.gestures.DraggableState
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.offset
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.NowPlayingStyle
import com.vui.vaporwave.ui.components.nowplaying.NowPlayingSheet
import com.vui.vaporwave.ui.playback.LyricsState
import com.vui.vaporwave.ui.playback.PlaybackEffects
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData
import kotlinx.collections.immutable.toImmutableList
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
    playback: PlaybackStatus,
    theme: ThemeSettings,
    navigation: NavigationState,
    userData: UserData,
    lyricsState: LyricsState,
    effects: PlaybackEffects,
    playbackQueue: QueueController,
    transport: TransportControls,
    onDeleteTrack: (AudioTrack) -> Unit,
    sheet: SheetController,
    reachability: ReachabilityState,
    handoff: NowPlayingHandoff,
    modifier: Modifier = Modifier,
) {
    val currentTrack by playback.currentTrack.collectAsStateWithLifecycle()
    val isNowPlayingExpanded by navigation.isNowPlayingExpanded.collectAsStateWithLifecycle()

    // derivedStateOf so this only recomposes when the sheet actually appears/disappears --
    // reading progress.value directly here would invalidate the whole host on every frame of the
    // drag, which is exactly what the offset lambda below exists to avoid.
    val isSheetVisible by remember { derivedStateOf { sheet.progress > 0f } }
    if (currentTrack == null || !(isSheetVisible || isNowPlayingExpanded)) return

    val isPlaying by playback.isPlaying.collectAsStateWithLifecycle()
    val playbackPositionState = playback.playbackPosition.collectAsStateWithLifecycle()
    val duration by playback.duration.collectAsStateWithLifecycle()
    val lyrics by lyricsState.lyrics.collectAsStateWithLifecycle()
    val playbackSpeed by effects.playbackSpeed.collectAsStateWithLifecycle()
    val isSlowedAndReverb by effects.isSlowedAndReverb.collectAsStateWithLifecycle()
    val repeatMode by playback.repeatMode.collectAsStateWithLifecycle()
    val volumePercent by playback.volumePercent.collectAsStateWithLifecycle()
    val isShuffle by playback.isShuffleEnabled.collectAsStateWithLifecycle()
    val favouriteTrackIds by userData.favouriteTrackIds.collectAsStateWithLifecycle()
    val queue by playbackQueue.queue.collectAsStateWithLifecycle()
    val style = rememberNowPlayingStyle(theme)
    val actions =
        rememberNowPlayingActions(
            { currentTrack },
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
        )

    val sheetDrag = rememberDraggableState { delta -> sheet.dragBy(delta) }

    NowPlayingSheet(
        modifier = modifier.followSheet(sheet),
        headerDragModifier = Modifier.dragsSheet(sheet, sheetDrag),
        track = currentTrack,
        isPlaying = isPlaying,
        positionProvider = { playbackPositionState.value },
        durationMs = duration,
        lyrics = lyrics,
        playbackSpeed = playbackSpeed,
        isSlowedAndReverb = isSlowedAndReverb,
        volumePercent = volumePercent,
        repeatMode = repeatMode,
        isShuffle = isShuffle,
        isFavourite = currentTrack?.id in favouriteTrackIds,
        queue = remember(queue) { (queue).toImmutableList() },
        useArtworkColors = style.useArtworkColors,
        // Neon, Material You or a custom colour is theming the app: the art's glow takes its
        // colours instead of the default pink and cyan.
        useThemeGlow = style.useThemeGlow,
        isOneHandedModeEnabled = reachability.isLocked,
        actions = actions,
    )
}

@Composable
private fun rememberNowPlayingStyle(theme: ThemeSettings): NowPlayingStyle {
    val themeChoices by theme.choices.collectAsStateWithLifecycle()
    val themeMode by theme.themeMode.collectAsStateWithLifecycle()
    return themeChoices.nowPlayingStyle(
        isDark = themeMode.isEffectivelyDark(),
        materialYouAvailable = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    )
}

private fun Modifier.followSheet(sheet: SheetController): Modifier =
    nestedScroll(sheet.nestedScroll)
        .offset {
            // Read inside the lambda so the drag moves the sheet in the layout phase, without recomposing its
            // (large) content on every frame.
            IntOffset(0, ((1f - sheet.progress) * sheet.containerHeightPx).roundToInt())
        }

private fun Modifier.dragsSheet(
    sheet: SheetController,
    state: DraggableState,
): Modifier =
    draggable(
        orientation = Orientation.Vertical,
        state = state,
        onDragStopped = { velocity -> sheet.settle(velocity) },
    )
