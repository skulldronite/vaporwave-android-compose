package com.vui.vaporwave.ui.playback

import androidx.media3.common.Player
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.flow.MutableStateFlow

/**
 * The playback state that several playback classes write and the UI reads: the current track, the
 * play/pause state, the position and duration, the repeat and shuffle modes, and the device volume. The flows are
 * mutable only inside this module; MusicViewModel hands the UI read-only views of them.
 */
class PlaybackState {
    internal val currentTrackFlow = MutableStateFlow<AudioTrack?>(null)
    internal val isPlayingFlow = MutableStateFlow(false)
    internal val positionFlow = MutableStateFlow(0L)
    internal val durationFlow = MutableStateFlow(0L)
    internal val repeatModeFlow = MutableStateFlow(Player.REPEAT_MODE_OFF)
    internal val shuffleFlow = MutableStateFlow(false)
    internal val volumePercentFlow = MutableStateFlow(0)
}
