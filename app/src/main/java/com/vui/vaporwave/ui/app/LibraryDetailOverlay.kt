package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData

/**
 * Album / artist / playlist / spotlight detail pages: a top-level overlay, for the same reason as
 * search -- it rises up over the *entire* screen (status bar and top bar included) rather than
 * being confined to the library tab's own content area beneath the top bar.
 */
@Composable
fun LibraryDetailOverlay(
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    metadata: MetadataEditing,
    playbackQueue: QueueController,
    transport: TransportControls,
    sheet: SheetController,
    modifier: Modifier = Modifier,
) {
    val libraryDetailStack by navigation.libraryDetailStack.collectAsStateWithLifecycle()
    val hasCurrentTrack by playback.hasCurrentTrack.collectAsStateWithLifecycle()

    val lastNonEmptyStack = rememberLastNonEmpty(libraryDetailStack)
    AnimatedVisibility(
        modifier = modifier,
        visible = libraryDetailStack.isNotEmpty(),
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
    ) {
        // Navigating within the open overlay animates between levels, keyed by each entry's identity
        // so a field changing on the current entry never triggers it.
        val stackShape = lastNonEmptyStack.map { it.stackIdentity() }
        // AnimatedContent disposes each level's content, so its saved state is kept per stack entry
        // (as Jetpack Navigation does for back stacks) and restored when that entry returns.
        val saveableStateHolder = rememberSaveableStateHolder()
        // Both slots of a transition (exiting and entering) resolve their own detail from this map;
        // sharing one detail registered the same SaveableStateProvider key twice and crashed.
        val detailByIdentity = remember { mutableMapOf<Any, LibraryDetail>() }
        lastNonEmptyStack.forEach { detailByIdentity[it.stackIdentity()] = it }
        // An opaque backdrop outside the per-slot fades, so the library underneath never shows through.
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.background),
            )
            AnimatedContent(
                targetState = stackShape,
                transitionSpec = { detailStackTransition() },
                label = "libraryDetailStack",
            ) { animatedShape ->
                val detail = animatedShape.lastOrNull()?.let { detailByIdentity[it] }
                if (detail != null) {
                    // Depth is part of the key: the same page can be on the stack twice (an artist, then that
                    // artist again from Now Playing) and both slots would otherwise share a key.
                    saveableStateHolder.SaveableStateProvider(key = "${animatedShape.size}:${detail.stackIdentity()}") {
                        LibraryDetailSlot(
                            detail,
                            playback,
                            navigation,
                            userData,
                            library,
                            metadata,
                            playbackQueue,
                            transport,
                            sheet,
                            hasCurrentTrack,
                        )
                    }
                }
            }
        }
    }
}

/**
 * A stable identity for a stack entry, so a future field on one of these data classes changing in
 * place can never be mistaken for a real navigation (push/pop).
 */
private fun LibraryDetail.stackIdentity(): Any =
    when (this) {
        is LibraryDetail.Album -> "album:$key"
        is LibraryDetail.Artist -> "artist:$name"
        is LibraryDetail.Genre -> "genre:$name"
        is LibraryDetail.PlaylistDetail -> "playlist:$playlistId"
        is LibraryDetail.Spotlight -> "spotlight:${category.name}"
    }

/**
 * The content reads this, not the live stack: closing pops the stack to empty to start the exit animation, and the
 * content must stay visible while it slides away. It is mirrored during composition rather than from a
 * LaunchedEffect, which would leave the first composition with an empty stack and make the overlay zoom in on the
 * first open of the app.
 */
@Composable
private fun rememberLastNonEmpty(stack: List<LibraryDetail>): List<LibraryDetail> {
    val mirror =
        remember {
            object {
                var value: List<LibraryDetail> = emptyList()
            }
        }
    if (stack.isNotEmpty()) mirror.value = stack
    return mirror.value
}

private fun AnimatedContentTransitionScope<List<Any>>.detailStackTransition(): ContentTransform {
    // `using null` drops the default clipping SizeTransform (every level is full-screen), and the slide is a tween
    // because a spring overshoots by a pixel or two at the end.
    val slideSpec = tween<IntOffset>(durationMillis = 300, easing = FastOutSlowInEasing)
    return if (targetState.size > initialState.size) {
        (slideInVertically(animationSpec = slideSpec, initialOffsetY = { it }) + fadeIn()) togetherWith
            fadeOut() using null
    } else {
        fadeIn() togetherWith
            (slideOutVertically(animationSpec = slideSpec, targetOffsetY = { it }) + fadeOut()) using null
    }
}
