package com.vui.vaporwave.ui.state

import com.vui.vaporwave.model.track
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

class LibrarySearchOutcomeTest {
    private val query = MutableStateFlow("")

    private fun library(scope: kotlinx.coroutines.CoroutineScope) =
        LibraryState(scope, query, MutableStateFlow(emptySet()), MutableStateFlow(emptyMap())).apply {
            setAllTracks(listOf(track(1L, title = "Alpha"), track(2L, title = "Beta")))
        }

    @Test
    fun theMatchesComeWithTheQueryTheyAnswer() =
        runTest {
            val library = library(backgroundScope)
            query.value = "alp"

            val outcome = library.searchOutcome.first { it.query == "alp" }

            assertEquals(listOf("Alpha"), outcome.tracks.map { it.title })
        }

    @Test
    fun aBlankQueryMatchesTheWholeLibrary() =
        runTest {
            val library = library(backgroundScope)
            query.value = " "

            val outcome = library.searchOutcome.first { it.query == " " }

            assertEquals(2, outcome.tracks.size)
        }
}
