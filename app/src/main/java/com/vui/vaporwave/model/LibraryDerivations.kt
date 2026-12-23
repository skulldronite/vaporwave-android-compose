package com.vui.vaporwave.model

/** Most tracks shown in the Recently Added list. */
private const val RECENTLY_ADDED_LIMIT = 200

/** Most tracks shown in each of the Most Played and Recently Played lists. */
private const val PLAY_HISTORY_LIMIT = 125

/**
 * Tracks whose title, artist, album or format badge contains [query], ignoring case and accents; everything when it is
 * blank.
 */
fun filterTracks(
    tracks: List<AudioTrack>,
    query: String,
): List<AudioTrack> {
    if (query.isBlank()) return tracks
    val key = searchKey(query)
    return tracks.filter { it.searchText.contains(key) }
}

/** Shown as the artist of an album with no album-artist tag whose tracks are by several artists. */
const val VARIOUS_ARTISTS = "Various Artists"

// The album-artist tag where there is one; otherwise the tracks' artist, or "Various Artists" when
// they differ (a compilation), not whichever track happened to be scanned first.
private fun albumArtistOf(tracks: List<AudioTrack>): String {
    tracks.firstOrNull { it.albumArtist.isNotBlank() }?.let { return it.albumArtist }
    val first = tracks.first().artist
    return if (tracks.any { artistKey(it.artist) != artistKey(first) }) VARIOUS_ARTISTS else first
}

/** One summary per album (see [AudioTrack.albumKey]), sorted by name. */
fun buildAlbumSummaries(tracks: List<AudioTrack>): List<AlbumSummary> =
    tracks
        .groupBy { it.albumKey }
        .map { (key, tracksInAlbum) ->
            val first = tracksInAlbum.first()
            AlbumSummary(
                name = first.album,
                key = key,
                artist = albumArtistOf(tracksInAlbum),
                artworkUri = tracksInAlbum.firstOrNull { it.artworkUri != null }?.artworkUri,
                trackCount = tracksInAlbum.size,
                latestDateAddedMs = tracksInAlbum.maxOf { it.dateAddedMs },
            )
        }.sortedByName { it.name }

/**
 * One summary per artist, sorted by name. "AC/DC" and "Ac/Dc" are the same artist (see [artistKey]);
 * the name shown is the spelling most of their tracks use. Standalone artist photos aren't
 * available, so the artwork is borrowed from one of the artist's tracks.
 */
fun buildArtistSummaries(tracks: List<AudioTrack>): List<ArtistSummary> =
    tracks
        .groupBy { artistKey(it.artist) }
        .map { (_, tracksByArtist) ->
            ArtistSummary(
                name = mostCommonSpelling(tracksByArtist.map { it.artist }),
                trackCount = tracksByArtist.size,
                artworkUri = tracksByArtist.firstOrNull { it.artworkUri != null }?.artworkUri,
                latestDateAddedMs = tracksByArtist.maxOf { it.dateAddedMs },
            )
        }.sortedByName { it.name }

/** The newest tracks first, skipping any with no known date added. */
fun selectRecentlyAdded(tracks: List<AudioTrack>): List<AudioTrack> =
    tracks
        .filter { it.dateAddedMs > 0L }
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
    stats: Map<Long, PlayStat>,
): Pair<List<AudioTrack>, List<AudioTrack>> {
    val mostPlayed =
        tracks
            .filter { (stats[it.id]?.playCount ?: 0) > 0 }
            .sortedByDescending { stats.getValue(it.id).playCount.toLong() * it.durationMs }
            .take(PLAY_HISTORY_LIMIT)
    val recentlyPlayed =
        tracks
            .filter { (stats[it.id]?.lastPlayedAt ?: 0L) > 0L }
            .sortedByDescending { stats.getValue(it.id).lastPlayedAt }
            .take(PLAY_HISTORY_LIMIT)
    return mostPlayed to recentlyPlayed
}
