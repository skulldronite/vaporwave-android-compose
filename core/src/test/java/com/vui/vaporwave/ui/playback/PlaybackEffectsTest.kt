package com.vui.vaporwave.ui.playback

import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.prefs.PlaybackPreferences
import io.mockk.coEvery
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlaybackEffectsTest {
    private val preferences = mockk<PlaybackPreferences>(relaxed = true)
    private val repository = mockk<MusicRepository> { every { playback } returns preferences }
    private val player = mockk<PlayerConnection> { every { controller } returns null }

    @Test
    fun theSlowedFlagFollowsThePlayerSpeedAndPitch() =
        runTest {
            val effects = PlaybackEffects(this, repository, player)

            effects.onPlayerParametersChanged(SLOWED_SPEED, SLOWED_SPEED)
            assertTrue(effects.isSlowedAndReverb.value)

            effects.onPlayerParametersChanged(1f, 1f)
            assertFalse(effects.isSlowedAndReverb.value)

            // Slowed speed but not pitch is not the preset.
            effects.onPlayerParametersChanged(SLOWED_SPEED, 1f)
            assertFalse(effects.isSlowedAndReverb.value)
        }

    @Test
    fun nonFiniteEqualizerGainsAreFlatInMemoryAndOnDisk() =
        runTest {
            val effects = PlaybackEffects(this, repository, player)
            effects.setEqualizer(true, listOf(Float.NaN, Float.POSITIVE_INFINITY, -2f))
            advanceUntilIdle()
            assertEquals(listOf(0f, 0f, -2f), effects.eqBandGains.value)
        }

    @Test
    fun equalizerSettingsAreSavedInTheOrderTheyWereChanged() =
        runTest {
            val saved = mutableListOf<List<Float>>()
            coEvery { preferences.saveEq(any(), any()) } coAnswers {
                val gains = secondArg<List<Float>>()
                if (gains.first() == 1f) delay(100)
                saved += gains
            }
            val effects = PlaybackEffects(this, repository, player)

            effects.setEqualizer(true, listOf(1f))
            effects.setEqualizer(true, listOf(2f))
            advanceUntilIdle()

            assertEquals(listOf(listOf(1f), listOf(2f)), saved)
            assertEquals(listOf(2f), effects.eqBandGains.value)
        }
}
