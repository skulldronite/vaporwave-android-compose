package com.vui.vaporwave.data.prefs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePrefsMigrationTest {
    private val keys = listOf("theme_mode", "use_oled_black", "recent_theme_colors", "custom_theme_light_color")

    @Test
    fun movesTheThemeKeysAndLeavesTheLibraryDataAlone() {
        val legacy =
            FakePrefs(
                "theme_mode" to "DARK",
                "use_oled_black" to true,
                "custom_theme_light_color" to -123,
                "playlists_json" to "[]",
            )
        val target = FakePrefs()

        migrateThemePreferences(legacy, target, keys)

        assertEquals("DARK", target.getString("theme_mode", null))
        assertTrue(target.getBoolean("use_oled_black", false))
        assertEquals(-123, target.getInt("custom_theme_light_color", 0))
        assertFalse(legacy.contains("theme_mode"))
        assertFalse(legacy.contains("use_oled_black"))
        assertFalse(legacy.contains("custom_theme_light_color"))
        assertEquals("[]", legacy.getString("playlists_json", null))
    }

    @Test
    fun runsOnlyOnce() {
        val legacy = FakePrefs("theme_mode" to "DARK")
        val target = FakePrefs()
        migrateThemePreferences(legacy, target, keys)

        // Something written to the old file afterwards must not overwrite the new settings.
        legacy.edit().putString("theme_mode", "LIGHT").apply()
        migrateThemePreferences(legacy, target, keys)

        assertEquals("DARK", target.getString("theme_mode", null))
    }

    @Test
    fun aFailedCommitKeepsTheLegacyCopyAndCanBeRetried() {
        val legacy = FakePrefs("theme_mode" to "DARK")
        val target = FakePrefs().apply { commitsSucceed = false }
        migrateThemePreferences(legacy, target, keys)

        assertEquals("DARK", legacy.getString("theme_mode", null))
        assertFalse(target.contains("migrated_from_shared_file"))

        target.commitsSucceed = true
        migrateThemePreferences(legacy, target, keys)
        assertEquals("DARK", target.getString("theme_mode", null))
        assertTrue(target.contains("migrated_from_shared_file"))
        assertFalse(legacy.contains("theme_mode"))
    }

    @Test
    fun aRetryKeepsSettingsChangedAfterTheFailedCommit() {
        val legacy = FakePrefs("theme_mode" to "DARK", "use_oled_black" to true)
        val target = FakePrefs().apply { commitsSucceed = false }
        migrateThemePreferences(legacy, target, keys)

        target.commitsSucceed = true
        target.edit().putString("theme_mode", "LIGHT").apply()
        migrateThemePreferences(legacy, target, keys)

        assertEquals("LIGHT", target.getString("theme_mode", null))
        assertTrue(target.getBoolean("use_oled_black", false))
        assertFalse(legacy.contains("theme_mode"))
        assertTrue(target.contains("migrated_from_shared_file"))
    }

    @Test
    fun targetSettingsTakePrecedenceWhileMissingKeysAreMigrated() {
        val legacy = FakePrefs("theme_mode" to "DARK", "use_oled_black" to true)
        val target = FakePrefs("theme_mode" to "LIGHT")
        migrateThemePreferences(legacy, target, keys)

        assertEquals("LIGHT", target.getString("theme_mode", null))
        assertTrue(target.getBoolean("use_oled_black", false))
        assertFalse(legacy.contains("theme_mode"))
    }

    @Test
    fun aFreshInstallStillGetsMarkedAsMigrated() {
        val target = FakePrefs()
        migrateThemePreferences(FakePrefs(), target, keys)

        assertTrue(target.contains("migrated_from_shared_file"))
        assertFalse(target.contains("theme_mode"))
    }
}
