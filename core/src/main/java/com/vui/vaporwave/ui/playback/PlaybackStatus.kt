package com.vui.vaporwave.ui.playback

import androidx.compose.runtime.Stable
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.flow.StateFlow

/** Live playback values collected independently by the UI; mutation stays with the playback owners. */
@Stable
class PlaybackStatus(
    val currentTrack: StateFlow<AudioTrack?>,
    val hasCurrentTrack: StateFlow<Boolean>,
    val isPlaying: StateFlow<Boolean>,
    val playbackPosition: StateFlow<Long>,
    val duration: StateFlow<Long>,
    val repeatMode: StateFlow<Int>,
    val isShuffleEnabled: StateFlow<Boolean>,
    val volumePercent: StateFlow<Int>,
)
