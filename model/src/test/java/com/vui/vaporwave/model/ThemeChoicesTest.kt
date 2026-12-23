package com.vui.vaporwave.model

import org.junit.Assert.assertEquals
import org.junit.Test

class ThemeChoicesTest {
    private val none = CustomThemeSettings(lightColor = null, darkColor = null)

    private fun choices(
        artwork: Boolean = true,
        vaporwave: Boolean = false,
        materialYou: Boolean = false,
        custom: CustomThemeSettings = none,
    ) = ThemeChoices(artwork, vaporwave, materialYou, custom)

    @Test
    fun withNoThemeTheArtworkColoursNowPlaying() {
        assertEquals(
            NowPlayingStyle(useArtworkColors = true, useThemeGlow = false),
            choices().nowPlayingStyle(true, true),
        )
    }

    @Test
    fun neonThemesNowPlayingInsteadOfTheArtwork() {
        assertEquals(
            NowPlayingStyle(useArtworkColors = false, useThemeGlow = true),
            choices(vaporwave = true).nowPlayingStyle(true, true),
        )
    }

    @Test
    fun materialYouOnlyCountsWhereTheDeviceHasIt() {
        assertEquals(
            NowPlayingStyle(false, true),
            choices(materialYou = true).nowPlayingStyle(false, materialYouAvailable = true),
        )
        assertEquals(
            NowPlayingStyle(true, false),
            choices(materialYou = true).nowPlayingStyle(false, materialYouAvailable = false),
        )
    }

    @Test
    fun aCustomColourGivesTheGlowButNotTheArtworkColours() {
        val custom = CustomThemeSettings(lightColor = null, darkColor = 0xFF123456.toInt())

        assertEquals(
            NowPlayingStyle(true, true),
            choices(custom = custom).nowPlayingStyle(isDark = true, materialYouAvailable = true),
        )
        assertEquals(
            NowPlayingStyle(true, false),
            choices(custom = custom).nowPlayingStyle(isDark = false, materialYouAvailable = true),
        )
    }

    @Test
    fun artworkColoursCanBeSwitchedOff() {
        assertEquals(false, choices(artwork = false).nowPlayingStyle(true, true).useArtworkColors)
    }

    @Test
    fun theArtworkNoteAppliesToACustomColourPassedOverForArtwork() {
        val custom = CustomThemeSettings(lightColor = 0xFF123456.toInt(), darkColor = null)

        assertEquals(true, choices(custom = custom).customColourOverriddenByArtwork(materialYouAvailable = true))
        assertEquals(false, choices().customColourOverriddenByArtwork(materialYouAvailable = true))
        assertEquals(false, choices(artwork = false, custom = custom).customColourOverriddenByArtwork(true))
        assertEquals(false, choices(vaporwave = true, custom = custom).customColourOverriddenByArtwork(true))
    }

    @Test
    fun materialYouOnlyHidesTheArtworkNoteWhereTheDeviceHasIt() {
        val custom = CustomThemeSettings(lightColor = 0xFF123456.toInt(), darkColor = null)

        assertEquals(false, choices(materialYou = true, custom = custom).customColourOverriddenByArtwork(true))
        assertEquals(true, choices(materialYou = true, custom = custom).customColourOverriddenByArtwork(false))
    }
}
