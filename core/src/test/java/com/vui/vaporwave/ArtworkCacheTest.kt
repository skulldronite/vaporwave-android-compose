package com.vui.vaporwave

import com.vui.vaporwave.data.prefs.FakePrefs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkCacheTest {
    @Test
    fun bumpingChangesTheKeySuffixAndForgetsKnownMisses() {
        ArtworkCache.attach(FakePrefs())
        val before = ArtworkCache.keySuffix
        ArtworkCache.markMissing("content://media/external/audio/albumart/5")
        assertTrue(ArtworkCache.isKnownMissing("content://media/external/audio/albumart/5"))

        ArtworkCache.bump()

        assertNotEquals(before, ArtworkCache.keySuffix)
        assertFalse(ArtworkCache.isKnownMissing("content://media/external/audio/albumart/5"))
    }

    @Test
    fun theVersionSurvivesARestart() {
        val saved = FakePrefs()
        ArtworkCache.attach(saved)
        ArtworkCache.bump()
        ArtworkCache.bump()
        val afterTwoBumps = ArtworkCache.keySuffix

        ArtworkCache.attach(saved)

        assertEquals(afterTwoBumps, ArtworkCache.keySuffix)
    }

    @Test
    fun bumpingPublishesTheNewVersionSoWorkDerivedFromACoverCanStartAgain() {
        ArtworkCache.attach(FakePrefs())
        val before = ArtworkCache.version.value

        ArtworkCache.bump()

        assertEquals(before + 1, ArtworkCache.version.value)
    }
}
