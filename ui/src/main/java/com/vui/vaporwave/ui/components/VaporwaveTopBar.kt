package com.vui.vaporwave.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Equalizer
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.model.LibraryTab
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlin.math.roundToInt

// The title grows with the one-handed pull in this many steps rather than continuously. A bigger
// fontSize has to re-shape the glyphs, and the pull updates on every touch-move frame (up to
// 120Hz); stepping it means an unchanged size is skipped entirely, and 38 steps over the whole
// range (under 1sp each) still reads as smooth growth.
private const val TITLE_FONT_SIZE_STEPS = 38

/**
 * A from-scratch top bar rather than Material3's [androidx.compose.material3.TopAppBar]: that
 * composable enforces a fixed height and clips overflow, which cuts off the title once the
 * one-handed reachability pull scales it up. A plain [Surface] + [Row] instead grows naturally
 * with its content, so nothing gets clipped as the pull progresses.
 */
@Composable
fun VaporwaveTopBar(
    title: String,
    showSwipeHint: Boolean,
    currentLibraryTab: LibraryTab,
    destination: AppDestination,
    onSearchClick: () -> Unit,
    onDestinationSelect: (AppDestination) -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
    pullProgress: () -> Float = { 0f },
) {
    val isLandscape = rememberIsLandscape()

    // A fixed push down for the title and dots block only. It is a Spacer inside the title's own
    // Column (with the icons pinned to the top) rather than outer padding, which would drag the
    // icons down with it; the bar's bottom padding shrinks by the same amount so its height holds.
    val titleExtraDownShift = if (isLandscape) 0.dp else 8.dp
    val iconAlignment = if (isLandscape) Alignment.CenterVertically else Alignment.Top

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    // Landscape puts a punch-hole/notch on a side edge and edge-to-edge draws under it.
                    .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                    .padding(start = 12.dp, end = 2.dp)
                    .pullVerticalPadding(
                        pull = pullProgress,
                        top = { pull -> if (isLandscape) 0.dp else 3.dp + 4.dp * pull },
                        bottom = { pull -> if (isLandscape) 0.dp else 16.dp + 6.dp * pull - titleExtraDownShift },
                    ),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TopBarTitle(
                title,
                showSwipeHint,
                destination,
                currentLibraryTab,
                pullProgress,
                titleExtraDownShift,
                modifier = Modifier.weight(1f),
            )

            if (destination == AppDestination.LIBRARY) {
                IconButton(onClick = onSearchClick, modifier = Modifier.align(iconAlignment)) {
                    Icon(imageVector = Icons.Default.Search, contentDescription = "Search")
                }
            }

            TopBarMenu(onDestinationSelect, onOpenEqualizer, modifier = Modifier.align(iconAlignment))
        }
    }
}

/**
 * The title. The pull enlarges it by growing its real fontSize, not a graphicsLayer scale: a scale
 * never changes layout size, so the text was either clipped by the bar or drawn over the dots below
 * it. A real size pushes the dots down to match. No animation either -- any per-frame animation here
 * makes Scaffold remeasure the bar (and so everything beneath it) on the same frames a tab swipe
 * needs to settle. Only this composable reads the (stepped) pull, so the rest of the bar does not
 * recompose while the pull moves.
 */
@Composable
private fun PullScaledTitle(
    title: String,
    pullProgress: () -> Float,
) {
    val currentPull by rememberUpdatedState(pullProgress)
    val steppedPull by remember {
        derivedStateOf { (currentPull() * TITLE_FONT_SIZE_STEPS).roundToInt() / TITLE_FONT_SIZE_STEPS.toFloat() }
    }
    Text(
        text = title,
        fontWeight = FontWeight.Bold,
        fontSize = 25.sp * (1f + steppedPull * 0.9f),
        letterSpacing = 1.sp,
        maxLines = 1,
    )
}

@Composable
private fun TopBarTitle(
    title: String,
    showSwipeHint: Boolean,
    destination: AppDestination,
    currentLibraryTab: LibraryTab,
    pullProgress: () -> Float,
    titleExtraDownShift: Dp,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Column {
            Spacer(modifier = Modifier.height(titleExtraDownShift))
            Row(verticalAlignment = Alignment.CenterVertically) {
                PullScaledTitle(title, pullProgress)
                if (showSwipeHint) {
                    Spacer(modifier = Modifier.width(6.dp))
                    SwipeHintIcon()
                }
            }
            if (destination == AppDestination.LIBRARY) {
                Spacer(modifier = Modifier.pullHeight(pullProgress) { pull -> 2.dp + 4.dp * pull })
                LibrarySectionDots(
                    currentTab = currentLibraryTab,
                    pullProgress = pullProgress,
                    modifier = Modifier.padding(start = 4.dp, bottom = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun TopBarMenu(
    onDestinationSelect: (AppDestination) -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isMenuExpanded by remember { mutableStateOf(false) }
    // Positive rotationZ turns clockwise: the cog turns 45 degrees right on open and back left on
    // close, so opening and closing are exact reverses of each other.
    val settingsRotation by animateFloatAsState(
        targetValue = if (isMenuExpanded) 45f else 0f,
        animationSpec = tween(durationMillis = 250, easing = FastOutSlowInEasing),
        label = "settingsIconRotation",
    )

    Box(modifier = modifier) {
        IconButton(onClick = { isMenuExpanded = true }) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = "Menu",
                modifier = Modifier.graphicsLayer { rotationZ = settingsRotation },
            )
        }

        DropdownMenu(expanded = isMenuExpanded, onDismissRequest = { isMenuExpanded = false }) {
            val close = { isMenuExpanded = false }
            AppMenuItem(
                "Library",
                Icons.Default.LibraryMusic,
                close,
            ) { onDestinationSelect(AppDestination.LIBRARY) }
            AppMenuItem("Equalizer", Icons.Default.Equalizer, close, onOpenEqualizer)
            AppMenuItem("Files", Icons.Default.Folder, close) { onDestinationSelect(AppDestination.FILES) }
            AppMenuItem(
                "FX Studio",
                Icons.Default.AutoAwesome,
                close,
            ) { onDestinationSelect(AppDestination.EFFECTS) }
            AppMenuItem(
                "Settings",
                Icons.Default.Tune,
                close,
            ) { onDestinationSelect(AppDestination.SETTINGS) }
        }
    }
}
