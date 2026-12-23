package com.vui.vaporwave.ui.playback

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class TransportMathTest {
    @Test
    fun playingOrBufferingPauses() {
        assertEquals(PlayPauseAction.Pause, playPauseAction(playWhenReady = true, playbackState = Player.STATE_READY))
        assertEquals(
            PlayPauseAction.Pause,
            playPauseAction(playWhenReady = true, playbackState = Player.STATE_BUFFERING),
        )
    }

    @Test
    fun aPausedPlayerResumes() {
        assertEquals(PlayPauseAction.Resume, playPauseAction(playWhenReady = false, playbackState = Player.STATE_READY))
        assertEquals(
            PlayPauseAction.Resume,
            playPauseAction(playWhenReady = false, playbackState = Player.STATE_BUFFERING),
        )
    }

    @Test
    fun anIdlePlayerIsPreparedWhetherOrNotItWantedToPlay() {
        assertEquals(
            PlayPauseAction.PrepareAndResume,
            playPauseAction(playWhenReady = false, playbackState = Player.STATE_IDLE),
        )
        assertEquals(
            PlayPauseAction.PrepareAndResume,
            playPauseAction(playWhenReady = true, playbackState = Player.STATE_IDLE),
        )
    }

    @Test
    fun aFinishedQueueStartsAgain() {
        assertEquals(
            PlayPauseAction.RestartAndResume,
            playPauseAction(playWhenReady = true, playbackState = Player.STATE_ENDED),
        )
        assertEquals(
            PlayPauseAction.RestartAndResume,
            playPauseAction(playWhenReady = false, playbackState = Player.STATE_ENDED),
        )
    }

    @Test
    fun aSeekStaysInsideTheSong() {
        assertEquals(0L, clampSeek(-5L, 1_000L))
        assertEquals(1_000L, clampSeek(2_000L, 1_000L))
        assertEquals(400L, clampSeek(400L, 1_000L))
    }

    @Test
    fun withoutAKnownDurationOnlyTheStartIsEnforced() {
        assertEquals(500L, clampSeek(500L, null))
        assertEquals(500L, clampSeek(500L, 0L))
        assertEquals(0L, clampSeek(-1L, null))
    }

    @Test
    fun repeatCyclesOffOneAllOff() {
        assertEquals(Player.REPEAT_MODE_ONE, nextRepeatMode(Player.REPEAT_MODE_OFF))
        assertEquals(Player.REPEAT_MODE_ALL, nextRepeatMode(Player.REPEAT_MODE_ONE))
        assertEquals(Player.REPEAT_MODE_OFF, nextRepeatMode(Player.REPEAT_MODE_ALL))
    }

    @Test
    fun volumeIsRescaledToAPercentOfTheDevicesOwnRange() {
        assertEquals(47, volumePercentOf(volume = 7, maxVolume = 15, muted = false))
        assertEquals(50, volumePercentOf(volume = 15, maxVolume = 30, muted = false))
        assertEquals(100, volumePercentOf(volume = 30, maxVolume = 30, muted = false))
    }

    @Test
    fun mutedOrUnknownRangeReadsAsZero() {
        assertEquals(0, volumePercentOf(volume = 10, maxVolume = 15, muted = true))
        assertEquals(0, volumePercentOf(volume = 10, maxVolume = 0, muted = false))
    }
}
