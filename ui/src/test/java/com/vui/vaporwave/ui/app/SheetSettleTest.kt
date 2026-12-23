package com.vui.vaporwave.ui.app

import org.junit.Assert.assertEquals
import org.junit.Test

class SheetSettleTest {
    @Test
    fun aFastUpwardFlingOpensTheSheetFromAnywhere() {
        assertEquals(1f, sheetSettleTarget(progress = 0.05f, velocityPxPerSec = -1500f), 0f)
    }

    @Test
    fun aFastDownwardFlingClosesTheSheetFromAnywhere() {
        assertEquals(0f, sheetSettleTarget(progress = 0.95f, velocityPxPerSec = 1500f), 0f)
    }

    @Test
    fun aSlowReleaseGoesToTheNearerEnd() {
        assertEquals(1f, sheetSettleTarget(progress = 0.41f, velocityPxPerSec = 0f), 0f)
        assertEquals(0f, sheetSettleTarget(progress = 0.4f, velocityPxPerSec = 0f), 0f)
        assertEquals(0f, sheetSettleTarget(progress = 0.1f, velocityPxPerSec = 100f), 0f)
    }

    @Test
    fun theFlingSpeedItselfIsNotFastEnough() {
        assertEquals(0f, sheetSettleTarget(progress = 0.3f, velocityPxPerSec = -SETTLE_FLING_SPEED), 0f)
        assertEquals(1f, sheetSettleTarget(progress = 0.7f, velocityPxPerSec = SETTLE_FLING_SPEED), 0f)
    }
}
