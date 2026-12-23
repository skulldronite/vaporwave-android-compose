package com.vui.vaporwave.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity

/**
 * One-handed "reachability" gesture: once content is scrolled to the top, pulling further down
 * doesn't bounce it -- it reports progress upward via [onPullProgressChange] so the caller
 * (the app's top bar) can shift the title down/enlarge it for easier one-handed reach.
 *
 * [pullProgress]/[onPullProgressChange] are a fully hoisted (controlled) pair, not local state;
 * [pullProgress] is a provider so the pull frames don't recompose the caller (and all its content):
 * this composable holds no memory of the pull amount itself, only reads the caller's current
 * value and reports changes back. That's deliberate -- MainApp owns a single shared value (ReachabilityState)
 * for the whole app, so a pull triggered on one destination (or one Library tab) is still in
 * effect after switching to another, rather than each screen/tab tracking (and losing) its own
 * independent copy the moment it's navigated away from and recomposed fresh.
 *
 * [isPagerScrollInProgress] lets a caller that hosts its own horizontal pager (LibraryScreen's
 * tab swiper) suppress this gesture while that pager's own swipe/settle animation is running --
 * irrelevant (defaults to never-scrolling) for callers with no pager of their own.
 *
 * [isLocked] forces the pull to stay fully open regardless of scrolling -- set when the pull was
 * opened via the Now Playing sheet's one-handed mode toggle rather than this gesture, so a
 * locked-open pull behaves like a deliberate mode switch (only the same toggle closes it) instead
 * of the usual "scroll away and it retracts" gesture behaviour. Read-only here: this composable
 * never sets it itself, only the toggle in Now Playing does.
 *
 * [isEnabled] switches the whole gesture off (landscape, where one-handed reach doesn't apply):
 * scrolling then passes straight through and the pull amount is never touched.
 */
@Composable
fun ReachabilityPullBox(
    pullProgress: () -> Float,
    onPullProgressChange: (Float) -> Unit,
    modifier: Modifier = Modifier,
    isPagerScrollInProgress: () -> Boolean = { false },
    isLocked: Boolean = false,
    isEnabled: Boolean = true,
    content: @Composable BoxScope.() -> Unit,
) {
    val reachabilityMaxPullPx = with(LocalDensity.current) { REACHABILITY_MAX_PULL.toPx() }
    // rememberUpdatedState for everything read from inside the connection below: it's remembered
    // once (no restart keys) so it'd otherwise close over the very first composition's values
    // forever instead of staying current across recomposition.
    // The connection is remembered once, so everything it reads goes through State to stay current across
    // recompositions.
    val currentPullProgress = rememberUpdatedState(pullProgress)
    val currentOnPullProgressChange = rememberUpdatedState(onPullProgressChange)
    val currentIsPagerScrollInProgress = rememberUpdatedState(isPagerScrollInProgress)
    val currentIsLocked = rememberUpdatedState(isLocked)
    val currentIsEnabled = rememberUpdatedState(isEnabled)
    val reachabilityConnection =
        remember(reachabilityMaxPullPx) {
            ReachabilityScrollConnection(
                maxPullPx = reachabilityMaxPullPx,
                pullProgress = currentPullProgress,
                onPullProgressChange = currentOnPullProgressChange,
                isPagerScrollInProgress = currentIsPagerScrollInProgress,
                isLocked = currentIsLocked,
                isEnabled = currentIsEnabled,
            )
        }
    Box(
        modifier = modifier.nestedScroll(reachabilityConnection),
        content = content,
    )
}
