package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.ui.components.ReachabilityPullBox
import com.vui.vaporwave.ui.rememberIsLandscape
import com.vui.vaporwave.ui.state.NavigationState

private const val DESTINATION_FADE_IN_MS = 220
private const val DESTINATION_FADE_OUT_MS = 90

/**
 * Switches between Library / Files / FX Studio / Settings with a fade-through crossfade. The first
 * few frames also compose Files / FX Studio / Settings off-screen, so the first visit to each
 * doesn't stutter; those copies are then dropped, since the visible page is a separate composition.
 */
@Composable
fun DestinationHost(
    navigation: NavigationState,
    reachability: ReachabilityState,
    warmUpContent: @Composable () -> Unit,
    libraryContent: @Composable () -> Unit,
    filesContent: @Composable () -> Unit,
    effectsContent: @Composable () -> Unit,
    settingsContent: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val destination by navigation.currentDestination.collectAsStateWithLifecycle()

    // Pre-warms Files/FX Studio/Settings off-screen for a few frames -- without this, the very first
    // switch to whichever of them the user visits first pays the cold cost of class loading, vector
    // icon inflation and the like during the same frames as the crossfade below, which was enough
    // frame-time competition to make the fade skip straight to its end. Those costs are process-wide,
    // so they stay paid after the warm-up composition is gone; keeping it would only compose, and
    // recompose on every state change, a second copy of each page.
    var isWarmingUp by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        repeat(WARM_UP_FRAMES) { withFrameNanos { } }
        isWarmingUp = false
    }

    Box(modifier = modifier) {
        if (isWarmingUp) {
            // Zero-sized (not zero-alpha): constraining to 0dp means these can never receive touch input.
            Box(modifier = Modifier.size(0.dp)) {
                warmUpContent()
            }
        }

        // `using null` (as with the library-detail-stack transition) skips AnimatedContent's
        // default clipping SizeTransform: these destinations are wildly different sizes/shapes
        // from one another, and that default would clip/zoom across the difference instead of a
        // clean crossfade.
        AnimatedContent(
            targetState = destination,
            transitionSpec = {
                fadeIn(
                    animationSpec = tween(DESTINATION_FADE_IN_MS, delayMillis = DESTINATION_FADE_OUT_MS),
                ) togetherWith
                    fadeOut(animationSpec = tween(DESTINATION_FADE_OUT_MS)) using null
            },
            label = "destination",
        ) { targetDestination ->
            when (targetDestination) {
                AppDestination.LIBRARY -> {
                    libraryContent()
                }

                // Library drives the one-handed pull gesture itself; Files / FX Studio / Settings
                // get the exact same gesture from the same shared component.
                AppDestination.FILES -> {
                    PullBoxed(reachability) {
                        filesContent()
                    }
                }

                AppDestination.EFFECTS -> {
                    PullBoxed(reachability) {
                        effectsContent()
                    }
                }

                AppDestination.SETTINGS -> {
                    PullBoxed(reachability) {
                        settingsContent()
                    }
                }
            }
        }
    }
}

// How many frames the off-screen pages are composed for.
private const val WARM_UP_FRAMES = 3

@Composable
private fun PullBoxed(
    reachability: ReachabilityState,
    content: @Composable () -> Unit,
) {
    val isLandscape = rememberIsLandscape()
    ReachabilityPullBox(
        pullProgress = { reachability.pullProgress.floatValue },
        onPullProgressChange = { reachability.pullProgress.floatValue = it },
        isLocked = reachability.isActive(isLandscape),
        isEnabled = !isLandscape,
        modifier = Modifier.fillMaxSize(),
    ) {
        content()
    }
}
