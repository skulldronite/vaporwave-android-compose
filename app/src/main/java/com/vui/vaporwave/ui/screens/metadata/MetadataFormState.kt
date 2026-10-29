package com.vui.vaporwave.ui.screens.metadata

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.ui.MetadataEditTarget
import java.io.ByteArrayOutputStream

/**
 * The editable fields of the metadata editor, prefilled from the target's current tags. Every
 * field is a literal overwrite on save, not a diff, so each must start at the track's *current*
 * value -- an untouched blank field would silently wipe that tag.
 */
@Stable
internal class MetadataFormState(target: MetadataEditTarget, extended: ExtendedTrackMetadata) {
    private val track = (target as? MetadataEditTarget.Track)?.track

    var title by mutableStateOf(track?.title.orEmpty())
    var artist by mutableStateOf(
        when (target) {
            is MetadataEditTarget.Track -> target.track.artist
            is MetadataEditTarget.Album -> target.artist
        }
    )
    var album by mutableStateOf(
        when (target) {
            is MetadataEditTarget.Track -> target.track.album
            is MetadataEditTarget.Album -> target.name
        }
    )
    var albumArtist by mutableStateOf(extended.albumArtist ?: artist)
    var genre by mutableStateOf(extended.genre.orEmpty())
    var recordingDate by mutableStateOf(extended.recordingDate.orEmpty())
    var trackNumber by mutableStateOf(track?.trackNumber?.takeIf { it > 0 }?.toString().orEmpty())
    var discNumber by mutableStateOf(track?.discNumber?.takeIf { it > 0 }?.toString().orEmpty())

    /** The artwork picked and cropped in this session, if any. */
    var croppedArtwork by mutableStateOf<Bitmap?>(null)

    fun toFields() = MetadataFields(
        title = title,
        artist = artist,
        album = album,
        albumArtist = albumArtist,
        genre = genre,
        recordingDate = recordingDate,
        trackNumber = trackNumber.toIntOrNull() ?: 0,
        discNumber = discNumber.toIntOrNull() ?: 0,
        artworkJpeg = croppedArtwork?.let { toJpegBytes(it) }
    )
}

@Composable
internal fun rememberMetadataFormState(target: MetadataEditTarget, extended: ExtendedTrackMetadata): MetadataFormState = remember(target, extended) { MetadataFormState(target, extended) }

private fun toJpegBytes(bitmap: Bitmap): ByteArray = ByteArrayOutputStream().use { out ->
    bitmap.compress(Bitmap.CompressFormat.JPEG, 92, out)
    out.toByteArray()
}
