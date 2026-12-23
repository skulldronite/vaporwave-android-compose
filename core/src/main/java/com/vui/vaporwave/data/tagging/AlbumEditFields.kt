package com.vui.vaporwave.data.tagging

import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata

/**
 * The fields to write to one track of an album edit. The writers treat every field as a literal
 * overwrite, but the album form is prefilled from a single representative track, so a value left
 * untouched ([baseline]) must not reach the other tracks: each keeps its own. Title and track and
 * disc numbers are always the track's own; album name and artwork are shared by definition.
 */
fun MetadataFields.forAlbumTrack(
    baseline: MetadataFields,
    track: AudioTrack,
    own: ExtendedTrackMetadata,
): MetadataFields =
    copy(
        title = track.title,
        trackNumber = track.trackNumber,
        discNumber = track.discNumber,
        artist = if (artist == baseline.artist) track.artist else artist,
        albumArtist = if (albumArtist == baseline.albumArtist) own.albumArtist.orEmpty() else albumArtist,
        genre = if (genre == baseline.genre) own.genre.orEmpty() else genre,
        recordingDate = if (recordingDate == baseline.recordingDate) own.recordingDate.orEmpty() else recordingDate,
    )
