package com.vui.vaporwave.ui.state

import com.vui.vaporwave.data.MusicRepository
import com.vui.vaporwave.data.prefs.ThemePreferenceWrites
import com.vui.vaporwave.data.prefs.ThemePreferences
import com.vui.vaporwave.model.CustomThemeSettings
import com.vui.vaporwave.model.MAX_RECENT_COLOURS
import com.vui.vaporwave.model.ThemeChoices
import com.vui.vaporwave.model.ThemeMode
import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.coVerifyOrder
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ThemeSettingsTest {
    private val writePrefs = mockk<ThemePreferenceWrites>(relaxed = true)
    private val prefs =
        mockk<ThemePreferences>(relaxed = true) {
            every { writes } returns writePrefs
            every { useVaporwaveThemeSync() } returns true
            every { themeModeSync() } returns ThemeMode.DARK
            every { useMaterialYouSync() } returns false
            every { useOledBlackSync() } returns true
            every { useArtworkColorsSync() } returns true
            every { skipSplashScreenSync() } returns true
            every { loadCustomTheme() } returns CustomThemeSettings(lightColor = null, darkColor = null)
            every { loadRecentColors() } returns emptyList()
            every { loadArtworkNoteShows() } returns 0
        }
    private val repository = mockk<MusicRepository> { every { theme } returns prefs }

    // ThemeSettings keeps a flow running for as long as its scope lives, so its scope is its own job
    // (on the test's scheduler, so time still advances) that is cancelled when the test ends.
    private val scopes = mutableListOf<CoroutineScope>()

    private fun scopeFor(test: TestScope) = CoroutineScope(test.coroutineContext + Job()).also { scopes += it }

    @After
    fun tearDown() {
        scopes.forEach { it.cancel() }
    }

    @Test
    fun everySettingIsReadFromDiskBeforeTheFirstFrame() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)

            assertTrue(settings.useVaporwaveTheme.value)
            assertEquals(ThemeMode.DARK, settings.themeMode.value)
            assertTrue(settings.useOledBlack.value)
            assertTrue(settings.skipSplashScreen.value)
            assertFalse(settings.useMaterialYou.value)
            assertTrue(settings.useArtworkColors.value)
            assertEquals(CustomThemeSettings(lightColor = null, darkColor = null), settings.customTheme.value)
        }

    @Test
    fun everySettingIsSavedThroughItsOwnPreference() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)

            settings.setUseVaporwaveTheme(false)
            settings.setUseMaterialYou(true)
            settings.setUseOledBlack(false)
            settings.setUseArtworkColors(false)
            settings.setSkipSplashScreen(false)
            advanceUntilIdle()

            coVerify {
                writePrefs.saveUseVaporwaveTheme(false)
                writePrefs.saveUseMaterialYou(true)
                writePrefs.saveUseOledBlack(false)
                writePrefs.saveUseArtworkColors(false)
                writePrefs.saveSkipSplashScreen(false)
            }
        }

    @Test
    fun theChoicesFollowTheSettingsThatDecideNowPlayingColours() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)
            val custom = CustomThemeSettings(lightColor = 5, darkColor = null)
            scopeFor(this).launch { settings.choices.collect {} }
            advanceUntilIdle()
            assertEquals(ThemeChoices(true, true, false, CustomThemeSettings(null, null)), settings.choices.value)

            settings.setUseMaterialYou(true)
            settings.setUseArtworkColors(false)
            settings.setUseVaporwaveTheme(false)
            settings.saveCustomTheme(custom)
            advanceUntilIdle()

            assertEquals(
                ThemeChoices(
                    useArtworkColors = false,
                    useVaporwaveTheme = false,
                    useMaterialYou = true,
                    customTheme = custom,
                ),
                settings.choices.value,
            )
        }

    @Test
    fun aSettingChangesOnScreenAtOnceAndIsSavedInOrder() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)

            settings.setThemeMode(ThemeMode.LIGHT)
            settings.setThemeMode(ThemeMode.SYSTEM)
            assertEquals(ThemeMode.SYSTEM, settings.themeMode.value)
            advanceUntilIdle()

            coVerifyOrder {
                writePrefs.saveThemeMode(ThemeMode.LIGHT)
                writePrefs.saveThemeMode(ThemeMode.SYSTEM)
            }
        }

    @Test
    fun savingACustomThemeRemembersItsColoursNewestFirstWithoutRepeats() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)

            settings.saveCustomTheme(CustomThemeSettings(lightColor = 1, darkColor = 2))
            settings.saveCustomTheme(CustomThemeSettings(lightColor = 3, darkColor = 1))

            assertEquals(listOf(3, 1, 2), settings.recentColors.value)
            advanceUntilIdle()
            coVerify { writePrefs.saveRecentColors(listOf(3, 1, 2)) }
        }

    @Test
    fun recentColoursAreCapped() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)

            repeat(MAX_RECENT_COLOURS + 5) {
                settings.saveCustomTheme(CustomThemeSettings(lightColor = it, darkColor = null))
            }

            assertEquals(MAX_RECENT_COLOURS, settings.recentColors.value.size)
            assertEquals(MAX_RECENT_COLOURS + 4, settings.recentColors.value.first())
        }

    @Test
    fun theArtworkNoteIsShownOnAtMostTwoVisits() =
        runTest {
            var shown = 0
            every { prefs.loadArtworkNoteShows() } answers { shown }
            coEvery { writePrefs.saveArtworkNoteShows(any()) } answers { shown = firstArg() }
            val settings = ThemeSettings(scopeFor(this), repository)

            repeat(3) {
                settings.updateArtworkColorsNote(active = true, onSettings = true)
                advanceUntilIdle()
                val visible = settings.artworkColorsNoteVisible.value
                assertEquals(it < 2, visible)
                settings.updateArtworkColorsNote(active = true, onSettings = false)
                assertFalse(settings.artworkColorsNoteVisible.value)
            }
        }

    @Test
    fun theArtworkNoteGoesWhenItsSituationEndsOrItIsDismissed() =
        runTest {
            val settings = ThemeSettings(scopeFor(this), repository)

            settings.updateArtworkColorsNote(active = true, onSettings = true)
            assertTrue(settings.artworkColorsNoteVisible.value)
            settings.updateArtworkColorsNote(active = false, onSettings = true)
            assertFalse(settings.artworkColorsNoteVisible.value)

            // A new visit to Settings.
            settings.updateArtworkColorsNote(active = true, onSettings = false)
            settings.updateArtworkColorsNote(active = true, onSettings = true)
            assertTrue(settings.artworkColorsNoteVisible.value)
            settings.dismissArtworkColorsNote()
            assertFalse(settings.artworkColorsNoteVisible.value)
        }
}
