package com.vui.vaporwave.model

/** Builds a track for tests, defaulting everything the test doesn't care about. */
internal fun track(
    id: Long,
    title: String = "Title $id",
    artist: String = "Artist",
    album: String = "Album",
    durationMs: Long = 100_000L,
    mimeType: String? = "audio/mpeg",
    dateAddedMs: Long = 0L,
    genres: List<String> = listOf(UNKNOWN_GENRE)
) = AudioTrack(
    id = id,
    title = title,
    artist = artist,
    album = album,
    durationMs = durationMs,
    mimeType = mimeType,
    dateAddedMs = dateAddedMs,
    genres = genres
)
