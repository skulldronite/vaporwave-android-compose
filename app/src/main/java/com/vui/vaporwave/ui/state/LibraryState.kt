package com.vui.vaporwave.ui.state

import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.ArtistSummary
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.GenreSummary
import com.vui.vaporwave.model.PlayStat
import com.vui.vaporwave.model.buildAlbumSummaries
import com.vui.vaporwave.model.buildArtistSummaries
import com.vui.vaporwave.model.buildGenreSummaries
import com.vui.vaporwave.model.filterTracks
import com.vui.vaporwave.model.rankPlayHistory
import com.vui.vaporwave.model.selectRecentlyAdded
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

/** The scanned library and every list derived from it. */
class LibraryState(
    scope: CoroutineScope,
    debouncedSearchQuery: Flow<String>,
    favouriteTrackIds: StateFlow<Set<Long>>,
    playStats: StateFlow<Map<Long, PlayStat>>
) {
    private val _allTracks = MutableStateFlow<List<AudioTrack>>(emptyList())

    val allTracks: StateFlow<List<AudioTrack>> = _allTracks.asStateFlow()

    val filteredTracks: StateFlow<List<AudioTrack>> = combine(_allTracks, debouncedSearchQuery, ::filterTracks)
        .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val favouriteTracks: StateFlow<List<AudioTrack>> = combine(_allTracks, favouriteTrackIds) { tracks, ids ->
        tracks.filter { ids.contains(it.id) }
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val albums: StateFlow<List<AlbumSummary>> = _allTracks.map(::buildAlbumSummaries)
        .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val artists: StateFlow<List<ArtistSummary>> = _allTracks.map(::buildArtistSummaries)
        .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    // Genres, each with the cover of its most played track (see buildGenreSummaries).
    val genres: StateFlow<List<GenreSummary>> = combine(_allTracks, playStats) { tracks, stats ->
        buildGenreSummaries(tracks, stats)
    }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val recentlyAddedTracks: StateFlow<List<AudioTrack>> = _allTracks.map(::selectRecentlyAdded)
        .flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    // mostPlayedTracks/recentlyPlayedTracks computed together as one Dispatchers.Default
    // dispatch instead of two independent ones -- both are just different sort orders over the
    // exact same filter/lookup work against tracks+playStats, so running them as two separate
    // combine(...).flowOn(Default) chains did that filtering work twice concurrently. That
    // redundancy matters most right at cold start, when it's competing with the initial
    // MediaStore scan and the album/artist grouping passes for the same thread pool.
    private val playHistoryLists: StateFlow<Pair<List<AudioTrack>, List<AudioTrack>>> =
        combine(_allTracks, playStats, ::rankPlayHistory)
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Lazily, emptyList<AudioTrack>() to emptyList())

    val mostPlayedTracks: StateFlow<List<AudioTrack>> = playHistoryLists
        .map { it.first }
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    val recentlyPlayedTracks: StateFlow<List<AudioTrack>> = playHistoryLists
        .map { it.second }
        .stateIn(scope, SharingStarted.Lazily, emptyList())

    // Kept in lockstep with every _allTracks.value write (see setAllTracks) so
    // onMediaItemTransition can resolve the playing track by stable numeric id in O(1)
    // instead of linear-scanning and string-comparing content URIs.
    var trackById: Map<Long, AudioTrack> = emptyMap()

    // Files opened via openAndPlayUri (SAF picker / "Open with") deliberately never go into
    // _allTracks -- unlike the scanned MediaStore library, they're not something the user chose
    // to add to their library, just a file they opened once, and mixing them in polluted the
    // Tracks/Albums/Artists tabs with one-off external files. This is the fallback
    // onMediaItemTransition needs so those files are still resolvable by id once playing (a
    // "Recently Opened Audio" re-open, or a skip landing back on one), same as trackById above
    // does for the real library.
    val externalTrackById = mutableMapOf<Long, AudioTrack>()

    fun setAllTracks(tracks: List<AudioTrack>) {
        _allTracks.value = tracks
        trackById = tracks.associateBy { it.id }
    }
}
