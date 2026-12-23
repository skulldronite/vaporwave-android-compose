package com.vui.vaporwave

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.updateAndGet
import java.util.concurrent.ConcurrentHashMap

/**
 * What the image caches need to know to stay correct when cover art changes.
 *
 * An album's art URI never changes when its cover is edited, so cached thumbnails (in memory and on
 * disk, keyed by URI and size) would keep showing the old cover. Every key therefore carries a
 * [keySuffix] version, and saving new artwork [bump]s it: old entries are never looked up again
 * and fall out of the cache as it evicts. The version is saved, so it also holds across restarts.
 * [version] lets work derived from a cover (its accent colour) start again when it changes.
 *
 * It also remembers which art URIs MediaStore said have no art, so those are not asked again; a bump
 * forgets that too, because the cover that was just saved may be the first one.
 */
internal object ArtworkCache {
    private const val FILE = "vaporwave_artwork_cache"
    private const val KEY_VERSION = "version"

    private val missing: MutableSet<String> = ConcurrentHashMap.newKeySet()
    private var prefs: SharedPreferences? = null

    private val _version = MutableStateFlow(0)

    /** Changes every time cover art is saved. */
    val version: StateFlow<Int> = _version.asStateFlow()

    /** Appended to every image cache key. */
    val keySuffix: String get() = "#v${_version.value}"

    fun load(context: Context) = attach(context.getSharedPreferences(FILE, Context.MODE_PRIVATE))

    fun attach(preferences: SharedPreferences) {
        prefs = preferences
        _version.value = preferences.getInt(KEY_VERSION, 0)
    }

    /** Call after cover art was written: every image cached so far is treated as out of date. */
    fun bump() {
        val next = _version.updateAndGet { it + 1 }
        missing.clear()
        prefs?.edit { putInt(KEY_VERSION, next) }
    }

    fun isKnownMissing(uri: String) = uri in missing

    fun markMissing(uri: String) {
        missing.add(uri)
    }
}
