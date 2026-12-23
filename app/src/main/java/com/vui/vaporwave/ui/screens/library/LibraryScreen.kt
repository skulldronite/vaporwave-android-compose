package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import com.vui.vaporwave.model.LibraryTab
import com.vui.vaporwave.ui.components.ReachabilityPullBox
import com.vui.vaporwave.ui.rememberIsLandscape

/**
 * The Library tabs in a swipeable pager. What each tab shows is [tabContent]'s business (it collects
 * its own state), so a change to one tab's data never recomposes the others.
 *
 * [scrollToTracksSignal] is bumped to request an animated jump back to the Tracks tab; only a change
 * after this screen was composed counts, so returning to it never replays an old request.
 */
@Composable
fun LibraryScreen(
    currentTab: LibraryTab,
    onTabChange: (LibraryTab) -> Unit,
    onSwipeDetect: () -> Unit,
    modifier: Modifier = Modifier,
    // Hoisted, not owned here -- see ReachabilityPullBox's doc. A pull started on one tab, or before
    // leaving for another destination, is still reflected on return.
    reachabilityPullProgress: () -> Float = { 0f },
    onPullProgressChange: (Float) -> Unit = {},
    isReachabilityLocked: Boolean = false,
    scrollToTracksSignal: Int = 0,
    tabContent: @Composable (LibraryTab) -> Unit,
) {
    val isLandscape = rememberIsLandscape()
    val tabs = remember { LibraryTab.entries.toList() }
    val pagerState = rememberPagerState(initialPage = tabs.indexOf(currentTab)) { tabs.size }

    val latestOnTabChanged by rememberUpdatedState(onTabChange)
    val latestOnSwipeDetected by rememberUpdatedState(onSwipeDetect)
    // currentPage, not settledPage: this drives the top bar's title and dots, which should follow the
    // pager through every tab of a multi-page animated scroll instead of jumping once it lands.
    LaunchedEffect(pagerState) {
        var isFirst = true
        snapshotFlow { pagerState.currentPage }.collect { page ->
            latestOnTabChanged(tabs[page])
            // The first report is the initial composition, not a swipe, so it must not dismiss the hint.
            if (!isFirst) latestOnSwipeDetected()
            isFirst = false
        }
    }

    // Its own signal rather than reacting to currentTab: a multi-page animated scroll reports every
    // page it passes through, which would otherwise restart this effect and cut the animation short.
    val initialSignal = remember { scrollToTracksSignal }
    LaunchedEffect(scrollToTracksSignal) {
        if (scrollToTracksSignal == initialSignal) return@LaunchedEffect
        val targetPage = tabs.indexOf(LibraryTab.TRACKS)
        if (targetPage >= 0 && targetPage != pagerState.currentPage) {
            pagerState.animateScrollToPage(targetPage)
        }
    }

    Column(modifier = modifier.fillMaxSize()) {
        // Every tab stays composed (beyondViewportPageCount = all of them): with a smaller window, a
        // normal explore-then-return pattern still evicts and cold-rebuilds the tab furthest behind,
        // which caused hitches. The cost is composing every tab at launch and keeping their artwork
        // resident, offset by the disk-cached ImageLoader (see VaporwaveApplication).
        HorizontalPager(
            state = pagerState,
            beyondViewportPageCount = tabs.size - 1,
            modifier = Modifier.fillMaxSize(),
        ) { page ->
            // Per page, so it only sees scroll deltas from that page's own list and stays isolated
            // from the pager's horizontal swipe handling above it.
            ReachabilityPullBox(
                pullProgress = reachabilityPullProgress,
                onPullProgressChange = onPullProgressChange,
                isPagerScrollInProgress = { pagerState.isScrollInProgress },
                isLocked = isReachabilityLocked,
                isEnabled = !isLandscape,
                modifier = Modifier.fillMaxSize(),
            ) {
                tabContent(tabs[page])
            }
        }
    }
}
