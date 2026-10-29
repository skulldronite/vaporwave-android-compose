package com.vui.vaporwave.ui

import android.app.Application
import android.content.ComponentName
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.vui.vaporwave.VaporwaveApplication
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.TrackDeleteResult
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.service.VaporwavePlaybackService
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.ThemeSettings
import com.vui.vaporwave.ui.state.UserData
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.abs

// A track only counts toward play stats (Most Played, Recently Played) once it's been the
// active media item for this long -- otherwise quickly skipping through a queue inflates play
// counts for tracks the user never actually listened to.
private const val PLAY_CREDIT_DELAY_MS = 20_000L

class MusicViewModel(application: Application) : AndroidViewModel(application) {
    private val repository = MusicRepository(application)

    val theme = ThemeSettings(viewModelScope, repository)
    val navigation = NavigationState(viewModelScope, repository)
    val userData = UserData(viewModelScope, repository)
    val library = LibraryState(
        viewModelScope,
        navigation.debouncedSearchQuery,
        userData.favouriteTrackIds,
        userData.playStats
    )
    val metadata = MetadataEditing(application, viewModelScope, repository) { loadTracks(force = true) }

    private var controllerFuture: ListenableFuture<MediaController>? = null

    private var mediaController: MediaController? = null

    private val _currentTrack = MutableStateFlow<AudioTrack?>(null)

    val currentTrack: StateFlow<AudioTrack?> = _currentTrack.asStateFlow()

    // Null means "no synced lyrics for the current track" (no .lrc found, unreadable, or empty
    // once parsed) -- re-resolved by the currentTrack collector below every time the playing
    // track's id actually changes.
    private val _lyrics = MutableStateFlow<LyricsResult?>(null)

    val lyrics: StateFlow<LyricsResult?> = _lyrics.asStateFlow()

    // Null until the user grants a folder via Settings' "Lyrics Folder Access" -- see
    // MusicRepository.fetchLyrics's SAF fallback for why this exists at all.
    private val _lyricsTreeUri = MutableStateFlow<Uri?>(null)

    val lyricsTreeUri: StateFlow<Uri?> = _lyricsTreeUri.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)

    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _playbackPosition = MutableStateFlow(0L)

    val playbackPosition: StateFlow<Long> = _playbackPosition.asStateFlow()

    private val _duration = MutableStateFlow(0L)

    val duration: StateFlow<Long> = _duration.asStateFlow()

    private val _playbackSpeed = MutableStateFlow(1.0f)

    val playbackSpeed: StateFlow<Float> = _playbackSpeed.asStateFlow()

    private val _playbackPitch = MutableStateFlow(1.0f)

    val playbackPitch: StateFlow<Float> = _playbackPitch.asStateFlow()

    private val _isSlowedAndReverb = MutableStateFlow(false)

    val isSlowedAndReverb: StateFlow<Boolean> = _isSlowedAndReverb.asStateFlow()

    // The real android.media.audiofx.Equalizer lives in VaporwavePlaybackService (it has to --
    // see that file's comment), so these two just mirror the last enabled/gain state requested
    // and are sent across to the service via a custom session command in setEqualizer().
    private val _isEqEnabled = MutableStateFlow(false)

    val isEqEnabled: StateFlow<Boolean> = _isEqEnabled.asStateFlow()

    // Empty until either a saved value loads or the UI (which is the only side that knows the
    // device's real band count) sets an initial flat curve.
    private val _eqBandGains = MutableStateFlow<List<Float>>(emptyList())

    val eqBandGains: StateFlow<List<Float>> = _eqBandGains.asStateFlow()

    private val _repeatMode = MutableStateFlow(Player.REPEAT_MODE_OFF)

    val repeatMode: StateFlow<Int> = _repeatMode.asStateFlow()

    // The playback queue in the order it will play (shuffled order while shuffle is on), rebuilt
    // from the player's own timeline whenever that, the shuffle mode or the current item changes.
    private val _queue = MutableStateFlow<List<QueueEntry>>(emptyList())

    private var nextQueueUid = 1L

    val queue: StateFlow<List<QueueEntry>> = _queue.asStateFlow()

    private val _isShuffleEnabled = MutableStateFlow(false)

    val isShuffleEnabled: StateFlow<Boolean> = _isShuffleEnabled.asStateFlow()

    private var progressJob: Job? = null

    // Guards recordPlay: a play only counts once a track has been the active media item for at
    // least PLAY_CREDIT_DELAY_MS, so skipping through tracks quickly doesn't inflate Most Played.
    // Cancelled and restarted on every transition; a track that's skipped away from before the
    // delay elapses never gets credited at all.
    private var pendingPlayCreditJob: Job? = null

    private var loadJob: Job? = null

    private var hasLoadedTracks = false

    private var currentPlaylist: List<AudioTrack> = emptyList()

    init {
        connectToService()
        loadTracks()
        loadPersistedState()
        observeLyricsForCurrentTrack()
    }

    // Re-resolves lyrics only when the playing track's id actually changes (not on every
    // _currentTrack update -- e.g. restoreLastPlayedTrackIfNeeded/richer-metadata swaps can set
    // the same track object again). collectLatest cancels any in-flight lookup for a track the
    // user has already skipped past, so a slow lrc read never lands after the track has moved on.
    private fun observeLyricsForCurrentTrack() {
        viewModelScope.launch {
            currentTrack
                .map { it?.id }
                .distinctUntilChanged()
                .collectLatest {
                    _lyrics.value = null
                    val track = _currentTrack.value
                    _lyrics.value = if (track != null) repository.lyrics.fetchLyrics(track) else null
                }
        }
    }

    /** Seeds the persisted state from disk, off the main thread. */
    private fun loadPersistedState() {
        viewModelScope.launch {
            userData.loadPersisted()
            navigation.loadPersisted()
            theme.loadPersisted()
            _isEqEnabled.value = repository.playback.loadEqEnabled()
            repository.playback.loadEqBandGains()?.let { _eqBandGains.value = it }
            sendEqualizerStateToService()
            _lyricsTreeUri.value = repository.lyrics.loadLyricsTreeUri()
            // Play stats and the scanned library (loadTracks, running concurrently) can finish in
            // either order -- try the restore from whichever lands second.
            restoreLastPlayedTrackIfNeeded()
        }
    }

    /**
     * Falls back to the most recently played track when nothing is actually playing on launch
     * (restoreCurrentTrackFromPlayer found no live media item) -- the mini player should show
     * the last song played, not stay blank, and definitely not an arbitrary "first in the
     * library" pick. A no-op once _currentTrack is set from anywhere else (the live session, or
     * an earlier call to this same function), and while play stats or the library scan -- both
     * loaded concurrently with this, in no guaranteed order -- haven't finished yet.
     */
    private fun restoreLastPlayedTrackIfNeeded() {
        if (_currentTrack.value != null) return
        val lastPlayedId = userData.playStats.value.values.maxByOrNull { it.lastPlayedAt }?.trackId ?: return
        val track = library.trackById[lastPlayedId] ?: library.externalTrackById[lastPlayedId] ?: return
        _currentTrack.value = track
    }

    private fun connectToService() {
        val context = getApplication<Application>()
        val sessionToken = SessionToken(context, ComponentName(context, VaporwavePlaybackService::class.java))
        val future = MediaController.Builder(context, sessionToken).buildAsync()
        controllerFuture = future

        future.addListener({
            try {
                val controller = future.get()
                mediaController = controller
                setupPlayerListener(controller)
                restorePlaybackPreferences(controller)
                // The service's own in-memory equalizer state resets to defaults whenever its
                // process is (re)created, independent of loadPersistedState()'s own timing --
                // reapplying here covers a fresh/restarted service reconnecting after the
                // persisted state was already loaded.
                sendEqualizerStateToService()
            } catch (e: Exception) {
                e.printStackTrace()
            }
        }, MoreExecutors.directExecutor())
    }

    /**
     * Re-applies the speed/pitch, shuffle and repeat settings saved the last time they were
     * changed. Compared against what the player is already doing first, so reconnecting to a
     * service that's still running (and already has them) changes nothing.
     */
    private fun restorePlaybackPreferences(controller: Player) {
        val (speed, pitch) = repository.playback.loadPlaybackSpeedPitch()
        if (!controller.playbackParameters.speed.approxEquals(speed) || !controller.playbackParameters.pitch.approxEquals(pitch)) {
            setSpeedAndPitch(speed, pitch)
        }
        val shuffle = repository.playback.loadShuffleEnabled()
        if (controller.shuffleModeEnabled != shuffle) {
            controller.shuffleModeEnabled = shuffle
            _isShuffleEnabled.value = shuffle
        }
        val repeat = repository.playback.loadRepeatMode()
        if (controller.repeatMode != repeat) {
            controller.repeatMode = repeat
            _repeatMode.value = repeat
        }
    }

    private fun setupPlayerListener(player: Player) {
        _isPlaying.value = player.isPlaying
        _playbackSpeed.value = player.playbackParameters.speed
        _playbackPitch.value = player.playbackParameters.pitch
        _repeatMode.value = player.repeatMode
        _isShuffleEnabled.value = player.shuffleModeEnabled
        _duration.value = player.duration.coerceAtLeast(0L)
        _playbackPosition.value = player.currentPosition.coerceAtLeast(0L)
        // Restores whatever the session is already playing when this (re)connects to it -- e.g.
        // playback kept running in the background after the app was closed, then reopened.
        // Without this, nothing resolves _currentTrack until the next real
        // onMediaItemTransition fires (there isn't one here -- nothing is transitioning, it's
        // already mid-playback), so Now Playing/the mini player either stayed blank or got
        // overwritten by applyLoadedTracks' own "first scanned track" default once the library
        // scan finished, instead of showing the track actually playing.
        restoreCurrentTrackFromPlayer(player)
        refreshQueue(player)

        player.addListener(object : Player.Listener {
            override fun onTimelineChanged(timeline: androidx.media3.common.Timeline, reason: Int) {
                refreshQueue(player)
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _isPlaying.value = isPlaying
                if (isPlaying) {
                    startProgressTracker()
                } else {
                    stopProgressTracker()
                }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    _duration.value = player.duration.coerceAtLeast(0L)
                    _playbackPosition.value = player.currentPosition.coerceAtLeast(0L)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                val trackId = mediaItem?.mediaId?.toLongOrNull()
                val track = trackId?.let { library.trackById[it] ?: library.externalTrackById[it] }
                _currentTrack.value = track
                refreshQueue(player)
                _duration.value = player.duration.coerceAtLeast(0L)
                pendingPlayCreditJob?.cancel()
                pendingPlayCreditJob = track?.let {
                    viewModelScope.launch {
                        delay(PLAY_CREDIT_DELAY_MS)
                        userData.recordPlay(it.id)
                    }
                }
            }

            override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
                _playbackSpeed.value = playbackParameters.speed
                _playbackPitch.value = playbackParameters.pitch
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                _repeatMode.value = repeatMode
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _isShuffleEnabled.value = shuffleModeEnabled
                refreshQueue(player)
            }
        })

        if (player.isPlaying) {
            startProgressTracker()
        }
    }

    /**
     * Resolves _currentTrack from whatever the session is already sitting on, same id lookup
     * onMediaItemTransition uses -- but with a fallback: library.trackById/library.externalTrackById may still be
     * empty at connect time (the library scan runs concurrently in loadTracks() and can finish
     * either before or after this), so build a placeholder directly from the media item's own
     * embedded metadata (set when it was originally queued) rather than showing nothing. Once the
     * scan does finish, applyLoadedTracks below upgrades this placeholder to the real AudioTrack.
     */
    private fun restoreCurrentTrackFromPlayer(player: Player) {
        val mediaItem = player.currentMediaItem ?: return
        _currentTrack.value = trackForMediaItem(mediaItem, player.duration.coerceAtLeast(0L)) ?: return
    }

    /**
     * The library track for a media item, or -- when it isn't in the library (yet) -- a placeholder
     * built from the item's own embedded metadata.
     */
    private fun trackForMediaItem(mediaItem: MediaItem, durationMs: Long): AudioTrack? {
        val trackId = mediaItem.mediaId.toLongOrNull() ?: return null
        val known = library.trackById[trackId] ?: library.externalTrackById[trackId]
        if (known != null) return known
        val metadata = mediaItem.mediaMetadata
        return AudioTrack(
            id = trackId,
            title = metadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown",
            artist = metadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            album = metadata.albumTitle?.toString().orEmpty(),
            durationMs = durationMs,
            contentUri = mediaItem.localConfiguration?.uri,
            artworkUri = metadata.artworkUri,
            mimeType = "audio/*"
        )
    }

    private fun refreshQueue(player: Player) {
        val timeline = player.currentTimeline
        if (timeline.isEmpty) {
            _queue.value = emptyList()
            return
        }
        val shuffle = player.shuffleModeEnabled
        val currentIndex = player.currentMediaItemIndex
        val entries = ArrayList<QueueEntry>(timeline.windowCount)
        var index = timeline.getFirstWindowIndex(shuffle)
        while (index != C.INDEX_UNSET) {
            val mediaItem = player.getMediaItemAt(index)
            val track = trackForMediaItem(mediaItem, 0L)
            if (track != null) {
                entries.add(
                    QueueEntry(
                        key = mediaItem.mediaMetadata.extras
                            ?.getLong(VaporwavePlaybackService.EXTRA_QUEUE_UID, 0L)?.takeIf { it != 0L }
                            ?: -(index + 1L),
                        mediaItemIndex = index,
                        track = track,
                        isCurrent = index == currentIndex,
                        isUserQueued = mediaItem.mediaMetadata.extras
                            ?.getBoolean(VaporwavePlaybackService.EXTRA_USER_QUEUED) == true
                    )
                )
            }
            index = timeline.getNextWindowIndex(index, Player.REPEAT_MODE_OFF, shuffle)
        }
        _queue.value = entries
    }

    /** Jumps playback to the queue entry at play-order position [position]. */
    fun playQueueEntry(position: Int) {
        val controller = mediaController ?: return
        val entry = _queue.value.getOrNull(position) ?: return
        controller.seekToDefaultPosition(entry.mediaItemIndex)
        controller.play()
    }

    /** Moves a queue entry between play-order positions (the service reorders the real queue). */
    fun moveQueueItem(from: Int, to: Int) {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putInt(VaporwavePlaybackService.EXTRA_QUEUE_FROM, from)
            putInt(VaporwavePlaybackService.EXTRA_QUEUE_TO, to)
        }
        controller.sendCustomCommand(SessionCommand(VaporwavePlaybackService.COMMAND_QUEUE_MOVE, Bundle.EMPTY), args)
    }

    /** "Add to Queue": plays after the current song, behind anything already added this way. */
    fun addToQueue(track: AudioTrack) {
        val controller = mediaController ?: return
        val uri = track.contentUri ?: return
        val args = Bundle().apply {
            putString(VaporwavePlaybackService.EXTRA_QUEUE_MEDIA_ID, track.id.toString())
            putString(VaporwavePlaybackService.EXTRA_QUEUE_URI, uri.toString())
            putString(VaporwavePlaybackService.EXTRA_QUEUE_TITLE, track.title)
            putString(VaporwavePlaybackService.EXTRA_QUEUE_ARTIST, track.artist)
            putString(VaporwavePlaybackService.EXTRA_QUEUE_ALBUM, track.album)
            putString(VaporwavePlaybackService.EXTRA_QUEUE_ARTWORK, track.artworkUri?.toString())
        }
        val addCommand = SessionCommand(VaporwavePlaybackService.COMMAND_QUEUE_ADD, Bundle.EMPTY)
        if (controller.mediaItemCount > 0) {
            controller.sendCustomCommand(addCommand, args)
            return
        }
        // Nothing loaded yet (cold launch): load the library first so there's a current song to
        // follow, and only send the add once that load has actually landed -- sent straight after,
        // the two raced and the song could be slotted in before the queue it belongs to existed.
        viewModelScope.launch {
            ensureQueueLoaded()
            withTimeoutOrNull(3_000L) {
                while (controller.mediaItemCount == 0) delay(20)
            }
            controller.sendCustomCommand(addCommand, args)
        }
    }

    private fun startProgressTracker() {
        progressJob?.cancel()
        progressJob = viewModelScope.launch {
            while (isActive) {
                mediaController?.let { controller ->
                    _playbackPosition.value = controller.currentPosition.coerceAtLeast(0L)
                    if (controller.duration > 0) {
                        _duration.value = controller.duration
                    }
                }
                delay(250)
            }
        }
    }

    private fun stopProgressTracker() {
        progressJob?.cancel()
        progressJob = null
        mediaController?.let {
            _playbackPosition.value = it.currentPosition.coerceAtLeast(0L)
        }
    }

    /**
     * Scans the device library. The Activity requests permissions on every start and calls this
     * from the result callback on top of the call in init, so without the guards below every
     * launch runs the whole MediaStore scan twice and discards one result.
     *
     * [force] is for the explicit "rescan library" action, which must always re-read the disk.
     */
    fun loadTracks(force: Boolean = false) {
        if (loadJob?.isActive == true) return
        if (hasLoadedTracks && !force) return
        loadJob = viewModelScope.launch {
            val localTracks = repository.scanner.scanLocalTracks()
            applyLoadedTracks(localTracks)
            // Only counts as loaded if it actually returned something: on a first-ever launch the
            // init scan runs before the permission is granted and legitimately comes back empty,
            // and that must not suppress the rescan the permission callback then triggers.
            hasLoadedTracks = localTracks.isNotEmpty()
        }
    }

    private fun applyLoadedTracks(tracks: List<AudioTrack>) {
        library.setAllTracks(tracks)
        val existing = _currentTrack.value
        if (existing == null) {
            // Not "default to tracks.first()" (an arbitrary track the user never picked) --
            // falls back to the last track actually played, if any, once play stats (loaded
            // concurrently, in no guaranteed order relative to this scan) are available too.
            restoreLastPlayedTrackIfNeeded()
        } else {
            // Upgrades a placeholder built from the session's own bare metadata (see
            // restoreCurrentTrackFromPlayer -- the scan may not have finished yet when the
            // MediaController connected) to the real, richer AudioTrack now that library.trackById is
            // actually populated. A no-op once it's already that same object.
            library.trackById[existing.id]?.let { richer ->
                if (richer !== existing) _currentTrack.value = richer
            }
        }
    }

    /**
     * Suspends until the MediaController has finished connecting (or failed to).
     */
    private suspend fun awaitMediaController(): MediaController? {
        mediaController?.let { return it }
        val future = controllerFuture ?: return null
        return suspendCancellableCoroutine { cont ->
            future.addListener({
                val controller = try {
                    future.get()
                } catch (e: Exception) {
                    null
                }
                cont.resume(controller) { _, _, _ -> }
            }, MoreExecutors.directExecutor())
        }
    }

    fun playTrack(track: AudioTrack, playlist: List<AudioTrack> = library.allTracks.value) {
        loadQueue(track, playlist, play = true)
    }

    /**
     * Cold launch leaves the player with nothing loaded (the mini player only *shows* the last
     * track), so the queue would be blank. Loads the library with that track selected -- paused, not
     * playing -- so there's a real queue to show, add to and reorder.
     */
    fun ensureQueueLoaded() {
        val controller = mediaController ?: return
        if (controller.mediaItemCount > 0) return
        val track = _currentTrack.value ?: return
        val library = library.allTracks.value
        loadQueue(track, if (library.any { it.id == track.id }) library else listOf(track), play = false)
    }

    private fun loadQueue(track: AudioTrack, playlist: List<AudioTrack>, play: Boolean) {
        val controller = mediaController ?: return
        currentPlaylist = playlist
        _currentTrack.value = track

        val startIndex = playlist.indexOfFirst { it.contentUri == track.contentUri }.coerceAtLeast(0)

        // Kicks off artwork resolution for the track that's about to become current before
        // handing anything to the controller, rather than leaving Media3 to discover it needs
        // this bitmap only once it's already building the notification -- see
        // ContentUriBitmapLoader for why that gap matters on slower OEM MediaProvider stacks.
        (getApplication<Application>() as VaporwaveApplication).notificationBitmapLoader.prewarm(track.artworkUri)

        val mediaItems = playlist.map { item ->
            MediaItem.Builder()
                .setMediaId(item.id.toString())
                .setUri(item.contentUri)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(item.title)
                        .setArtist(item.artist)
                        .setAlbumTitle(item.album)
                        .setArtworkUri(item.artworkUri)
                        // A unique id per queue slot, so the queue UI can tell rows apart (and keep
                        // them the same rows) while they're reordered.
                        .setExtras(Bundle().apply { putLong(VaporwavePlaybackService.EXTRA_QUEUE_UID, nextQueueUid++) })
                        .build()
                )
                .build()
        }

        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        if (play) controller.play()
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        android.util.Log.i(
            "VaporwaveDebug",
            "togglePlayPause: isPlaying=${controller.isPlaying} playbackState=${controller.playbackState} " +
                "mediaItemCount=${controller.mediaItemCount} playerError=${controller.playerError}"
        )
        if (controller.isPlaying) {
            controller.pause()
        } else {
            if (controller.mediaItemCount == 0 && _currentTrack.value != null) {
                _currentTrack.value?.let { playTrack(it) }
            } else {
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        val controller = mediaController ?: return
        val clamped = positionMs.coerceIn(0L, _duration.value.coerceAtLeast(0L))
        controller.seekTo(clamped)
        _playbackPosition.value = clamped
    }

    fun seekBy(offsetMs: Long) {
        val controller = mediaController ?: return
        // controller.duration is C.TIME_UNSET (negative) until the player reaches STATE_READY;
        // fall back to the last known duration, or skip the upper clamp entirely if neither is known yet.
        val knownDuration = controller.duration.takeIf { it > 0 } ?: _duration.value.takeIf { it > 0 }
        val rawTarget = controller.currentPosition + offsetMs
        val target = if (knownDuration != null) rawTarget.coerceIn(0L, knownDuration) else rawTarget.coerceAtLeast(0L)
        controller.seekTo(target)
        _playbackPosition.value = target
    }

    fun skipToNext() {
        mediaController?.seekToNextMediaItem()
    }

    fun skipToPrevious() {
        mediaController?.seekToPreviousMediaItem()
    }

    // OFF -> ONE -> ALL -> OFF -- matches the Now Playing repeat icon's own animated sequence
    // (bare "1" -> "1" ringed by arrows -> arrows only -> back to bare "1").
    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        val newMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ONE
            Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_ALL
            else -> Player.REPEAT_MODE_OFF
        }
        controller.repeatMode = newMode
        _repeatMode.value = newMode
        repository.playback.saveRepeatMode(newMode)
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        val newShuffle = !controller.shuffleModeEnabled
        controller.shuffleModeEnabled = newShuffle
        _isShuffleEnabled.value = newShuffle
        repository.playback.saveShuffleEnabled(newShuffle)
    }

    /**
     * Picks a random track from [pool], starts playing it, and turns shuffle mode on
     * (used by the dice/shuffle button on the Tracks tab).
     */
    fun playRandomAndShuffle(pool: List<AudioTrack>) {
        if (pool.isEmpty()) return
        val randomTrack = pool.random()
        playTrack(randomTrack, pool)
        mediaController?.shuffleModeEnabled = true
        repository.playback.saveShuffleEnabled(true)
        _isShuffleEnabled.value = true
    }

    // Debounced (see below) rather than applied inline -- cancel-and-relaunch so only the last
    // of a rapid-fire burst (e.g. repeatedly tapping between FX Studio's presets) actually reaches
    // the engine.
    private var speedAndPitchApplyJob: Job? = null

    /**
     * Sets playback speed and pitch for real-time sound sculpting.
     */
    fun setSpeedAndPitch(speed: Float, pitch: Float) {
        val controller = mediaController ?: return
        val clampedSpeed = speed.coerceIn(0.25f, 2.5f)
        val clampedPitch = pitch.coerceIn(0.5f, 2.0f)
        // Updated immediately (not waiting on the debounce below) so the slider/preset UI reflects
        // the tap right away -- onPlaybackParametersChanged would otherwise re-confirm these same
        // values anyway once the debounced apply actually lands.
        _playbackSpeed.value = clampedSpeed
        _playbackPitch.value = clampedPitch
        _isSlowedAndReverb.value = clampedSpeed.approxEquals(0.85f) && clampedPitch.approxEquals(0.85f)
        repository.playback.savePlaybackSpeedPitch(clampedSpeed, clampedPitch)

        // Non-1.0 pitch forces ExoPlayer's audio sink to engage/reconfigure its time-stretch
        // processor and rebuild the underlying AudioTrack on every call -- rapid repeated taps
        // (FX Studio's presets apply with no debounce of their own) were reconfiguring it faster
        // than it could keep up with, including a real Media3 bug in that processor's own buffer
        // bookkeeping. Kept as short as possible (just enough to collapse a same-frame double-tap,
        // not long enough to make a single deliberate change feel laggy) -- VaporwavePlaybackService's
        // stallWatchdog/onPlayerError now catches and self-heals the underlying engine stall in a
        // couple of seconds regardless if it still fires at this rate, so this doesn't have to be
        // the only thing standing between a fast slider and dead audio anymore.
        android.util.Log.i("VaporwaveDebug", "setSpeedAndPitch: requested speed=$speed pitch=$pitch clampedSpeed=$clampedSpeed clampedPitch=$clampedPitch")
        speedAndPitchApplyJob?.cancel()
        speedAndPitchApplyJob = viewModelScope.launch {
            delay(20)
            android.util.Log.i("VaporwaveDebug", "setSpeedAndPitch: applying speed=$clampedSpeed pitch=$clampedPitch")
            controller.playbackParameters = PlaybackParameters(clampedSpeed, clampedPitch)
        }
    }

    /**
     * Toggles the iconic Vaporwave Slowed + Pitch Mode (0.85x speed, 0.85x pitch).
     */
    fun toggleSlowedAndReverb() {
        if (_isSlowedAndReverb.value) {
            setSpeedAndPitch(1.0f, 1.0f)
            _isSlowedAndReverb.value = false
        } else {
            setSpeedAndPitch(0.85f, 0.85f)
            _isSlowedAndReverb.value = true
        }
    }

    /**
     * Directly resolves and plays any external audio file chosen via SAF file picker or intent.
     */
    fun openAndPlayUri(uri: Uri) {
        viewModelScope.launch {
            val track = repository.resolver.resolveTrackFromUri(uri)
            if (track != null) {
                // Deliberately NOT merged into _allTracks -- see library.externalTrackById's doc above.
                library.externalTrackById[track.id] = track
                userData.recordRecentlyOpenedFile(uri, track.title, track.artworkUri, track.sizeBytes)
                // Wait for the MediaController to finish connecting so a cold-start "open with"
                // launch doesn't silently drop playback if metadata resolution wins the race.
                awaitMediaController()
                playTrack(track, listOf(track))
                navigation.setNowPlayingExpanded(true)
            }
        }
    }

    fun setEqualizer(enabled: Boolean, gains: List<Float>) {
        _isEqEnabled.value = enabled
        _eqBandGains.value = gains
        viewModelScope.launch {
            repository.playback.saveEqEnabled(enabled)
            repository.playback.saveEqBandGains(gains)
        }
        sendEqualizerStateToService()
    }

    private fun sendEqualizerStateToService() {
        val controller = mediaController ?: return
        val args = Bundle().apply {
            putBoolean(VaporwavePlaybackService.EXTRA_EQ_ENABLED, _isEqEnabled.value)
            putFloatArray(VaporwavePlaybackService.EXTRA_EQ_GAINS, _eqBandGains.value.toFloatArray())
        }
        controller.sendCustomCommand(SessionCommand(VaporwavePlaybackService.COMMAND_EQ_APPLY, Bundle.EMPTY), args)
    }

    /**
     * Called once MainActivity's SAF folder picker returns a tree Uri and has already taken the
     * persistable permission grant on it (that call needs the Activity, so it can't happen here).
     * Re-resolves lyrics for whatever's currently playing immediately after, so a track that just
     * failed to find its .lrc via the other fallbacks gets a fresh chance without waiting for the
     * user to skip to another track first.
     */
    fun setLyricsTreeUri(uri: Uri) {
        _lyricsTreeUri.value = uri
        viewModelScope.launch {
            repository.lyrics.saveLyricsTreeUri(uri)
            val track = _currentTrack.value
            if (track != null) {
                _lyrics.value = repository.lyrics.fetchLyrics(track)
            }
        }
    }

    /** On-demand fetch backing Track Details' Genre/Recording Date/Path -- see [MusicRepository.fetchExtendedMetadata]. */
    suspend fun fetchExtendedMetadata(track: AudioTrack): ExtendedTrackMetadata = repository.resolver.fetchExtendedMetadata(track)

    /**
     * Deletes [track]'s file, asking for write access first if it's needed -- see
     * [MusicRepository.deleteTrack]. If [track] was the one currently playing, moves on to the
     * next track (or just leaves playback stopped if it was the only one) and collapses the Now
     * Playing sheet, since it's no longer showing anything that still exists.
     */
    fun deleteTrack(track: AudioTrack) {
        viewModelScope.launch {
            var result = repository.editor.deleteTrack(track)
            if (result is TrackDeleteResult.NeedsPermission) {
                val granted = metadata.awaitIntentSender(result.intentSender)
                result = if (granted) repository.editor.deleteTrack(track) else TrackDeleteResult.Failure("Permission denied")
            }
            when (result) {
                is TrackDeleteResult.Success -> {
                    if (_currentTrack.value?.id == track.id) {
                        skipToNext()
                        navigation.setNowPlayingExpanded(false)
                    }
                    loadTracks(force = true)
                }

                is TrackDeleteResult.Failure -> {
                    Toast.makeText(getApplication(), result.message, Toast.LENGTH_SHORT).show()
                }

                is TrackDeleteResult.NeedsPermission -> Unit // unreachable: retried above
            }
        }
    }

    override fun onCleared() {
        stopProgressTracker()
        controllerFuture?.let { MediaController.releaseFuture(it) }
        super.onCleared()
    }
}

/**
 * Tolerant float comparison for playback speed/pitch, which can drift by an ULP or two
 * from slider step accumulation or ExoPlayer's internal Sonic audio-processor rounding.
 */
private fun Float.approxEquals(other: Float, epsilon: Float = 0.01f) = abs(this - other) < epsilon
