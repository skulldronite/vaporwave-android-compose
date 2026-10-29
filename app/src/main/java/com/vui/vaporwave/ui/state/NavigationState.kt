package com.vui.vaporwave.ui.state

import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.AppDestination
import com.vui.vaporwave.ui.LibraryDetail
import com.vui.vaporwave.ui.LibraryTab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.transformLatest
import kotlinx.coroutines.launch

/** Where the user is: destination, library tab, overlays, search and the detail stack. */
class NavigationState(private val scope: CoroutineScope, private val repository: MusicRepository) {
    private val _searchQuery = MutableStateFlow("")

    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    // Every derived flow below runs its filtering/grouping/sorting on Dispatchers.Default rather
    // than scope's main dispatcher -- these are full-library passes, and on a large
    // library doing them on the main thread janks the frame that triggered them.
    // Non-blank queries are debounced (so rapid typing doesn't trigger a full-library scan per
    // keystroke) but the blank case emits immediately, so clearing the search and the initial
    // library load are never held up by the 250ms delay.
    @OptIn(ExperimentalCoroutinesApi::class)
    val debouncedSearchQuery = _searchQuery.transformLatest { query ->
        if (query.isNotEmpty()) {
            delay(250)
        }
        emit(query)
    }

    private val _currentDestination = MutableStateFlow(AppDestination.LIBRARY)

    val currentDestination: StateFlow<AppDestination> = _currentDestination.asStateFlow()

    private val _currentLibraryTab = MutableStateFlow(LibraryTab.TRACKS)

    val currentLibraryTab: StateFlow<LibraryTab> = _currentLibraryTab.asStateFlow()

    // Seeded from disk by loadPersistedState() rather than inline, so constructing the ViewModel
    // (which happens during Activity startup) never blocks on SharedPreferences I/O.
    private val _showSwipeHint = MutableStateFlow(false)

    val showSwipeHint: StateFlow<Boolean> = _showSwipeHint.asStateFlow()

    private val _isNowPlayingExpanded = MutableStateFlow(false)

    val isNowPlayingExpanded: StateFlow<Boolean> = _isNowPlayingExpanded.asStateFlow()

    private val _isSearchOpen = MutableStateFlow(false)

    val isSearchOpen: StateFlow<Boolean> = _isSearchOpen.asStateFlow()

    // Seeded from disk by loadPersistedState(). Most-recent-first; committed (see closeSearch())
    // rather than on every keystroke, so this holds completed searches, not typing noise.
    private val _searchHistory = MutableStateFlow<List<String>>(emptyList())

    val searchHistory: StateFlow<List<String>> = _searchHistory.asStateFlow()

    // Bumped on every openSearch() call, so the search card can key its one-off "pick a random
    // placeholder" logic on this instead of on its own composition lifetime -- AnimatedVisibility
    // can keep the card's composition alive across a close immediately followed by a reopen (the
    // exit transition hasn't finished tearing it down yet), which otherwise meant the placeholder
    // never actually re-rolled and looked stuck on the same line every time.
    private val _searchOpenSequence = MutableStateFlow(0)

    val searchOpenSequence: StateFlow<Int> = _searchOpenSequence.asStateFlow()

    // A real back stack (not just a single nullable value): opening an album from inside an
    // artist's Albums tab pushes on top of that artist entry rather than replacing it, so
    // closing it pops back to the artist -- at whichever tab it was showing -- instead of
    // closing the whole overlay outright.
    private val _libraryDetailStack = MutableStateFlow<List<LibraryDetail>>(emptyList())

    val libraryDetailStack: StateFlow<List<LibraryDetail>> = _libraryDetailStack.asStateFlow()

    private val _trackDetailsTarget = MutableStateFlow<AudioTrack?>(null)

    val trackDetailsTarget: StateFlow<AudioTrack?> = _trackDetailsTarget.asStateFlow()

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun openSearch() {
        _isSearchOpen.value = true
        _searchOpenSequence.value++
    }

    /** Closes the search card and clears the query so the library isn't left filtered behind it. */
    fun closeSearch() {
        commitSearchHistory(_searchQuery.value)
        _isSearchOpen.value = false
        _searchQuery.value = ""
    }

    // Committed on close (not per keystroke) -- most-recent-first, deduped case-insensitively so
    // re-searching something already in the list just bumps it to the top instead of showing
    // twice, capped so this can't grow without bound over the life of an install.
    private fun commitSearchHistory(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return
        val updated = (listOf(trimmed) + _searchHistory.value.filterNot { it.equals(trimmed, ignoreCase = true) })
            .take(20)
        _searchHistory.value = updated
        scope.launch { repository.library.saveSearchHistory(updated) }
    }

    fun removeSearchHistoryEntry(query: String) {
        val updated = _searchHistory.value.filterNot { it == query }
        _searchHistory.value = updated
        scope.launch { repository.library.saveSearchHistory(updated) }
    }

    fun clearSearchHistory() {
        _searchHistory.value = emptyList()
        scope.launch { repository.library.saveSearchHistory(emptyList()) }
    }

    fun openLibraryDetail(detail: LibraryDetail) {
        _libraryDetailStack.value = _libraryDetailStack.value + detail
    }

    /** Replaces the whole detail stack (used to put it back after a page was opened over it). */
    fun setLibraryDetailStack(stack: List<LibraryDetail>) {
        _libraryDetailStack.value = stack
    }

    /** Pops the top of the stack -- closes the overlay outright only once it empties out. */
    fun closeLibraryDetail() {
        _libraryDetailStack.value = _libraryDetailStack.value.dropLast(1)
    }

    /** Updates the tab index recorded on the top-of-stack artist entry, if there is one. */
    fun setDestination(destination: AppDestination) {
        _currentDestination.value = destination
    }

    fun setCurrentLibraryTab(tab: LibraryTab) {
        _currentLibraryTab.value = tab
    }

    fun dismissSwipeHint() {
        if (_showSwipeHint.value) {
            _showSwipeHint.value = false
            scope.launch { repository.theme.setSeenSwipeHint() }
        }
    }

    fun setNowPlayingExpanded(expanded: Boolean) {
        _isNowPlayingExpanded.value = expanded
    }

    fun openTrackDetails(track: AudioTrack) {
        _trackDetailsTarget.value = track
    }

    fun closeTrackDetails() {
        _trackDetailsTarget.value = null
    }

    /** Seeds the swipe hint and search history from disk, off the main thread. */
    suspend fun loadPersisted() {
        _showSwipeHint.value = !repository.theme.hasSeenSwipeHint()
        _searchHistory.value = repository.library.loadSearchHistory()
    }
}
