package com.vui.vaporwave.data.prefs

import android.content.Context
import androidx.media3.common.Player
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackPreferencesTest {
    private val stored = FakePrefs()
    private val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns stored }
    private val preferences = PlaybackPreferences(context)

    @Test
    fun nothingSavedGivesTheDefaults() =
        runTest {
            assertEquals(
                PlaybackSettings(speed = 1f, pitch = 1f, shuffle = false, repeatMode = Player.REPEAT_MODE_OFF),
                preferences.loadSettings(),
            )
            assertNull(preferences.loadEqBandGains())
            assertFalse(preferences.loadEqEnabled())
        }

    @Test
    fun savedSettingsComeBack() =
        runTest {
            preferences.saveSpeedPitch(0.8f, 0.9f)
            preferences.saveShuffleEnabled(true)
            preferences.saveRepeatMode(Player.REPEAT_MODE_ALL)

            assertEquals(PlaybackSettings(0.8f, 0.9f, true, Player.REPEAT_MODE_ALL), preferences.loadSettings())
        }

    @Test
    fun aStoredValueThatMakesNoSenseFallsBackToTheDefault() =
        runTest {
            stored
                .edit()
                .putInt(
                    "repeat_mode",
                    7,
                ).putFloat("playback_speed", 0f)
                .putFloat("playback_pitch", Float.NaN)
                .apply()

            val settings = preferences.loadSettings()

            assertEquals(Player.REPEAT_MODE_OFF, settings.repeatMode)
            assertEquals(1f, settings.speed)
            assertEquals(1f, settings.pitch)
        }

    @Test
    fun theEqualizerFlagAndGainsAreSavedTogether() =
        runTest {
            preferences.saveEq(true, listOf(1.5f, -2f, 0f))

            assertTrue(preferences.loadEqEnabled())
            assertEquals(listOf(1.5f, -2f, 0f), preferences.loadEqBandGains())
        }

    @Test
    fun aGainJsonCannotHoldIsStoredAsFlat() =
        runTest {
            preferences.saveEq(true, listOf(Float.NaN, 3f, Float.POSITIVE_INFINITY))

            assertEquals(listOf(0f, 3f, 0f), preferences.loadEqBandGains())
        }

    @Test
    fun aFiniteDoubleOutsideFloatRangeIsLoadedAsFlat() =
        runTest {
            stored.edit().putString("eq_band_gains_json", "[1e100]").apply()
            assertEquals(listOf(0f), preferences.loadEqBandGains())
        }

    @Test
    fun brokenGainJsonReadsAsNothingSaved() =
        runTest {
            stored.edit().putString("eq_band_gains_json", "[1, oops").apply()

            assertNull(preferences.loadEqBandGains())
        }
}
