package com.vui.vaporwave.ui.playback

import android.net.Uri
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** The lyrics for whatever is playing, and the folder grant used to find sibling .lrc files. */
class LyricsState(
    private val scope: CoroutineScope,
    private val repository: MusicRepository,
    private val currentTrack: StateFlow<AudioTrack?>
) {
    // Null means "no synced lyrics for the current track" (no .lrc found, unreadable, or empty
    // once parsed) -- re-resolved by the currentTrack collector below every time the playing
    // track's id actually changes.
    private val _lyrics = MutableStateFlow<LyricsResult?>(null)
    val lyrics: StateFlow<LyricsResult?> = _lyrics.asStateFlow()

    // Null until the user grants a folder via Settings' "Lyrics Folder Access" -- see
    // LyricsRepository.fetchLyrics's SAF fallback for why this exists at all.
    private val _lyricsTreeUri = MutableStateFlow<Uri?>(null)
    val lyricsTreeUri: StateFlow<Uri?> = _lyricsTreeUri.asStateFlow()

    init {
        observeCurrentTrack()
    }

    // Re-resolves lyrics only when the playing track's id actually changes (not on every
    // currentTrack update -- e.g. restoreLastPlayedTrackIfNeeded/richer-metadata swaps can set
    // the same track object again). collectLatest cancels any in-flight lookup for a track the
    // user has already skipped past, so a slow lrc read never lands after the track has moved on.
    private fun observeCurrentTrack() {
        scope.launch {
            currentTrack
                .map { it?.id }
                .distinctUntilChanged()
                .collectLatest {
                    _lyrics.value = null
                    val track = currentTrack.value
                    _lyrics.value = if (track != null) repository.lyrics.fetchLyrics(track) else null
                }
        }
    }

    suspend fun loadPersisted() {
        _lyricsTreeUri.value = repository.lyrics.loadLyricsTreeUri()
    }

    /**
     * Called once the SAF folder picker (AppLaunchers) returns a tree Uri and has already taken the
     * persistable permission grant on it (that call needs the Activity, so it can't happen here).
     * Re-resolves lyrics for whatever's currently playing immediately after, so a track that just
     * failed to find its .lrc via the other fallbacks gets a fresh chance without waiting for the
     * user to skip to another track first.
     */
    fun setLyricsTreeUri(uri: Uri) {
        _lyricsTreeUri.value = uri
        scope.launch {
            repository.lyrics.saveLyricsTreeUri(uri)
            val track = currentTrack.value
            if (track != null) {
                _lyrics.value = repository.lyrics.fetchLyrics(track)
            }
        }
    }
}
