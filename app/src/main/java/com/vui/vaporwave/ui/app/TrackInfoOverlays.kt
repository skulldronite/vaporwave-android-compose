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
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.ui.MetadataEditTarget
import com.vui.vaporwave.ui.MetadataSaveState
import com.vui.vaporwave.ui.MusicViewModel
import com.vui.vaporwave.ui.screens.TrackDetailsScreen
import com.vui.vaporwave.ui.screens.metadata.MetadataEditorScreen

/**
 * Track Details -- opened from a track row's overflow menu -- and the metadata editor, which its
 * own edit pencil (or an album's pencil) opens. Rendered after the album/artist/playlist overlay
 * (not alongside it), since that overlay is itself full-screen and was otherwise drawn on top of
 * these, making them invisible even though the state change was firing correctly.
 */
@Composable
fun TrackInfoOverlays(viewModel: MusicViewModel) {
    val trackDetailsTarget by viewModel.navigation.trackDetailsTarget.collectAsStateWithLifecycle()
    val metadataEditTarget by viewModel.metadata.metadataEditTarget.collectAsStateWithLifecycle()
    val metadataSaveState by viewModel.metadata.metadataSaveState.collectAsStateWithLifecycle()

    // Track Details -- opened from a track row's overflow menu. Its own edit pencil opens
    // the metadata editor for that same track, so both are handled together here. Rendered
    // after the album/artist/playlist overlay above (not alongside it, further up), since
    // that overlay is itself full-screen and was otherwise drawn on top of this one, making
    // Track Details/the editor invisible even though the state change was firing correctly.
    //
    // Mirrored (same technique as lastNonEmptyStack above) so the slide-out animation keeps
    // rendering the track it's closing for, instead of the content vanishing the instant
    // trackDetailsTarget goes null and the animation playing out on an empty Box.
    val trackDetailsMirror = remember {
        object {
            var value: AudioTrack? = null
        }
    }
    if (trackDetailsTarget != null) trackDetailsMirror.value = trackDetailsTarget
    val lastTrackDetails = trackDetailsMirror.value
    AnimatedVisibility(
        visible = trackDetailsTarget != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        if (lastTrackDetails != null) {
            var extendedMetadata by remember(lastTrackDetails) { mutableStateOf<ExtendedTrackMetadata?>(null) }
            LaunchedEffect(lastTrackDetails) {
                extendedMetadata = viewModel.fetchExtendedMetadata(lastTrackDetails)
            }
            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                TrackDetailsScreen(
                    track = lastTrackDetails,
                    extended = extendedMetadata,
                    onBack = { viewModel.navigation.closeTrackDetails() },
                    onEditClick = { viewModel.metadata.openMetadataEditor(MetadataEditTarget.Track(lastTrackDetails)) }
                )
            }
        }
    }

    // Metadata editor -- opened either from Track Details' pencil, or an album's own pencil
    // icon (batch-editing that album's shared fields). Mirrored for the same reason as above.
    val metadataEditMirror = remember {
        object {
            var value: MetadataEditTarget? = null
        }
    }
    if (metadataEditTarget != null) metadataEditMirror.value = metadataEditTarget
    val lastMetadataEdit = metadataEditMirror.value
    AnimatedVisibility(
        visible = metadataEditTarget != null,
        enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
        exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
    ) {
        if (lastMetadataEdit != null) {
            // A representative track to prefetch genre/recording date/album artist from --
            // every field in the editor must be prefilled with the *current* tag value before
            // it's shown (see MetadataEditorScreen's doc comment), so the screen isn't
            // composed at all until this resolves.
            val representativeTrack = when (lastMetadataEdit) {
                is MetadataEditTarget.Track -> lastMetadataEdit.track
                is MetadataEditTarget.Album -> lastMetadataEdit.tracks.firstOrNull()
            }
            var extendedForEditor by remember(lastMetadataEdit) { mutableStateOf<ExtendedTrackMetadata?>(null) }
            LaunchedEffect(lastMetadataEdit) {
                extendedForEditor = representativeTrack?.let { viewModel.fetchExtendedMetadata(it) }
                    ?: ExtendedTrackMetadata()
            }

            // Closing the editor once a save actually finishes -- but only while the editor
            // is still the live target, so a stale Done from a previous edit (still playing
            // out its close animation via the mirror above) can't fire this again.
            LaunchedEffect(metadataSaveState, metadataEditTarget) {
                if (metadataSaveState is MetadataSaveState.Done && metadataEditTarget != null) {
                    viewModel.metadata.closeMetadataEditor()
                }
            }

            Surface(
                modifier = Modifier.fillMaxSize(),
                color = MaterialTheme.colorScheme.background,
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            ) {
                val extended = extendedForEditor
                if (extended != null) {
                    MetadataEditorScreen(
                        target = lastMetadataEdit,
                        extended = extended,
                        saveState = metadataSaveState,
                        onSave = { fields -> viewModel.metadata.saveMetadata(lastMetadataEdit, fields) },
                        onBack = { viewModel.metadata.closeMetadataEditor() }
                    )
                } else {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        androidx.compose.material3.CircularProgressIndicator()
                    }
                }
            }
        }
    }
}
