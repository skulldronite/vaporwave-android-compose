package com.vui.vaporwave.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

class ReachabilityPullTest {
    private val max = 100f

    @Test
    fun aReleasedPullSnapsOpenOnlyPastThirtyPercent() {
        assertEquals(max, reachabilitySettleTarget(31f, max), 0f)
        assertEquals(0f, reachabilitySettleTarget(30f, max), 0f)
        assertEquals(0f, reachabilitySettleTarget(5f, max), 0f)
    }

    @Test
    fun scrollingAwayRetractsAnOpenPullButNeverBelowZero() {
        assertEquals(60f, retractedPull(80f, -20f), 0f)
        assertEquals(0f, retractedPull(10f, -50f), 0f)
    }

    @Test
    fun pullingDownPastTheTopOpensItButNeverBeyondTheMaximum() {
        assertEquals(40f, extendedPull(10f, 30f, max), 0f)
        assertEquals(max, extendedPull(90f, 30f, max), 0f)
    }
}
