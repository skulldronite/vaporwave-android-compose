package com.vui.vaporwave.data.prefs

import android.content.SharedPreferences
import androidx.core.content.edit
import com.vui.vaporwave.model.CustomThemeSettings
import com.vui.vaporwave.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Writes the small theme preferences file off the UI thread. */
internal class ThemePreferenceWrites(
    private val preferences: () -> SharedPreferences,
) {
    private val prefs: SharedPreferences get() = preferences()

    suspend fun saveUseVaporwaveTheme(useVaporwave: Boolean) =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(ThemePreferenceKeys.KEY_USE_VAPORWAVE_THEME, useVaporwave) }
        }

    suspend fun saveThemeMode(mode: ThemeMode) =
        withContext(Dispatchers.IO) {
            prefs.edit { putString(ThemePreferenceKeys.KEY_THEME_MODE, mode.name) }
        }

    suspend fun saveUseMaterialYou(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(ThemePreferenceKeys.KEY_USE_MATERIAL_YOU, enabled) }
        }

    suspend fun saveUseOledBlack(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(ThemePreferenceKeys.KEY_USE_OLED_BLACK, enabled) }
        }

    suspend fun saveCustomTheme(settings: CustomThemeSettings) =
        withContext(Dispatchers.IO) {
            prefs.edit {
                settings.lightColor?.let { putInt(ThemePreferenceKeys.KEY_CUSTOM_LIGHT_COLOR, it) }
                    ?: remove(ThemePreferenceKeys.KEY_CUSTOM_LIGHT_COLOR)
                settings.darkColor?.let { putInt(ThemePreferenceKeys.KEY_CUSTOM_DARK_COLOR, it) }
                    ?: remove(ThemePreferenceKeys.KEY_CUSTOM_DARK_COLOR)
            }
        }

    suspend fun saveRecentColors(colors: List<Int>) =
        withContext(Dispatchers.IO) {
            prefs.edit { putString(ThemePreferenceKeys.KEY_RECENT_COLORS, colors.joinToString(",")) }
        }

    suspend fun saveArtworkNoteShows(count: Int) =
        withContext(Dispatchers.IO) {
            prefs.edit { putInt(ThemePreferenceKeys.KEY_ARTWORK_NOTE_SHOWS, count) }
        }

    suspend fun saveUseArtworkColors(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(ThemePreferenceKeys.KEY_USE_ARTWORK_COLORS, enabled) }
        }

    suspend fun saveSkipSplashScreen(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(ThemePreferenceKeys.KEY_SKIP_SPLASH_SCREEN, enabled) }
        }
}
