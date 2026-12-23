package com.vui.vaporwave.ui.screens.metadata

import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.components.ArtworkSquare

/**
 * The artwork square with a pencil badge that picks a new image (which then opens the cropper): the
 * freshly cropped image once there is one, otherwise the current cover.
 */
@Composable
internal fun MetadataArtworkEditor(
    artSize: Dp,
    form: MetadataFormState,
    initialArtworkUri: Uri?,
    isSaving: Boolean,
    onPickImage: () -> Unit,
) {
    val croppedArtwork = form.croppedArtwork
    ArtworkSquare(
        uri = if (croppedArtwork == null) initialArtworkUri else null,
        placeholderIcon = Icons.Default.MusicNote,
        size = artSize,
        placeholderSize = 64.dp,
    ) {
        if (croppedArtwork != null) {
            Image(
                bitmap = remember(croppedArtwork) { croppedArtwork.asImageBitmap() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
        // A 36dp badge inside a 48dp touch target.
        Box(
            modifier =
                Modifier
                    .align(Alignment.BottomEnd)
                    .minimumInteractiveComponentSize()
                    .clip(CircleShape)
                    .clickable(enabled = !isSaving, role = Role.Button, onClick = onPickImage),
            contentAlignment = Alignment.Center,
        ) {
            Surface(
                modifier = Modifier.size(36.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 4.dp,
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Change artwork",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp),
                    )
                }
            }
        }
    }
}
