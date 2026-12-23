package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.ui.components.REACHABILITY_MAX_PULL
import com.vui.vaporwave.ui.components.VaporwaveTopBar
import com.vui.vaporwave.ui.components.pullHeight
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.state.NavigationState

/** The top bar, the docked mini player, and the destination host in between. */
@Composable
fun AppScaffold(
    topBar: @Composable () -> Unit,
    bottomBar: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable (Modifier) -> Unit,
) {
    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = topBar,
        bottomBar = bottomBar,
    ) { innerPadding ->
        // Scaffold includes the reachability spacer in these insets; apply it once.
        content(Modifier.fillMaxSize().padding(innerPadding))
    }
}

@Composable
internal fun AppTopBar(
    navigation: NavigationState,
    reachability: ReachabilityState,
    onOpenSystemEqualizer: () -> Unit,
) {
    val destination by navigation.currentDestination.collectAsStateWithLifecycle()
    val currentLibraryTab by navigation.currentLibraryTab.collectAsStateWithLifecycle()
    val showSwipeHint by navigation.showSwipeHint.collectAsStateWithLifecycle()
    val isLandscape = rememberIsLandscape()
    val topBarTitle =
        when (destination) {
            AppDestination.LIBRARY -> currentLibraryTab.label
            AppDestination.FILES -> "Files"
            AppDestination.EFFECTS -> "FX Studio"
            AppDestination.SETTINGS -> "Settings"
        }

    // Only read at layout time (the spacer and the bar's own padding and dots) -- see the comment on
    // ReachabilityState.pullProgress -- so a pull frame never recomposes the bar.
    val pullProgress: () -> Float =
        remember(isLandscape, reachability) {
            if (isLandscape) ZERO_PULL else ({ reachability.pullProgress.floatValue })
        }
    // A real (layout-affecting) spacer above the bar rather than a draw-time offset, painted the
    // same color as the bar itself -- so growing it as the pull increases pushes the bar down with
    // no mismatched-color gap revealed above it, and Scaffold's own content padding grows to match
    // automatically.
    Column(modifier = Modifier.fillMaxWidth()) {
        Spacer(
            modifier =
                Modifier
                    .pullHeight(pullProgress) { pull -> REACHABILITY_MAX_PULL * pull }
                    .background(MaterialTheme.colorScheme.surfaceContainer),
        )
        VaporwaveTopBar(
            title = topBarTitle,
            showSwipeHint = destination == AppDestination.LIBRARY && showSwipeHint,
            currentLibraryTab = currentLibraryTab,
            destination = destination,
            onSearchClick = { navigation.openSearch() },
            onDestinationSelect = { navigation.setDestination(it) },
            onOpenEqualizer = onOpenSystemEqualizer,
            pullProgress = pullProgress,
        )
    }
}

private val ZERO_PULL: () -> Float = { 0f }

/**
 * Mini Player docked to the bottom of the screen -- deliberately not offset by the reachability
 * pull, so it never disappears off-screen while pulled down.
 */
@Composable
internal fun AppBottomBar(
    playback: PlaybackStatus,
    navigation: NavigationState,
    transport: TransportControls,
    sheet: SheetController,
) {
    val hasTrack by playback.hasCurrentTrack.collectAsStateWithLifecycle()
    AnimatedVisibility(
        visible = hasTrack,
        enter = slideInVertically { it },
        exit = slideOutVertically { it },
    ) {
        AppMiniPlayer(
            playback,
            navigation,
            transport,
            sheet,
        )
    }
}
