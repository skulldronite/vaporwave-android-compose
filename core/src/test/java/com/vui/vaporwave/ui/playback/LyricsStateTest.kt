package com.vui.vaporwave.ui.playback

import android.net.Uri
import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.model.track
import io.mockk.coEvery
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class LyricsStateTest {
    private val repository = mockk<MusicRepository>(relaxed = true)

    @Test
    fun refreshReloadsLyricsForTheSameTrack() =
        runTest {
            val song = track(1L)
            var result: LyricsResult? = LyricsResult.Plain("old")
            coEvery { repository.lyrics.fetchLyrics(song) } coAnswers { result }
            val state = LyricsState(backgroundScope, repository, MutableStateFlow(song))
            runCurrent()
            assertEquals(result, state.lyrics.value)

            result = LyricsResult.Plain("updated")
            state.refresh()
            runCurrent()
            assertEquals(result, state.lyrics.value)
        }

    @Test
    fun anOlderLookupCannotReplaceLyricsForANewerTrack() =
        runTest {
            val first = track(1L)
            val second = track(2L)
            val current = MutableStateFlow<AudioTrack?>(first)
            coEvery { repository.lyrics.fetchLyrics(first) } coAnswers {
                delay(100)
                LyricsResult.Plain("first")
            }
            coEvery { repository.lyrics.fetchLyrics(second) } returns LyricsResult.Plain("second")
            val state = LyricsState(backgroundScope, repository, current)
            runCurrent()
            current.value = second
            runCurrent()
            assertEquals(LyricsResult.Plain("second"), state.lyrics.value)
        }

    @Test
    fun folderSavesFinishInSelectionOrder() =
        runTest {
            val first = mockk<Uri>()
            val second = mockk<Uri>()
            val saved = mutableListOf<Uri>()
            coEvery { repository.lyrics.saveLyricsTreeUri(first) } coAnswers {
                delay(100)
                saved += first
            }
            coEvery { repository.lyrics.saveLyricsTreeUri(second) } coAnswers { saved += second }
            val owned = LyricsState(backgroundScope, repository, MutableStateFlow<AudioTrack?>(null))
            owned.setLyricsTreeUri(first)
            runCurrent()
            owned.setLyricsTreeUri(second)
            runCurrent()
            delay(101)
            runCurrent()
            assertEquals(listOf(first, second), saved)
            assertEquals(second, owned.lyricsTreeUri.value)
        }

    @Test
    fun aLateStartupReadDoesNotReplaceTheSelectedFolder() =
        runTest {
            val old = mockk<Uri>()
            val selected = mockk<Uri>()
            coEvery { repository.lyrics.loadLyricsTreeUri() } coAnswers {
                delay(100)
                old
            }
            val state = LyricsState(backgroundScope, repository, MutableStateFlow<AudioTrack?>(null))
            launch { state.loadPersisted() }
            runCurrent()
            state.setLyricsTreeUri(selected)
            advanceUntilIdle()
            assertEquals(selected, state.lyricsTreeUri.value)
        }
}
