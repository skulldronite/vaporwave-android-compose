package com.vui.vaporwave.model

import android.net.Uri
import androidx.compose.runtime.Immutable

/** What the Albums, Genres and Artists lists need from each of their rows. */
interface LibrarySummary {
    val name: String
    val trackCount: Int
    val artworkUri: Uri?
}

// All three carry an android.net.Uri, which the Compose compiler can't infer stability for -- without
// the annotation these are treated as unstable and cost skippability in the album/artist lists.
@Immutable
data class AlbumSummary(
    override val name: String,
    val artist: String,
    override val artworkUri: Uri?,
    override val trackCount: Int,
    val latestDateAddedMs: Long = 0L,
    /** [AudioTrack.albumKey] of the album's tracks: what tells it apart from a same-titled album. */
    val key: String = name,
) : LibrarySummary

@Immutable
data class GenreSummary(
    override val name: String,
    override val trackCount: Int,
    override val artworkUri: Uri?,
    val latestDateAddedMs: Long = 0L,
) : LibrarySummary

@Immutable
data class ArtistSummary(
    override val name: String,
    override val trackCount: Int,
    override val artworkUri: Uri?,
    val latestDateAddedMs: Long = 0L,
) : LibrarySummary
