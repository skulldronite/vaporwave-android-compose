package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PinnedHeaderStateTest {
    private val headerHeightPx = 400

    private fun state() = PinnedHeaderState(LazyListState(), headerTopGapPx = 10f) { headerHeightPx }

    @Test
    fun nothingIsPinnedUntilTheAlphabetStripIsTouched() {
        val state = state()

        assertNull(state.pinnedOffsetPx)
        assertEquals(0, state.pinnedVisiblePx)
    }

    @Test
    fun touchingTheStripAtTheTopPinsTheHeaderWhereItIs() {
        val state = state()

        state.onAlphabetActiveChange(true)

        assertEquals(0, state.pinnedOffsetPx)
        assertEquals(410, state.pinnedVisiblePx)
    }

    @Test
    fun scrollingDownSlidesThePinnedHeaderAwayByExactlyTheFingerDistance() {
        val state = state()
        state.onAlphabetActiveChange(true)
        state.onAlphabetActiveChange(false)

        val consumed = state.nestedScrollConnection.onPreScroll(Offset(0f, -100f), NestedScrollSource.UserInput)

        assertEquals(Offset(0f, -100f), consumed)
        assertEquals(310, state.pinnedVisiblePx)
    }

    @Test
    fun theHeaderIsUnpinnedOnceItHasSlidAwayCompletely() {
        val state = state()
        state.onAlphabetActiveChange(true)
        state.onAlphabetActiveChange(false)

        val consumed = state.nestedScrollConnection.onPreScroll(Offset(0f, -1000f), NestedScrollSource.UserInput)

        assertEquals(Offset(0f, -410f), consumed)
        assertNull(state.pinnedOffsetPx)
    }

    @Test
    fun scrollingIsLeftAloneWhileTheStripIsBeingTouched() {
        val state = state()
        state.onAlphabetActiveChange(true)

        val consumed = state.nestedScrollConnection.onPreScroll(Offset(0f, -100f), NestedScrollSource.UserInput)

        assertEquals(Offset.Zero, consumed)
        assertEquals(410, state.pinnedVisiblePx)
    }
}
