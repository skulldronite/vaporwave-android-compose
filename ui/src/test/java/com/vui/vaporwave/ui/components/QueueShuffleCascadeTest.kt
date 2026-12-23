package com.vui.vaporwave.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QueueShuffleCascadeTest {
    @Test
    fun aRowDoesNotDipBeforeTheCascadeStartsOrAfterItEnds() {
        assertEquals(0f, cascadeDip(cascadePhase(progress = 0f, rowFromTop = 0)), 1e-4f)
        assertEquals(0f, cascadeDip(cascadePhase(progress = 1f, rowFromTop = 0)), 1e-4f)
    }

    @Test
    fun theDipIsDeepestInTheMiddle() {
        assertEquals(1f, cascadeDip(0.5f), 1e-4f)
    }

    @Test
    fun rowsFurtherDownStartLater() {
        val top = cascadePhase(progress = 0.3f, rowFromTop = 0)
        val lower = cascadePhase(progress = 0.3f, rowFromTop = 6)

        assertTrue(top > lower)
        assertEquals(0f, cascadePhase(progress = 0.05f, rowFromTop = 14), 0f)
    }

    @Test
    fun theLastStaggeredRowStillFinishesWithTheCascade() {
        assertEquals(1f, cascadePhase(progress = 1f, rowFromTop = 14), 1e-4f)
    }
}
