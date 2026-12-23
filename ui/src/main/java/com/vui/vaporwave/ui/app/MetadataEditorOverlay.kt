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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.model.MetadataSaveState
import com.vui.vaporwave.ui.screens.metadata.MetadataEditorScreen
import com.vui.vaporwave.ui.state.MetadataEditing

/** Keeps the closing editor visible until its exit transition finishes. */
@Composable
internal fun MetadataEditorOverlay(
    metadata: MetadataEditing,
    onFetchExtendedMetadata: suspend (AudioTrack) -> ExtendedTrackMetadata,
    modifier: Modifier = Modifier,
) {
    val fetchExtendedMetadata by rememberUpdatedState(onFetchExtendedMetadata)
    val metadataEditTarget by metadata.metadataEditTarget.collectAsStateWithLifecycle()
    val metadataSaveState by metadata.metadataSaveState.collectAsStateWithLifecycle()
    Box(modifier = modifier) {
        // Metadata editor -- opened either from Track Details' pencil, or an album's own pencil
        // icon (batch-editing that album's shared fields). Mirrored for the same reason as above.
        val metadataEditMirror =
            remember {
                object {
                    var value: MetadataEditTarget? = null
                }
            }
        if (metadataEditTarget != null) metadataEditMirror.value = metadataEditTarget
        val lastMetadataEdit = metadataEditMirror.value
        AnimatedVisibility(
            visible = metadataEditTarget != null,
            enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
            exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
        ) {
            if (lastMetadataEdit != null) {
                // A representative track to prefetch genre/recording date/album artist from --
                // every field in the editor must be prefilled with the *current* tag value before
                // it's shown (see MetadataEditorScreen's doc comment), so the screen isn't
                // composed at all until this resolves.
                val representativeTrack =
                    when (lastMetadataEdit) {
                        is MetadataEditTarget.Track -> lastMetadataEdit.track
                        is MetadataEditTarget.Album -> lastMetadataEdit.tracks.firstOrNull()
                    }
                var extendedForEditor by remember(lastMetadataEdit) { mutableStateOf<ExtendedTrackMetadata?>(null) }
                LaunchedEffect(lastMetadataEdit) {
                    extendedForEditor = representativeTrack?.let { fetchExtendedMetadata(it) }
                        ?: ExtendedTrackMetadata()
                }

                // Closing the editor once a save actually finishes -- but only while the editor
                // is still the live target, so a stale Done from a previous edit (still playing
                // out its close animation via the mirror above) can't fire this again.
                LaunchedEffect(metadataSaveState, metadataEditTarget) {
                    if (metadataSaveState is MetadataSaveState.Done && metadataEditTarget != null) {
                        metadata.closeMetadataEditor()
                    }
                }

                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                    shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                ) {
                    val extended = extendedForEditor
                    if (extended != null) {
                        MetadataEditorScreen(
                            target = lastMetadataEdit,
                            extended = extended,
                            saveState = metadataSaveState,
                            onSave = { fields, baseline ->
                                metadata.saveMetadata(lastMetadataEdit, fields, baseline)
                            },
                            onBack = { metadata.closeMetadataEditor() },
                        )
                    } else {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }
            }
        }
    }
}
