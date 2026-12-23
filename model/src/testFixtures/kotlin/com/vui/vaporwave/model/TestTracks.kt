package com.vui.vaporwave.model

import kotlinx.collections.immutable.toImmutableList

/** Builds a track for tests, defaulting everything the test doesn't care about. */
fun track(
    id: Long,
    title: String = "Title $id",
    artist: String = "Artist",
    album: String = "Album",
    durationMs: Long = 100_000L,
    mimeType: String? = "audio/mpeg",
    dateAddedMs: Long = 0L,
    genres: List<String> = listOf(UNKNOWN_GENRE),
    albumArtist: String = "",
    albumId: Long = 0L,
    trackNumber: Int = 0,
    discNumber: Int = 0,
    bitrateKbps: Int = 0,
    sampleRateHz: Int = 0,
    bitDepth: Int = 0,
    year: Int = 0,
) = AudioTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    mimeType = mimeType,
    dateAddedMs = dateAddedMs,
    genres = genres.toImmutableList(),
    albumArtist = albumArtist,
    albumId = albumId,
    trackNumber = trackNumber,
    discNumber = discNumber,
    bitrateKbps = bitrateKbps,
    sampleRateHz = sampleRateHz,
    bitDepth = bitDepth,
    year = year,
)
