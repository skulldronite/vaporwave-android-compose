package com.vui.vaporwave.model

/** Most tracks shown in the Recently Added list. */
private const val RECENTLY_ADDED_LIMIT = 200

/** Most tracks shown in each of the Most Played and Recently Played lists. */
private const val PLAY_HISTORY_LIMIT = 125

/** Tracks whose title, artist, album or format badge contains [query]; everything when it is blank. */
fun filterTracks(tracks: List<AudioTrack>, query: String): List<AudioTrack> {
    if (query.isBlank()) return tracks
    return tracks.filter {
        it.title.contains(query, ignoreCase = true) ||
            it.artist.contains(query, ignoreCase = true) ||
            it.album.contains(query, ignoreCase = true) ||
            it.formatBadge.contains(query, ignoreCase = true)
    }
}

/** One summary per album name, sorted by name ignoring case. */
fun buildAlbumSummaries(tracks: List<AudioTrack>): List<AlbumSummary> = tracks.groupBy { it.album }
    .map { (album, tracksInAlbum) ->
        AlbumSummary(
            name = album,
            artist = tracksInAlbum.first().artist,
            artworkUri = tracksInAlbum.firstOrNull { it.artworkUri != null }?.artworkUri,
            trackCount = tracksInAlbum.size,
            latestDateAddedMs = tracksInAlbum.maxOf { it.dateAddedMs }
        )
    }
    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

/**
 * One summary per artist name, sorted by name ignoring case. Standalone artist photos aren't
 * available, so the artwork is borrowed from one of the artist's tracks.
 */
fun buildArtistSummaries(tracks: List<AudioTrack>): List<ArtistSummary> = tracks.groupBy { it.artist }
    .map { (artist, tracksByArtist) ->
        ArtistSummary(
            name = artist,
            trackCount = tracksByArtist.size,
            artworkUri = tracksByArtist.firstOrNull { it.artworkUri != null }?.artworkUri,
            latestDateAddedMs = tracksByArtist.maxOf { it.dateAddedMs }
        )
    }
    .sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.name })

/** The newest tracks first, skipping any with no known date added. */
fun selectRecentlyAdded(tracks: List<AudioTrack>): List<AudioTrack> = tracks.filter { it.dateAddedMs > 0L }
    .sortedByDescending { it.dateAddedMs }
    .take(RECENTLY_ADDED_LIMIT)

/**
 * Most played and recently played tracks, computed together so the filtering work is done once.
 *
 * Most played is ranked by total estimated playtime (play count x duration) rather than raw play
 * count, so a handful of plays of a long track can outrank many plays of a short one. Both lists
 * are capped at [PLAY_HISTORY_LIMIT].
 */
fun rankPlayHistory(
    tracks: List<AudioTrack>,
    stats: Map<Long, PlayStat>
): Pair<List<AudioTrack>, List<AudioTrack>> {
    val mostPlayed = tracks
        .filter { (stats[it.id]?.playCount ?: 0) > 0 }
        .sortedByDescending { stats.getValue(it.id).playCount.toLong() * it.durationMs }
        .take(PLAY_HISTORY_LIMIT)
    val recentlyPlayed = tracks
        .filter { (stats[it.id]?.lastPlayedAt ?: 0L) > 0L }
        .sortedByDescending { stats.getValue(it.id).lastPlayedAt }
        .take(PLAY_HISTORY_LIMIT)
    return mostPlayed to recentlyPlayed
}
