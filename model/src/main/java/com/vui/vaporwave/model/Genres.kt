package com.vui.vaporwave.model

import android.net.Uri
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
import java.util.Locale

private const val COVER_ORDER_MULTIPLIER = -7046029254386353131L

/** Every track with no usable genre tag lands in this one genre. */
const val UNKNOWN_GENRE = "Unknown"

/**
 * Turns a raw genre tag into the genres a track belongs to. Blank or "unknown"-ish tags become
 * [UNKNOWN_GENRE]. A tag with several genres separated by ';' (or a null character, which is how
 * some taggers store multiple values) yields each genre on its own *and* the combined tag as a
 * genre of its own -- so "Rock; Metal" is listed under Rock, under Metal, and under "Rock; Metal".
 * '/' deliberately isn't a separator: it's part of real genre names ("R&B/Soul", "Hip-Hop/Rap").
 */
fun parseGenres(raw: String?): ImmutableList<String> {
    fun isUnknown(value: String) =
        value.isBlank() ||
            value.equals("unknown", ignoreCase = true) ||
            value.equals("<unknown>", ignoreCase = true)

    val cleaned = raw.orEmpty().replace('\u0000', ';').trim()
    val parts = cleaned.split(';').map { it.trim() }.filter { !isUnknown(it) }
    if (parts.isEmpty()) return persistentListOf(UNKNOWN_GENRE)
    return if (parts.size == 1) {
        parts.toImmutableList()
    } else {
        val combined = parts.joinToString("; ")
        (parts + combined).distinctBy { it.lowercase(Locale.ROOT) }.toImmutableList()
    }
}

/** What two spellings of a genre must share to be one genre: their lower-case form. */
fun genreKey(genre: String): String = genre.lowercase(Locale.ROOT)

/** True when [track] belongs to [genre] (case-insensitive, matching how genres are grouped). */
fun AudioTrack.isInGenre(genre: String): Boolean {
    val key = genreKey(genre)
    return genres.any { genreKey(it) == key }
}

/** The tracks of one genre, all its spellings merged, and the spelling shown for it. */
class GenreGroup(
    val name: String,
    val tracks: ImmutableList<AudioTrack>,
)

/**
 * Groups the tracks by genre, case-insensitively ("rock" and "Rock" are one genre, shown under
 * whichever spelling is most common). Depends on the tracks alone, so it is done once per library
 * change; the covers, which follow play counts, are chosen separately by [toSummaries].
 */
fun groupGenres(tracks: List<AudioTrack>): List<GenreGroup> {
    val byKey = LinkedHashMap<String, MutableList<AudioTrack>>()
    val spellings = HashMap<String, MutableList<String>>()
    for (track in tracks) {
        for (genre in track.genres) {
            val key = genreKey(genre)
            byKey.getOrPut(key) { mutableListOf() }.add(track)
            spellings.getOrPut(key) { mutableListOf() }.add(genre)
        }
    }
    return byKey.map { (key, genreTracks) ->
        GenreGroup(mostCommonSpelling(spellings.getValue(key)), genreTracks.toImmutableList())
    }
}

/**
 * One summary per genre. The artwork is the cover of the genre's most played track (play count x
 * duration, same ranking as Most Played) -- or, when nothing in the genre has been played yet, the
 * cover of a track picked by a fixed order of the genre name and the track id, so the choice stays
 * put when the library is rescanned or other tracks come and go.
 */
fun buildGenreSummaries(
    tracks: List<AudioTrack>,
    playStats: Map<Long, PlayStat>,
): List<GenreSummary> = groupGenres(tracks).toSummaries(playStats)

fun List<GenreGroup>.toSummaries(playStats: Map<Long, PlayStat>): List<GenreSummary> =
    map { group ->
        GenreSummary(
            name = group.name,
            trackCount = group.tracks.size,
            artworkUri = coverOf(group, playStats),
            latestDateAddedMs = group.tracks.maxOf { it.dateAddedMs },
        )
    }.sortedByName { it.name }

private fun coverOf(
    group: GenreGroup,
    playStats: Map<Long, PlayStat>,
): Uri? {
    val withArtwork = group.tracks.filter { it.artworkUri != null }
    val mostPlayed =
        withArtwork
            .filter { (playStats[it.id]?.playCount ?: 0) > 0 }
            .maxByOrNull { playStats.getValue(it.id).playCount.toLong() * it.durationMs }
    val seed = genreKey(group.name).hashCode().toLong()
    return (mostPlayed ?: withArtwork.minByOrNull { pickOrder(seed, it.id) })?.artworkUri
}

// A fixed scramble of the track id, so the lowest one is an arbitrary but stable choice.
private fun pickOrder(
    seed: Long,
    trackId: Long,
): Long = (trackId xor seed) * COVER_ORDER_MULTIPLIER
