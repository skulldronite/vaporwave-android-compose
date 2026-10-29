package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.AppDestination
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.components.VaporwaveTopBar
import com.vui.vaporwave.ui.rememberIsLandscape

/** The top bar, the docked mini player, and the destination host in between. */
@Composable
fun AppScaffold(
    viewModel: MusicViewModel,
    reachability: ReachabilityState,
    sheet: SheetController,
    launchers: AppLaunchers,
    tracksListState: LazyListState,
    tracksJumpSignal: Int,
    onOpenSystemEqualizer: () -> Unit,
    onOpenColourPicker: () -> Unit
) {
    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = { AppTopBar(viewModel, reachability, onOpenSystemEqualizer) },
        bottomBar = { AppBottomBar(viewModel, sheet) }
    ) { innerPadding ->
        DestinationHost(
            viewModel = viewModel,
            reachability = reachability,
            launchers = launchers,
            tracksListState = tracksListState,
            tracksJumpSignal = tracksJumpSignal,
            onOpenColourPicker = onOpenColourPicker,
            // Scaffold already shrinks this content slot's height to account for the top bar's
            // growth (see the pull spacer in AppTopBar), which is also what makes anything
            // anchored to fillMaxHeight (like the alphabet scrollbar) compress to fit -- an
            // extra bottom padding here would double that shrink.
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        )
    }
}

@Composable
private fun AppTopBar(
    viewModel: MusicViewModel,
    reachability: ReachabilityState,
    onOpenSystemEqualizer: () -> Unit
) {
    val destination by viewModel.navigation.currentDestination.collectAsStateWithLifecycle()
    val currentLibraryTab by viewModel.navigation.currentLibraryTab.collectAsStateWithLifecycle()
    val showSwipeHint by viewModel.navigation.showSwipeHint.collectAsStateWithLifecycle()
    val isLandscape = rememberIsLandscape()
    val density = LocalDensity.current
    val maxPullPx = with(density) { 96.dp.toPx() }
    val topBarTitle = when (destination) {
        AppDestination.LIBRARY -> currentLibraryTab.label
        AppDestination.FILES -> "Files"
        AppDestination.EFFECTS -> "FX Studio"
        AppDestination.SETTINGS -> "Settings"
    }

    // Read here, not higher up -- see the comment on ReachabilityState.pullProgress.
    val pullProgress = if (isLandscape) 0f else reachability.pullProgress.floatValue
    val pullDp = with(density) { (pullProgress * maxPullPx).toDp() }
    // A real (layout-affecting) spacer above the bar rather than a draw-time offset, painted the
    // same color as the bar itself -- so growing it as the pull increases pushes the bar down with
    // no mismatched-color gap revealed above it, and Scaffold's own content padding grows to match
    // automatically.
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(pullDp)
                .background(MaterialTheme.colorScheme.surfaceContainer)
        )
        VaporwaveTopBar(
            title = topBarTitle,
            showSwipeHint = destination == AppDestination.LIBRARY && showSwipeHint,
            currentLibraryTab = currentLibraryTab,
            destination = destination,
            onSearchClick = { viewModel.navigation.openSearch() },
            onDestinationSelected = { viewModel.navigation.setDestination(it) },
            onOpenEqualizer = onOpenSystemEqualizer,
            pullProgress = pullProgress
        )
    }
}

/**
 * Mini Player docked to the bottom of the screen -- deliberately not offset by the reachability
 * pull, so it never disappears off-screen while pulled down.
 */
@Composable
private fun AppBottomBar(viewModel: MusicViewModel, sheet: SheetController) {
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = currentTrack != null,
        enter = slideInVertically { it },
        exit = slideOutVertically { it }
    ) {
        AppMiniPlayer(viewModel, sheet)
    }
}
