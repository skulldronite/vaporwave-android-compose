package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.ui.LibraryDetail
import com.vui.vaporwave.ui.MusicViewModel

/**
 * Album / artist / playlist / spotlight detail pages: a top-level overlay, for the same reason as
 * search -- it rises up over the *entire* screen (status bar and top bar included) rather than
 * being confined to the library tab's own content area beneath the top bar.
 */
@Composable
fun LibraryDetailOverlay(viewModel: MusicViewModel, sheet: SheetController) {
    val libraryDetailStack by viewModel.navigation.libraryDetailStack.collectAsStateWithLifecycle()
    val currentTrack by viewModel.currentTrack.collectAsStateWithLifecycle()

    // The content below reads lastNonEmptyStack rather than libraryDetailStack directly:
    // closing pops the stack (eventually to empty, to start the exit animation), but the
    // content lambda keeps recomposing throughout that animation. Reading the live (already
    // popped) state here would blank the overlay out instantly instead of letting it slide
    // away with its content still visible.
    //
    // Mirrored synchronously during composition, and deliberately not snapshot state: doing
    // this from a LaunchedEffect instead meant the overlay's *first* composition still saw an
    // empty stack (effects run after composition), so it composed nothing -- a 0x0 container
    // -- and then animated from that into the real content one pass later, which read as a
    // zoom on the first open of the app. libraryDetailStack is the real state driving
    // recomposition here, so this write must not schedule a pass of its own.
    val stackMirror = remember {
        object {
            var value: List<LibraryDetail> = emptyList()
        }
    }
    if (libraryDetailStack.isNotEmpty()) stackMirror.value = libraryDetailStack
    val lastNonEmptyStack = stackMirror.value
    AnimatedVisibility(
        visible = libraryDetailStack.isNotEmpty(),
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        // A second, inner transition for navigating *within* the overlay while it's already
        // open -- pushing/popping a level animates between them without touching the outer
        // AnimatedVisibility above (which only cares about the overlay's own show/hide).
        // Keyed by the stack's shape (which entries, not their internal fields) so a field
        // changing on the current entry can never accidentally trigger this transition.
        val stackShape = lastNonEmptyStack.map { it.stackIdentity() }
        // AnimatedContent below fully disposes and later recreates each level's content when
        // the stack shape changes (e.g. pushing an album on top of an artist) -- without this,
        // any remember{} state inside that level (like which tab the artist screen was on) is
        // gone by the time you navigate back to it, resetting to its initial value instead of
        // where you left it. Keyed per stack entry so returning to the *same* entry restores
        // its own saved state, the same mechanism Jetpack Navigation uses for back stacks.
        val saveableStateHolder = rememberSaveableStateHolder()
        // AnimatedContent composes two slots at once during a transition -- the exiting level
        // and the entering one -- each called with its OWN frozen shape (the parameter below),
        // not the live one. This map is what lets an exiting slot still resolve *its* detail
        // (which may have already been popped off libraryDetailStack by the time it renders)
        // instead of every slot falling back to whatever is newest. Entries are never removed:
        // there are only ever a handful of stack levels in play, and getting this wrong sent
        // both slots to the same detail during a push, which then registered the same
        // SaveableStateProvider key twice at once and crashed.
        val detailByIdentity = remember { mutableMapOf<Any, LibraryDetail>() }
        lastNonEmptyStack.forEach { detailByIdentity[it.stackIdentity()] = it }
        // Wraps AnimatedContent so this backdrop sits entirely outside the per-slot transform
        // it applies (each slot's own fade/slide, including the alpha ramp on push/pop) --
        // a static, never-fading opaque layer behind both slots, so a slot fading through
        // never reveals whatever's behind the *entire* overlay (the real Library screen
        // underneath it) instead of another opaque surface.
        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
            AnimatedContent(
                targetState = stackShape,
                transitionSpec = {
                    // `using null` because togetherWith otherwise attaches a default
                    // SizeTransform (clipping, spring-animated) -- every level here is a
                    // full-screen page, so there is never a size difference worth animating,
                    // and any that did appear would show up as a clipped zoom.
                    //
                    // The slide itself is an explicit tween, not slideInVertically/
                    // slideOutVertically's own default (spring-based) animationSpec -- a
                    // spring settling into its target isn't perfectly critically damped, so it
                    // was overshooting by a pixel or two right at the end and correcting back,
                    // a barely-visible "judder" as a pushed screen finished sliding into place.
                    // tween is a monotonic interpolation with no overshoot by construction.
                    val slideSpec = tween<IntOffset>(durationMillis = 300, easing = FastOutSlowInEasing)
                    if (targetState.size > initialState.size) {
                        (slideInVertically(animationSpec = slideSpec, initialOffsetY = { it }) + fadeIn()) togetherWith
                            fadeOut() using null
                    } else {
                        fadeIn() togetherWith
                            (slideOutVertically(animationSpec = slideSpec, targetOffsetY = { it }) + fadeOut()) using null
                    }
                },
                label = "libraryDetailStack"
            ) { animatedShape ->
                val detail = animatedShape.lastOrNull()?.let { detailByIdentity[it] }
                if (detail != null) {
                    // Depth is part of the key: the same page can legitimately be on the stack twice (e.g. an
                    // artist's page, then that same artist opened again from Now Playing), and the exiting
                    // and entering slots would otherwise share one key and crash.
                    saveableStateHolder.SaveableStateProvider(key = "${animatedShape.size}:${detail.stackIdentity()}") {
                        Box(modifier = Modifier.fillMaxSize()) {
                            // The MiniPlayer below is a sibling of the screen's own list rather than
                            // wired through a Scaffold's innerPadding (see the comment above this
                            // overlay's AnimatedVisibility), so the list has no automatic way to know
                            // how tall the bar actually renders -- that height varies with the device's
                            // navigation bar style/inset (gesture vs. legacy 3-button nav). Measuring it
                            // here and feeding it back down as contentPadding replaces what used to be
                            // a fixed 120.dp guess, which left list content visible underneath the bar
                            // on devices where the real bar was taller than that guess.
                            val miniPlayerDensity = LocalDensity.current
                            var miniPlayerHeight by remember { mutableStateOf(120.dp) }
                            Surface(
                                modifier = Modifier.fillMaxSize(),
                                color = MaterialTheme.colorScheme.background,
                                // Rounded top corners, matching the search card -- these overlays
                                // rise up from the bottom the same way, so they should read as the
                                // same kind of lifted card rather than a flat, square-cornered page.
                                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
                            ) {
                                LibraryDetailPage(
                                    detail = detail,
                                    viewModel = viewModel,
                                    bottomContentPadding = miniPlayerHeight
                                )
                            }

                            // The Scaffold's own mini player is hidden behind this overlay (it fully covers the screen),
                            // so without this, playing a track from inside an album/artist/playlist page would leave no
                            // visible player at all until backing out. Deliberately not its own AnimatedVisibility: this
                            // whole Box already rides the outer slide/fade when the overlay itself opens or closes, and
                            // giving this its own independent enter/exit on top of that doubled up into a visible second
                            // fade right as the overlay closed.
                            if (currentTrack != null) {
                                AppMiniPlayer(
                                    viewModel = viewModel,
                                    sheet = sheet,
                                    modifier = Modifier
                                        .align(Alignment.BottomCenter)
                                        .windowInsetsPadding(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
                                        .onSizeChanged { size ->
                                            miniPlayerHeight = with(miniPlayerDensity) { size.height.toDp() }
                                        }
                                )
                            }
                        }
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
private fun LibraryDetail.stackIdentity(): Any = when (this) {
    is LibraryDetail.Album -> "album:$name"
    is LibraryDetail.Artist -> "artist:$name"
    is LibraryDetail.Genre -> "genre:$name"
    is LibraryDetail.PlaylistDetail -> "playlist:$playlistId"
    is LibraryDetail.Spotlight -> "spotlight:${category.name}"
}
