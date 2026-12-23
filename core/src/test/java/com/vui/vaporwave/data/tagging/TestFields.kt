package com.vui.vaporwave.data.tagging

/** Tag fields for a test, defaulting the ones the test does not care about. */
internal fun testFields(
    title: String = "New title",
    artist: String = "",
    album: String = "",
    albumArtist: String = "",
    trackNumber: Int = 0,
    discNumber: Int = 0,
    artwork: ByteArray? = null,
    clearTrackNumber: Boolean = false,
    clearDiscNumber: Boolean = false,
) = MetadataFields(
    title = title,
    artist = artist,
    album = album,
    albumArtist = albumArtist,
    genre = "",
    recordingDate = "",
    trackNumber = trackNumber,
    discNumber = discNumber,
    artworkJpeg = artwork,
    clearTrackNumber = clearTrackNumber,
    clearDiscNumber = clearDiscNumber,
)
