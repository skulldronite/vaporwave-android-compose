package com.vui.vaporwave.data.prefs

internal object ThemePreferenceKeys {
    const val THEME_FILE = "vaporwave_theme"
    const val LEGACY_FILE = "vaporwave_prefs"

    const val KEY_SEEN_SWIPE_HINT = "seen_swipe_hint"
    const val KEY_USE_VAPORWAVE_THEME = "use_vaporwave_theme"
    const val KEY_USE_DARK_THEME = "use_dark_theme"
    const val KEY_THEME_MODE = "theme_mode"
    const val KEY_USE_MATERIAL_YOU = "use_material_you"
    const val KEY_USE_OLED_BLACK = "use_oled_black"
    const val KEY_SKIP_SPLASH_SCREEN = "skip_splash_screen"
    const val KEY_CUSTOM_LIGHT_COLOR = "custom_theme_light_color"
    const val KEY_CUSTOM_DARK_COLOR = "custom_theme_dark_color"
    const val KEY_RECENT_COLORS = "recent_theme_colors"
    const val KEY_ARTWORK_NOTE_SHOWS = "artwork_colors_note_shows"
    const val KEY_USE_ARTWORK_COLORS = "use_artwork_colors"

    val ALL_KEYS =
        listOf(
            KEY_SEEN_SWIPE_HINT,
            KEY_USE_VAPORWAVE_THEME,
            KEY_USE_DARK_THEME,
            KEY_THEME_MODE,
            KEY_USE_MATERIAL_YOU,
            KEY_USE_OLED_BLACK,
            KEY_SKIP_SPLASH_SCREEN,
            KEY_CUSTOM_LIGHT_COLOR,
            KEY_CUSTOM_DARK_COLOR,
            KEY_RECENT_COLORS,
            KEY_ARTWORK_NOTE_SHOWS,
            KEY_USE_ARTWORK_COLORS,
        )
}
