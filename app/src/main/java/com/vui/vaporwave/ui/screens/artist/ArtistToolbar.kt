package com.vui.vaporwave.ui.screens.artist

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.screens.library.ShuffleDiceButton
import kotlin.math.roundToInt

/**
 * The Tracks/Albums switch plus (Albums mode only) the album sort menu and the shared shuffle
 * dice. The sort button fades and scales in when Albums is selected, and back out when Tracks is
 * reselected, rather than just appearing/disappearing.
 */
@Composable
internal fun ArtistModeToolbar(
    viewMode: ArtistViewMode,
    onViewModeChange: (ArtistViewMode) -> Unit,
    albumSort: ArtistAlbumSortOption,
    onAlbumSortChange: (ArtistAlbumSortOption) -> Unit,
    onShuffleClick: () -> Unit,
    animatePill: Boolean,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ViewModeToggle(viewMode = viewMode, onChange = onViewModeChange, animate = animatePill)

        Row(verticalAlignment = Alignment.CenterVertically) {
            AnimatedVisibility(
                visible = viewMode == ArtistViewMode.ALBUMS,
                enter = fadeIn() + scaleIn(),
                exit = fadeOut() + scaleOut(),
            ) {
                var isSortMenuExpanded by remember { mutableStateOf(false) }
                Box {
                    IconButton(onClick = { isSortMenuExpanded = true }) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.Sort, contentDescription = "Sort albums")
                    }
                    DropdownMenu(
                        expanded = isSortMenuExpanded,
                        onDismissRequest = { isSortMenuExpanded = false },
                    ) {
                        ArtistAlbumSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = { Text(option.label) },
                                trailingIcon = {
                                    if (option == albumSort) Icon(Icons.Default.Check, contentDescription = null)
                                },
                                onClick = {
                                    onAlbumSortChange(option)
                                    isSortMenuExpanded = false
                                },
                            )
                        }
                    }
                }
            }
            ShuffleDiceButton(onShuffleClick = onShuffleClick)
        }
    }
}

@Composable
private fun ViewModeToggle(
    viewMode: ArtistViewMode,
    onChange: (ArtistViewMode) -> Unit,
    animate: Boolean,
) {
    // Each label's own measured width (including its padding) -- NOT an even weighted split of
    // the pill's total width. "Tracks" and "Albums" aren't the same length, and forcing an even
    // split (via Modifier.weight) was what blew the whole pill up to fill all the space its parent
    // Row offered it instead of just wrapping its own two short labels.
    var tracksWidthPx by remember { mutableIntStateOf(0) }
    var albumsWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    val targetOffsetPx = if (viewMode == ArtistViewMode.TRACKS) 0f else tracksWidthPx.toFloat()
    val targetWidthPx = if (viewMode == ArtistViewMode.TRACKS) tracksWidthPx.toFloat() else albumsWidthPx.toFloat()
    // `animate == false` snaps instantly instead of sliding -- used while the caller's viewMode
    // hasn't settled yet (e.g. right after this screen is restored coming back from an album), so
    // that settling doesn't itself look like a user-triggered tab switch.
    val offsetSpec = if (animate) spring<Float>() else snap()
    val widthSpec = if (animate) spring<Float>() else snap()
    val animatedOffsetPx by animateFloatAsState(
        targetValue = targetOffsetPx,
        animationSpec = offsetSpec,
        label = "pillHighlightOffset",
    )
    val animatedWidthPx by animateFloatAsState(
        targetValue = targetWidthPx,
        animationSpec = widthSpec,
        label = "pillHighlightWidth",
    )

    Box(
        modifier =
            Modifier
                .clip(RoundedCornerShape(20.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                .padding(2.dp)
                // Resolves a concrete height from the Row's own content first, so the highlight below
                // (which needs an explicit height to fillMaxHeight against) isn't asking this Box to
                // size itself from a child that's simultaneously asking to fill that same size.
                .height(IntrinsicSize.Min),
    ) {
        if (tracksWidthPx > 0 && albumsWidthPx > 0) {
            Box(
                modifier =
                    Modifier
                        .offset { IntOffset(animatedOffsetPx.roundToInt(), 0) }
                        .width(with(density) { animatedWidthPx.toDp() })
                        .fillMaxHeight()
                        .clip(RoundedCornerShape(18.dp))
                        .background(MaterialTheme.colorScheme.primary),
            )
        }
        ViewModeLabels(viewMode, onChange, onWidth = { mode, width ->
            if (mode == ArtistViewMode.TRACKS) tracksWidthPx = width else albumsWidthPx = width
        })
    }
}

@Composable
private fun ViewModeLabels(
    viewMode: ArtistViewMode,
    onChange: (ArtistViewMode) -> Unit,
    onWidth: (ArtistViewMode, Int) -> Unit,
) {
    Row {
        listOf(ArtistViewMode.TRACKS to "Tracks", ArtistViewMode.ALBUMS to "Albums").forEach { (mode, label) ->
            val selected = mode == viewMode
            Box(
                modifier =
                    Modifier
                        .onSizeChanged { size ->
                            onWidth(mode, size.width)
                        }.selectable(selected = selected, role = Role.Tab, onClick = { onChange(mode) })
                        .heightIn(min = 44.dp)
                        .padding(horizontal = 16.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color =
                        if (selected) {
                            MaterialTheme.colorScheme.onPrimary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
