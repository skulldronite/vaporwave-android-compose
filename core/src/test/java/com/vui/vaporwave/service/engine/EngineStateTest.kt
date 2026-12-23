package com.vui.vaporwave.service.engine

import androidx.media3.common.Player
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineStateTest {
    @Test fun preparingWaitsForDecodedTrack() {
        assertEquals(Player.STATE_BUFFERING, playbackState(true, false, false, EngineSnapshot(loading = true)))
        assertEquals(Player.STATE_BUFFERING, playbackState(true, false, false, EngineSnapshot()))
        assertEquals(Player.STATE_READY, playbackState(true, false, false, EngineSnapshot(hasTrack = true)))
    }

    @Test fun stoppedAndEmptyAndFinishedHaveDistinctStates() {
        val snapshot = EngineSnapshot(hasTrack = true)
        assertEquals(Player.STATE_IDLE, playbackState(false, false, false, snapshot))
        assertEquals(Player.STATE_ENDED, playbackState(true, true, false, snapshot))
        assertEquals(Player.STATE_ENDED, playbackState(true, false, true, snapshot))
    }
}
