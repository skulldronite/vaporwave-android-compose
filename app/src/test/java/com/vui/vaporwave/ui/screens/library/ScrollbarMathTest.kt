package com.vui.vaporwave.ui.screens.library

import org.junit.Assert.assertEquals
import org.junit.Test

class ScrollbarMathTest {
    @Test
    fun theThumbIsCentredOnTheFinger() {
        // A 1000px track with a 200px thumb travels 800px; the thumb's centre is 100px below its top.
        assertEquals(0f, scrollbarFraction(y = 100f, trackHeightPx = 1000f, thumbFraction = 0.2f), 0.0001f)
        assertEquals(0.5f, scrollbarFraction(y = 500f, trackHeightPx = 1000f, thumbFraction = 0.2f), 0.0001f)
        assertEquals(1f, scrollbarFraction(y = 900f, trackHeightPx = 1000f, thumbFraction = 0.2f), 0.0001f)
    }

    @Test
    fun touchesBeyondTheEndsClampToTheEnds() {
        assertEquals(0f, scrollbarFraction(-50f, 1000f, 0.2f), 0f)
        assertEquals(1f, scrollbarFraction(2000f, 1000f, 0.2f), 0f)
    }

    @Test
    fun aThumbAsTallAsTheTrackStaysAtTheStart() {
        assertEquals(0f, scrollbarFraction(500f, 1000f, 1f), 0f)
    }

    @Test
    fun theTargetIndexIsProportionalAndStaysInsideTheList() {
        assertEquals(0, scrollbarTargetIndex(0f, maxFirstIndex = 90, itemCount = 100))
        assertEquals(45, scrollbarTargetIndex(0.5f, 90, 100))
        assertEquals(90, scrollbarTargetIndex(1f, 90, 100))
        assertEquals(4, scrollbarTargetIndex(1f, 90, 5))
        assertEquals(0, scrollbarTargetIndex(1f, 90, 0))
    }
}
