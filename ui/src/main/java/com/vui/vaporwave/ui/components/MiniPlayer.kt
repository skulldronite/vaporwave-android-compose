package com.vui.vaporwave.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.tappableElement
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.rememberIsLandscape

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun MiniPlayer(
    track: AudioTrack?,
    isPlaying: Boolean,
    /**
     * Read lazily rather than passed as a value, so the four-times-a-second position tick
     * invalidates only the progress bar's draw pass instead of recomposing this whole bar.
     */
    progress: () -> Float,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
    onExpandClick: () -> Unit,
    modifier: Modifier = Modifier,
    /**
     * Live vertical drag in pixels (negative is upward), reported as the finger moves so the
     * Now Playing sheet can track it continuously rather than snapping open at a threshold.
     */
    onDragDelta: (Float) -> Unit = {},
    /** Called when the drag lifts, with the gesture's final vertical velocity in px/s. */
    onDragStop: (velocity: Float) -> Unit = {},
) {
    if (track == null) return

    // Three-button navigation (a tappable bar of home/back/recents buttons, rather than gestures) draws
    // its own fixed bar that doesn't adopt the app's colours -- on a light theme, the bar's shadow
    // against it looks wrong (seen on a Galaxy S9, Android 10). So in light mode with that navigation
    // style the shadow is dropped. Gesture navigation reports no tappable inset, which tells the two apart.
    val density = LocalDensity.current
    val tappable = WindowInsets.tappableElement
    val usesThreeButtonNavigation =
        tappable.getBottom(density) > 0 ||
            tappable.getLeft(density, LayoutDirection.Ltr) > 0 ||
            tappable.getRight(density, LayoutDirection.Ltr) > 0
    val isLightTheme = MaterialTheme.colorScheme.surface.luminance() > 0.5f
    val dropShadow = !(usesThreeButtonNavigation && isLightTheme)

    // Compact in landscape: the bar competes with the list for very little screen height.
    val isLandscape = rememberIsLandscape()

    Surface(
        onClick = onExpandClick,
        modifier =
            modifier
                .fillMaxWidth()
                // Edge-to-edge draws this bar's own row behind the system nav bar by default -- on
                // gesture nav that inset is thin and barely noticeable, but a legacy 3-button nav bar
                // (tall and opaque, e.g. the Galaxy S9) sits right on top of the bar without this.
                .navigationBarsPadding()
                .padding(horizontal = 12.dp, vertical = if (isLandscape) 5.dp else 6.dp)
                .draggable(
                    orientation = Orientation.Vertical,
                    state = rememberDraggableState { delta -> onDragDelta(delta) },
                    onDragStopped = { velocity -> onDragStop(velocity) },
                ),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = if (dropShadow) 8.dp else 0.dp,
        tonalElevation = 4.dp,
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Track Progress Bar along top edge
            LinearProgressIndicator(
                progress = { progress().coerceIn(0f, 1f) },
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(3.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.surfaceVariant,
                strokeCap = StrokeCap.Square,
            )

            MiniPlayerContent(
                track,
                isPlaying,
                isLandscape,
                onPlayPauseClick,
                onSkipNextClick,
                onSkipPreviousClick,
            )
        }
    }
}
