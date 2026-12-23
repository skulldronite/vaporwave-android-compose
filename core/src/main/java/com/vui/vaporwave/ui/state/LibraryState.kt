package com.vui.vaporwave.ui.state

import androidx.compose.runtime.Stable
import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.ArtistSummary
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.GenreGroup
import com.vui.vaporwave.model.GenreSummary
import com.vui.vaporwave.model.PlayStat
import com.vui.vaporwave.model.SearchOutcome
import com.vui.vaporwave.model.buildAlbumSummaries
import com.vui.vaporwave.model.buildArtistSummaries
import com.vui.vaporwave.model.filterTracks
import com.vui.vaporwave.model.groupGenres
import com.vui.vaporwave.model.rankPlayHistory
import com.vui.vaporwave.model.selectRecentlyAdded
import com.vui.vaporwave.model.toSummaries
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList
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
@Stable
class LibraryState(
    scope: CoroutineScope,
    debouncedSearchQuery: Flow<String>,
    favouriteTrackIds: StateFlow<Set<Long>>,
    playStats: StateFlow<Map<Long, PlayStat>>,
) {
    private val _allTracks = MutableStateFlow<List<AudioTrack>>(emptyList())

    val allTracks: StateFlow<List<AudioTrack>> = _allTracks.asStateFlow()

    /** The matches for the debounced query, tagged with that query so a screen can tell when they are current. */
    val searchOutcome: StateFlow<SearchOutcome> =
        combine(_allTracks, debouncedSearchQuery) { tracks, query ->
            SearchOutcome(query, filterTracks(tracks, query).toImmutableList())
        }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, SearchOutcome("", persistentListOf()))

    val filteredTracks: StateFlow<List<AudioTrack>> =
        searchOutcome
            .map { it.tracks }
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    val favouriteTracks: StateFlow<List<AudioTrack>> =
        combine(_allTracks, favouriteTrackIds) { tracks, ids ->
            tracks.filter { ids.contains(it.id) }
        }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val albums: StateFlow<List<AlbumSummary>> =
        _allTracks
            .map(::buildAlbumSummaries)
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    val artists: StateFlow<List<ArtistSummary>> =
        _allTracks
            .map(::buildArtistSummaries)
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    // Genres, each with the cover of its most played track. The grouping follows the library only;
    // a play count changing re-picks the covers without grouping every track again.
    private val genreGroups: StateFlow<List<GenreGroup>> =
        _allTracks
            .map(::groupGenres)
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    val genres: StateFlow<List<GenreSummary>> =
        combine(genreGroups, playStats) { groups, stats ->
            groups.toSummaries(stats)
        }.flowOn(Dispatchers.Default).stateIn(scope, SharingStarted.Lazily, emptyList())

    val recentlyAddedTracks: StateFlow<List<AudioTrack>> =
        _allTracks
            .map(::selectRecentlyAdded)
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    // Most and recently played are two sort orders over the same filter and lookup work, so they
    // are computed together in one pass on Dispatchers.Default (it matters most at cold start,
    // when the MediaStore scan and the album and artist grouping want the same threads).
    private val playHistoryLists: StateFlow<Pair<List<AudioTrack>, List<AudioTrack>>> =
        combine(_allTracks, playStats, ::rankPlayHistory)
            .flowOn(Dispatchers.Default)
            .stateIn(scope, SharingStarted.Lazily, emptyList<AudioTrack>() to emptyList())

    val mostPlayedTracks: StateFlow<List<AudioTrack>> =
        playHistoryLists
            .map { it.first }
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    val recentlyPlayedTracks: StateFlow<List<AudioTrack>> =
        playHistoryLists
            .map { it.second }
            .stateIn(scope, SharingStarted.Lazily, emptyList())

    // The first track of each of the three lists above, for the Playlists tab's tiles: they only show
    // that one track, so they should not recompose with every change somewhere in a 200-track list.
    val latestAddedTrack: StateFlow<AudioTrack?> =
        recentlyAddedTracks
            .map { it.firstOrNull() }
            .stateIn(scope, SharingStarted.Lazily, null)

    val topPlayedTrack: StateFlow<AudioTrack?> =
        mostPlayedTracks
            .map { it.firstOrNull() }
            .stateIn(scope, SharingStarted.Lazily, null)

    val lastPlayedTrack: StateFlow<AudioTrack?> =
        recentlyPlayedTracks
            .map { it.firstOrNull() }
            .stateIn(scope, SharingStarted.Lazily, null)

    // Kept in lockstep with every _allTracks.value write (see setAllTracks) so
    // onMediaItemTransition can resolve the playing track by stable numeric id in O(1)
    // instead of linear-scanning and string-comparing content URIs.
    internal var trackById: Map<Long, AudioTrack> = emptyMap()
        private set

    // Files opened via openAndPlayUri (SAF picker / "Open with") deliberately never go into
    // _allTracks -- unlike the scanned MediaStore library, they're not something the user chose
    // to add to their library, just a file they opened once, and mixing them in polluted the
    // Tracks/Albums/Artists tabs with one-off external files. This is the fallback
    // onMediaItemTransition needs so those files are still resolvable by id once playing (a
    // "Recently Opened Audio" re-open, or a skip landing back on one), same as trackById above
    // does for the real library.
    internal val externalTrackById = mutableMapOf<Long, AudioTrack>()

    private val _isScanning = MutableStateFlow(false)

    /** True while the device library is being scanned, so empty lists can say so instead of "nothing found". */
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    fun setScanning(scanning: Boolean) {
        _isScanning.value = scanning
    }

    fun setAllTracks(tracks: List<AudioTrack>) {
        trackById = tracks.associateBy { it.id }
        _allTracks.value = tracks
    }
}
