package com.vui.vaporwave.data.prefs

import android.content.Context
import androidx.core.content.edit
import com.vui.vaporwave.model.CustomThemeSettings
import com.vui.vaporwave.model.ThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Appearance and start-up settings, persisted in their own small SharedPreferences file (see
 * [migrateThemePreferences] for why they are kept apart from the library data).
 */
class ThemePreferences(
    private val context: Context,
) {
    // Touching SharedPreferences for the first time reads and parses its XML off disk, so the
    // suspending accessors below hop to Dispatchers.IO. The "Sync" reads are for what the very first
    // frame needs (this file is tiny, so that read is cheap), and the custom-colour and note-count
    // helpers use apply(), which writes in the background.
    private val prefs by lazy {
        val themePrefs = context.getSharedPreferences(ThemePreferenceKeys.THEME_FILE, Context.MODE_PRIVATE)
        migrateThemePreferences(
            context.getSharedPreferences(ThemePreferenceKeys.LEGACY_FILE, Context.MODE_PRIVATE),
            themePrefs,
            ThemePreferenceKeys.ALL_KEYS,
        )
        themePrefs
    }

    internal val writes = ThemePreferenceWrites { prefs }

    suspend fun hasSeenSwipeHint(): Boolean =
        withContext(Dispatchers.IO) {
            prefs.getBoolean(ThemePreferenceKeys.KEY_SEEN_SWIPE_HINT, false)
        }

    suspend fun setSeenSwipeHint() =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(ThemePreferenceKeys.KEY_SEEN_SWIPE_HINT, true) }
        }

    /**
     * Synchronous read: the theme this app launches in has to be decided when ThemeSettings is
     * constructed (it seeds the StateFlow's initial value), before the first composition and long
     * before an async load would resolve. Without it, the first frame showed the hard-coded default
     * (Neon on, dark) whatever the user had saved.
     */
    fun useVaporwaveThemeSync(): Boolean = prefs.getBoolean(ThemePreferenceKeys.KEY_USE_VAPORWAVE_THEME, false)

    /**
     * Synchronous read -- see [useVaporwaveThemeSync] for why; dark/light and Neon on/off are decided
     * together for that first frame, and MainActivity uses this for the launch window background.
     *
     * Always resolves to a concrete mode, migrating an older pre-ThemeMode install's saved
     * dark/light boolean if that's all that's there -- but a genuinely fresh install (where
     * ThemePreferenceKeys.KEY_USE_DARK_THEME was never written either, not just defaulted) lands on SYSTEM rather
     * than silently inheriting that boolean's own default of "dark."
     */
    fun themeModeSync(): ThemeMode {
        prefs.getString(ThemePreferenceKeys.KEY_THEME_MODE, null)?.let { raw ->
            try {
                return ThemeMode.valueOf(raw)
            } catch (_: IllegalArgumentException) {
                // Fall through to the fresh-install/migration logic below.
            }
        }
        return if (prefs.contains(ThemePreferenceKeys.KEY_USE_DARK_THEME)) {
            if (prefs.getBoolean(ThemePreferenceKeys.KEY_USE_DARK_THEME, true)) ThemeMode.DARK else ThemeMode.LIGHT
        } else {
            ThemeMode.SYSTEM
        }
    }

    /** Synchronous for the same reason as [useVaporwaveThemeSync]: the first frame must already use it. */
    fun useMaterialYouSync(): Boolean = prefs.getBoolean(ThemePreferenceKeys.KEY_USE_MATERIAL_YOU, false)

    /**
     * Synchronous for the same reason as [useVaporwaveThemeSync]; MainActivity also uses it for the launch window
     * background.
     */
    fun useOledBlackSync(): Boolean = prefs.getBoolean(ThemePreferenceKeys.KEY_USE_OLED_BLACK, false)

    // Custom theme colour (separate for light and dark), the recently used colours, and how many
    // times the "Now Playing keeps using album art colours" note has been shown.
    fun loadCustomTheme(): CustomThemeSettings =
        CustomThemeSettings(
            lightColor =
                if (prefs.contains(
                        ThemePreferenceKeys.KEY_CUSTOM_LIGHT_COLOR,
                    )
                ) {
                    prefs.getInt(ThemePreferenceKeys.KEY_CUSTOM_LIGHT_COLOR, 0)
                } else {
                    null
                },
            darkColor =
                if (prefs.contains(
                        ThemePreferenceKeys.KEY_CUSTOM_DARK_COLOR,
                    )
                ) {
                    prefs.getInt(ThemePreferenceKeys.KEY_CUSTOM_DARK_COLOR, 0)
                } else {
                    null
                },
        )

    fun loadRecentColors(): List<Int> =
        prefs.getString(ThemePreferenceKeys.KEY_RECENT_COLORS, "").orEmpty().split(",").mapNotNull {
            it.toIntOrNull()
        }

    fun loadArtworkNoteShows(): Int = prefs.getInt(ThemePreferenceKeys.KEY_ARTWORK_NOTE_SHOWS, 0)

    // On by default: a fresh install gets the artwork-coloured Now Playing.
    fun useArtworkColorsSync(): Boolean = prefs.getBoolean(ThemePreferenceKeys.KEY_USE_ARTWORK_COLORS, true)

    /** Synchronous: AppRoot needs it before its first composition, to seed whether the splash shows. */
    fun skipSplashScreenSync(): Boolean = prefs.getBoolean(ThemePreferenceKeys.KEY_SKIP_SPLASH_SCREEN, false)
}
