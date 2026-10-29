package com.vui.vaporwave.data.prefs

import android.content.Context
import com.vui.vaporwave.model.CustomThemeSettings
import com.vui.vaporwave.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Appearance and start-up settings, persisted in SharedPreferences. */
class ThemePreferences(private val context: Context) {

    // Touching SharedPreferences for the first time reads and parses its XML off disk, so every
    // accessor below is suspending and hops to Dispatchers.IO -- including the writes, whose JSON
    // serialization would otherwise run on whichever thread called them (in practice, the main one).
    private val prefs by lazy {
        context.getSharedPreferences("vaporwave_prefs", Context.MODE_PRIVATE)
    }

    suspend fun hasSeenSwipeHint(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_SEEN_SWIPE_HINT, false)
    }

    suspend fun setSeenSwipeHint() = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_SEEN_SWIPE_HINT, true).apply()
    }

    suspend fun loadUseVaporwaveTheme(): Boolean = withContext(Dispatchers.IO) {
        useVaporwaveThemeSync()
    }

    suspend fun saveUseVaporwaveTheme(useVaporwave: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_USE_VAPORWAVE_THEME, useVaporwave).apply()
    }

    /**
     * Synchronous, non-suspend read -- same reasoning as skipSplashScreenSync below: the theme
     * this app launches in has to be decided at MusicViewModel's own construction (seeding its
     * StateFlow's initial value), which happens before setContent's first composition and well
     * before the ViewModel's usual async settings load would otherwise resolve it. Without this,
     * that first composition briefly rendered the StateFlow's hardcoded compile-time default
     * (Neon on, dark) regardless of what the user actually had saved, showing as a flash of the
     * wrong theme for a frame or two right at launch.
     */
    fun useVaporwaveThemeSync(): Boolean = prefs.getBoolean(KEY_USE_VAPORWAVE_THEME, false)

    // Read-only now -- kept so loadThemeMode()/themeModeSync() can migrate a pre-ThemeMode
    // install's prior dark/light choice instead of everyone landing on SYSTEM the first time
    // this version runs.
    suspend fun loadUseDarkTheme(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_USE_DARK_THEME, true)
    }

    suspend fun loadThemeMode(): ThemeMode = withContext(Dispatchers.IO) {
        themeModeSync()
    }

    /**
     * Synchronous, non-suspend read -- see useVaporwaveThemeSync's doc above for why; same
     * launch-flash reasoning applies here too, and to the same degree (dark/light and Neon
     * on/off are both decided together for that very first frame).
     *
     * Always resolves to a concrete mode, migrating an older pre-ThemeMode install's saved
     * dark/light boolean if that's all that's there -- but a genuinely fresh install (where
     * KEY_USE_DARK_THEME was never written either, not just defaulted) lands on SYSTEM rather
     * than silently inheriting that boolean's own default of "dark."
     */
    fun themeModeSync(): ThemeMode {
        prefs.getString(KEY_THEME_MODE, null)?.let { raw ->
            try {
                return ThemeMode.valueOf(raw)
            } catch (e: IllegalArgumentException) {
                // Fall through to the fresh-install/migration logic below.
            }
        }
        return if (prefs.contains(KEY_USE_DARK_THEME)) {
            if (prefs.getBoolean(KEY_USE_DARK_THEME, true)) ThemeMode.DARK else ThemeMode.LIGHT
        } else {
            ThemeMode.SYSTEM
        }
    }

    suspend fun saveThemeMode(mode: ThemeMode) = withContext(Dispatchers.IO) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    suspend fun loadUseMaterialYou(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_USE_MATERIAL_YOU, false)
    }

    suspend fun saveUseMaterialYou(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_USE_MATERIAL_YOU, enabled).apply()
    }

    suspend fun loadUseOledBlack(): Boolean = withContext(Dispatchers.IO) {
        useOledBlackSync()
    }

    suspend fun saveUseOledBlack(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_USE_OLED_BLACK, enabled).apply()
    }

    // Custom theme colour (separate for light and dark), the recently used colours, and how many
    // times the "Now Playing keeps using album art colours" note has been shown.
    fun loadCustomTheme(): CustomThemeSettings = CustomThemeSettings(
        lightColor = if (prefs.contains(KEY_CUSTOM_LIGHT_COLOR)) prefs.getInt(KEY_CUSTOM_LIGHT_COLOR, 0) else null,
        darkColor = if (prefs.contains(KEY_CUSTOM_DARK_COLOR)) prefs.getInt(KEY_CUSTOM_DARK_COLOR, 0) else null
    )

    fun saveCustomTheme(settings: CustomThemeSettings) {
        prefs.edit().apply {
            settings.lightColor?.let { putInt(KEY_CUSTOM_LIGHT_COLOR, it) } ?: remove(KEY_CUSTOM_LIGHT_COLOR)
            settings.darkColor?.let { putInt(KEY_CUSTOM_DARK_COLOR, it) } ?: remove(KEY_CUSTOM_DARK_COLOR)
        }.apply()
    }

    fun loadRecentColors(): List<Int> = prefs.getString(KEY_RECENT_COLORS, "").orEmpty().split(",").mapNotNull { it.toIntOrNull() }

    fun saveRecentColors(colors: List<Int>) {
        prefs.edit().putString(KEY_RECENT_COLORS, colors.joinToString(",")).apply()
    }

    fun loadArtworkNoteShows(): Int = prefs.getInt(KEY_ARTWORK_NOTE_SHOWS, 0)

    fun saveArtworkNoteShows(count: Int) {
        prefs.edit().putInt(KEY_ARTWORK_NOTE_SHOWS, count).apply()
    }

    // On by default: a fresh install gets the artwork-coloured Now Playing.
    suspend fun loadUseArtworkColors(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_USE_ARTWORK_COLORS, true)
    }

    suspend fun saveUseArtworkColors(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_USE_ARTWORK_COLORS, enabled).apply()
    }

    /** Synchronous, non-suspend read -- see useVaporwaveThemeSync's doc for why (used by
     *  MainActivity to compute the launch window background before Compose runs). */
    fun useOledBlackSync(): Boolean = prefs.getBoolean(KEY_USE_OLED_BLACK, false)

    suspend fun loadSkipSplashScreen(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_SKIP_SPLASH_SCREEN, false)
    }

    suspend fun saveSkipSplashScreen(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit().putBoolean(KEY_SKIP_SPLASH_SCREEN, enabled).apply()
    }

    /**
     * Synchronous, non-suspend read -- MainActivity needs this decided before its very first
     * composition (to seed showSplash's initial value), which is earlier than the ViewModel's
     * own async settings load would otherwise resolve it. SharedPreferences is safe to read
     * synchronously like this (already memory-cached by the time this runs).
     */
    fun skipSplashScreenSync(): Boolean = prefs.getBoolean(KEY_SKIP_SPLASH_SCREEN, false)

    private companion object {
        private const val KEY_SEEN_SWIPE_HINT = "seen_swipe_hint"
        private const val KEY_USE_VAPORWAVE_THEME = "use_vaporwave_theme"
        private const val KEY_USE_DARK_THEME = "use_dark_theme"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_USE_MATERIAL_YOU = "use_material_you"
        private const val KEY_USE_OLED_BLACK = "use_oled_black"
        private const val KEY_SKIP_SPLASH_SCREEN = "skip_splash_screen"
        private const val KEY_CUSTOM_LIGHT_COLOR = "custom_theme_light_color"
        private const val KEY_CUSTOM_DARK_COLOR = "custom_theme_dark_color"
        private const val KEY_RECENT_COLORS = "recent_theme_colors"
        private const val KEY_ARTWORK_NOTE_SHOWS = "artwork_colors_note_shows"
        private const val KEY_USE_ARTWORK_COLORS = "use_artwork_colors"
    }
}
