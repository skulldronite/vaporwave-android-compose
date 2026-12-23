package com.vui.vaporwave.data.prefs

import android.content.SharedPreferences
import androidx.core.content.edit

private const val MIGRATED_KEY = "migrated_from_shared_file"

/**
 * Moves the theme settings out of the shared preferences file, where they sat next to the
 * playlists and play history, into their own small one. That file is read on the main thread
 * before the first frame and rewritten whole on every change, so keeping it tiny keeps both cheap.
 *
 * Runs once: [target] is marked as migrated, and the old copies are removed from [legacy] only
 * after the new file has been written to disk.
 */
internal fun migrateThemePreferences(
    legacy: SharedPreferences,
    target: SharedPreferences,
    keys: Collection<String>,
) {
    if (target.contains(MIGRATED_KEY)) return
    val moving = legacy.all.filterKeys { it in keys }
    val editor =
        target.edit().apply {
            for ((key, value) in moving) {
                // A retried migration must not undo settings changed after an earlier failed commit.
                if (target.contains(key)) continue
                when (value) {
                    is Boolean -> putBoolean(key, value)
                    is Int -> putInt(key, value)
                    is Long -> putLong(key, value)
                    is Float -> putFloat(key, value)
                    is String -> putString(key, value)
                }
            }
            putBoolean(MIGRATED_KEY, true)
        }
    if (!editor.commit()) {
        // A failed commit still changes SharedPreferences in memory; allow a later retry.
        target.edit { remove(MIGRATED_KEY) }
        return
    }
    if (moving.isNotEmpty()) {
        legacy.edit { moving.keys.forEach { remove(it) } }
    }
}
