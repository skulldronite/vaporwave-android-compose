package com.vui.vaporwave.ui.state

import com.vui.vaporwave.model.Playlist
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

// Pure edits of the playlist list, kept apart from UserData so each rule can be tested alone.

/** The playlist called [name] (ignoring case), other than the one with id [exceptId]. */
fun List<Playlist>.named(
    name: String,
    exceptId: Long? = null,
): Playlist? =
    firstOrNull {
        it.id != exceptId &&
            it.name.equals(name.trim(), ignoreCase = true)
    }

/** A positive unused id, including when persisted data already contains [Long.MAX_VALUE]. */
internal fun List<Playlist>.nextId(): Long {
    val maximum = maxOfOrNull { it.id } ?: 0L
    if (maximum in 0 until Long.MAX_VALUE) return maximum + 1L
    val used = mapTo(HashSet()) { it.id }
    return generateSequence(1L) { it + 1L }.first { it !in used }
}

internal fun List<Playlist>.withNewPlaylist(
    name: String,
    firstTrackId: Long,
): List<Playlist> = this + Playlist(id = nextId(), name = name, trackIds = persistentListOf(firstTrackId))

internal fun List<Playlist>.withTrackAdded(
    playlistId: Long,
    trackId: Long,
): List<Playlist> =
    map { playlist ->
        if (playlist.id == playlistId && trackId !in playlist.trackIds) {
            playlist.copy(trackIds = (playlist.trackIds + trackId).toImmutableList())
        } else {
            playlist
        }
    }

/** Drops [trackId] from the playlist; its chosen artwork track goes with it, since it is no longer in the list. */
internal fun List<Playlist>.withTrackRemoved(
    playlistId: Long,
    trackId: Long,
): List<Playlist> =
    map { playlist ->
        if (playlist.id == playlistId) {
            playlist.copy(
                trackIds = playlist.trackIds.filter { it != trackId }.toImmutableList(),
                artworkTrackId = playlist.artworkTrackId?.takeIf { it != trackId },
            )
        } else {
            playlist
        }
    }

internal fun List<Playlist>.withArtwork(
    playlistId: Long,
    trackId: Long,
): List<Playlist> =
    map { playlist ->
        if (playlist.id == playlistId) playlist.copy(artworkTrackId = trackId) else playlist
    }

/** Renames the playlist, unless [name] is blank or another playlist already has it. */
internal fun List<Playlist>.withRename(
    playlistId: Long,
    name: String,
): List<Playlist> {
    val trimmed = name.trim()
    if (trimmed.isEmpty() || named(trimmed, exceptId = playlistId) != null) return this
    return map { playlist -> if (playlist.id == playlistId) playlist.copy(name = trimmed) else playlist }
}

internal fun List<Playlist>.without(playlistId: Long): List<Playlist> = filter { it.id != playlistId }
