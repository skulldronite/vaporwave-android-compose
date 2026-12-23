package com.vui.vaporwave.ui

import com.vui.vaporwave.model.MetadataSaveState
import com.vui.vaporwave.model.metadataSaveOutcome
import org.junit.Assert.assertEquals
import org.junit.Test

class MetadataSaveOutcomeTest {
    @Test
    fun noErrorsIsDone() {
        assertEquals(MetadataSaveState.Done(3, 3), metadataSaveOutcome(3, 3, emptyList()))
    }

    @Test
    fun aTotalFailureReportsTheFirstErrorAndHowManyMore() {
        assertEquals(
            MetadataSaveState.Error("A: no space (and 1 more)"),
            metadataSaveOutcome(0, 2, listOf("A: no space", "B: no space")),
        )
    }

    @Test
    fun aPartialFailureSaysHowManyWereSaved() {
        assertEquals(
            MetadataSaveState.Error("Saved 2 of 3 -- C: read-only"),
            metadataSaveOutcome(2, 3, listOf("C: read-only")),
        )
    }
}
