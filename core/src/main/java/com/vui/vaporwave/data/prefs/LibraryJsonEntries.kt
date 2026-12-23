package com.vui.vaporwave.data.prefs

import android.content.SharedPreferences
import android.util.Log
import androidx.core.content.edit
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject

private const val BACKUP_SUFFIX = "_unreadable"

/** Tolerant library decoding with recovery of an unreadable stored list. */
internal class LibraryJsonEntries(
    private val prefs: SharedPreferences,
) {
    /**
     * The JSON list stored under [key], or null if there is none. A value that cannot be parsed at
     * all is moved to a backup key rather than left to be overwritten by the next save, so a bad
     * write never silently costs the user their data.
     */
    fun parseArray(key: String): JSONArray? {
        val raw = prefs.getString(key, null) ?: return null
        return try {
            JSONArray(raw)
        } catch (e: JSONException) {
            Log.d("VaporwaveLibrary", "Backed up unreadable library JSON", e)
            prefs.edit {
                putString(key + BACKUP_SUFFIX, raw)
                remove(key)
            }
            null
        }
    }

    /** Reads the objects of the list under [key]; an entry that cannot be read is skipped, not the whole list. */
    fun <T : Any> read(
        key: String,
        parse: (JSONObject) -> T,
    ): List<T> {
        val array = parseArray(key) ?: return emptyList()
        return (0 until array.length()).mapNotNull { index ->
            try {
                parse(array.getJSONObject(index))
            } catch (_: JSONException) {
                null
            }
        }
    }
}
