package com.vui.vaporwave.ui.components.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

class SeekSectionTest {
    @Test
    fun theSoughtPositionIsShownWhileThePlayerIsStillFarFromIt() {
        assertEquals(120_000L, heldSeekPosition(soughtMs = 120_000L, playerMs = 30_000L))
    }

    @Test
    fun thePlayerTakesOverOnceItIsNearTheSoughtPosition() {
        assertEquals(120_300L, heldSeekPosition(soughtMs = 120_000L, playerMs = 120_300L))
        assertEquals(119_500L, heldSeekPosition(soughtMs = 120_000L, playerMs = 119_500L))
    }

    @Test
    fun withNothingSoughtThePlayerPositionIsShown() {
        assertEquals(42L, heldSeekPosition(soughtMs = null, playerMs = 42L))
    }
}
