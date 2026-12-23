package com.vui.vaporwave.ui.playback

import android.net.Uri
import androidx.compose.runtime.Stable
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.ui.state.SerialWriter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The lyrics for whatever is playing, and the folder grant used to find sibling .lrc files. */
@Stable
class LyricsState(
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val currentTrack: StateFlow<AudioTrack?>,
) {
    // Null means "no lyrics for the current track" (no .lrc found, unreadable, empty once parsed,
    // and nothing embedded) -- re-resolved by the collector below whenever the playing track's id
    // changes or a new lyrics folder is granted.
    private val _lyrics = MutableStateFlow<LyricsResult?>(null)
    val lyrics: StateFlow<LyricsResult?> = _lyrics.asStateFlow()

    // Null until the user grants a folder via Settings' "Lyrics Folder Access" -- see
    // LyricsRepository.fetchLyrics's SAF fallback for why this exists at all.
    private val _lyricsTreeUri = MutableStateFlow<Uri?>(null)
    val lyricsTreeUri: StateFlow<Uri?> = _lyricsTreeUri.asStateFlow()

    // Bumped when a folder grant should make the current track's lookup run again.
    private val refreshRequests = MutableStateFlow(0L)
    private val writer = SerialWriter(scope)
    private var folderChanged = false

    init {
        observeCurrentTrack()
    }

    // Re-resolves lyrics only when the playing track's id actually changes (not on every
    // currentTrack update -- e.g. restoreLastPlayedTrackIfNeeded/richer-metadata swaps can set
    // the same track object again), or on a refresh request. Both go through the one collectLatest,
    // which cancels any in-flight lookup the moment a newer one starts, so a slow lookup for a track
    // the user has already skipped past can never land after the track has moved on.
    private fun observeCurrentTrack() {
        scope.launch {
            var shownTrackId: Long? = null
            combine(currentTrack.map { it?.id }.distinctUntilChanged(), refreshRequests) { id, _ -> id }
                .collectLatest { id ->
                    if (id != shownTrackId) _lyrics.value = null
                    shownTrackId = id
                    val track = currentTrack.value
                    _lyrics.value = if (track != null) repository.lyrics.fetchLyrics(track) else null
                }
        }
    }

    suspend fun loadPersisted() {
        val stored = repository.lyrics.loadLyricsTreeUri()
        if (!folderChanged) _lyricsTreeUri.value = stored
    }

    /** Re-resolves the current track after its tags or sibling lyrics may have changed. */
    fun refresh() {
        refreshRequests.value++
    }

    /** Stores a granted lyrics folder in selection order, then refreshes the current lookup. */
    fun setLyricsTreeUri(uri: Uri) {
        folderChanged = true
        _lyricsTreeUri.value = uri
        writer.write {
            repository.lyrics.saveLyricsTreeUri(uri)
            refresh()
        }
    }
}
