package com.vui.vaporwave.ui.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.ui.screens.TrackDetailsScreen
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState

/**
 * Track Details -- opened from a track row's overflow menu -- and the metadata editor, which its
 * own edit pencil (or an album's pencil) opens. Rendered after the album/artist/playlist overlay
 * (not alongside it), since that overlay is itself full-screen and was otherwise drawn on top of
 * these, making them invisible even though the state change was firing correctly.
 */
@Composable
fun TrackInfoOverlays(
    navigation: NavigationState,
    metadata: MetadataEditing,
    onFetchExtendedMetadata: suspend (AudioTrack) -> ExtendedTrackMetadata,
    modifier: Modifier = Modifier,
) {
    val fetchExtendedMetadata by rememberUpdatedState(onFetchExtendedMetadata)
    Box(modifier = modifier) {
        val trackDetailsTarget by navigation.trackDetailsTarget.collectAsStateWithLifecycle()

        // Mirrored (same technique as lastNonEmptyStack in LibraryDetailOverlay) so the slide-out
        // animation keeps rendering the track it is closing for.
        val trackDetailsMirror =
            remember {
                object {
                    var value: AudioTrack? = null
                }
            }
        if (trackDetailsTarget != null) trackDetailsMirror.value = trackDetailsTarget
        val lastTrackDetails = trackDetailsMirror.value
        AnimatedVisibility(
            visible = trackDetailsTarget != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            if (lastTrackDetails != null) {
                var extendedMetadata by remember(lastTrackDetails) { mutableStateOf<ExtendedTrackMetadata?>(null) }
                LaunchedEffect(lastTrackDetails) {
                    extendedMetadata = fetchExtendedMetadata(lastTrackDetails)
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    TrackDetailsScreen(
                        track = lastTrackDetails,
                        extended = extendedMetadata,
                        onBack = { navigation.overlays.closeTrackDetails() },
                        onEditClick = {
                            metadata.openMetadataEditor(MetadataEditTarget.Track(lastTrackDetails))
                        },
                    )
                }
            }
        }

        MetadataEditorOverlay(metadata, onFetchExtendedMetadata)
    }
}
