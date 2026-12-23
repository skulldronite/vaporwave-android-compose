package com.vui.vaporwave.data

import android.content.Context
import com.vui.vaporwave.data.prefs.LibraryPreferences
import com.vui.vaporwave.data.prefs.PlaybackPreferences
import com.vui.vaporwave.data.prefs.ThemePreferences

/**
 * The app's data layer, split by responsibility: [scanner] finds the library, [resolver] reads one
 * file, [editor] changes tags and deletes, [lyrics] finds lyrics, and the three preference stores
 * persist settings, the user's library data and playback state.
 */
class MusicRepository(
    context: Context,
) {
    val scanner = LibraryScanner(context)
    val resolver = TrackResolver(context)
    val editor = TrackEditor(context)
    val lyrics = LyricsRepository(context)
    val theme = ThemePreferences(context)
    val library = LibraryPreferences(context)
    val playback = PlaybackPreferences(context)
}
