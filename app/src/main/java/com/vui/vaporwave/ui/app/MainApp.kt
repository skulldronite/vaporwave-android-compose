package com.vui.vaporwave.ui.app

import android.net.Uri
import android.os.Build
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.AppDestination
import com.vui.vaporwave.ui.MusicViewModel

/**
 * The app once the splash is done: the shared state holders, the Scaffold (top bar, mini player,
 * pages) and every overlay layered above it. Each piece collects only the ViewModel state it
 * shows, so a change to one (a scan finishing, a settings toggle, the playing track) recomposes
 * just that piece instead of this whole function.
 */
@Composable
fun MainApp(
    viewModel: MusicViewModel,
    takePersistableReadPermission: (Uri) -> Unit,
    onOpenSystemEqualizer: () -> Unit
) {
    val launchers = rememberAppLaunchers(viewModel, takePersistableReadPermission)
    val reachability = rememberReachabilityState()
    val sheet = rememberSheetController(viewModel)
    val handoff = remember { NowPlayingHandoff() }
    var showColourPicker by remember { mutableStateOf(false) }

    // Bumped (any distinct value) by the "jump to Tracks" back handler -- see LibraryScreen's
    // scrollToTracksSignal param for why this needs to be its own one-shot signal rather than just
    // pushing currentLibraryTab to TRACKS directly.
    var tracksJumpSignal by remember { mutableIntStateOf(0) }

    // Hoisted up here (rather than rememberLazyListState() inside TracksList itself) because
    // LibraryScreen is NOT among the destinations kept warm off-screen -- unlike
    // Files/Effects/Settings, it's fully disposed and recomposed from scratch by the destination
    // AnimatedContent whenever the user navigates to FX Studio/Files/Settings and back. A list
    // state owned inside TracksList's own composition would have nothing to restore from on that
    // recreation and silently reset to the top every time.
    val tracksListState = rememberLazyListState()

    HandoffEffects(viewModel, handoff)
    AppBackHandlers(viewModel, handoff, onJumpToTracks = { tracksJumpSignal++ })
    ArtworkColorsNoteEffect(viewModel)

    Box(
        modifier = Modifier
            .fillMaxSize()
            .onSizeChanged { sheet.containerHeightPx = it.height.toFloat() }
    ) {
        AppScaffold(
            viewModel = viewModel,
            reachability = reachability,
            sheet = sheet,
            launchers = launchers,
            tracksListState = tracksListState,
            tracksJumpSignal = tracksJumpSignal,
            onOpenSystemEqualizer = onOpenSystemEqualizer,
            onOpenColourPicker = { showColourPicker = true }
        )
        AppDialogs(viewModel, showColourPicker, onDismissColourPicker = { showColourPicker = false })
        SearchOverlay(viewModel, handoff, sheet)
        LibraryDetailOverlay(viewModel, sheet)
        TrackInfoOverlays(viewModel)
        NowPlayingHost(viewModel, sheet, reachability, handoff)
    }
}

/**
 * "Now Playing keeps using album art colours" note: counts a showing when Settings is on screen
 * while a custom theme colour is active alongside Album Art Colors.
 */
@Composable
private fun ArtworkColorsNoteEffect(viewModel: MusicViewModel) {
    val destination by viewModel.navigation.currentDestination.collectAsStateWithLifecycle()
    val useArtworkColors by viewModel.theme.useArtworkColors.collectAsStateWithLifecycle()
    val useVaporwaveTheme by viewModel.theme.useVaporwaveTheme.collectAsStateWithLifecycle()
    val useMaterialYou by viewModel.theme.useMaterialYou.collectAsStateWithLifecycle()
    val customTheme by viewModel.theme.customTheme.collectAsStateWithLifecycle()
    val customColorActive = useArtworkColors && !useVaporwaveTheme &&
        !(useMaterialYou && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) &&
        (customTheme.lightColor != null || customTheme.darkColor != null)
    LaunchedEffect(customColorActive, destination) {
        viewModel.theme.updateArtworkColorsNote(
            active = customColorActive,
            onSettings = destination == AppDestination.SETTINGS
        )
    }
}
