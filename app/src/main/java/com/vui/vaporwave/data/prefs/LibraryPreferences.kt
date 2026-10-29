package com.vui.vaporwave.data.prefs

import android.content.Context
import androidx.core.content.edit
import androidx.core.net.toUri
import com.vui.vaporwave.model.PlayStat
import com.vui.vaporwave.model.Playlist
import com.vui.vaporwave.model.RecentAudioEntry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

/** The user's own library data: favourites, playlists, play statistics, search history and recently opened files. */
class LibraryPreferences(private val context: Context) {

    // Touching SharedPreferences for the first time reads and parses its XML off disk, so every
    // accessor below is suspending and hops to Dispatchers.IO -- including the writes, whose JSON
    // serialization would otherwise run on whichever thread called them (in practice, the main one).
    private val prefs by lazy {
        context.getSharedPreferences("vaporwave_prefs", Context.MODE_PRIVATE)
    }

    suspend fun loadFavouriteIds(): Set<Long> = withContext(Dispatchers.IO) {
        val raw = prefs.getStringSet(KEY_FAVOURITE_IDS, emptySet()) ?: emptySet()
        raw.mapNotNullTo(HashSet()) { it.toLongOrNull() }
    }

    suspend fun saveFavouriteIds(ids: Set<Long>) = withContext(Dispatchers.IO) {
        prefs.edit { putStringSet(KEY_FAVOURITE_IDS, ids.mapTo(HashSet()) { it.toString() }) }
    }

    suspend fun loadPlaylists(): List<Playlist> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_PLAYLISTS, null) ?: return@withContext emptyList()
        try {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                val idsArray = obj.getJSONArray("trackIds")
                val trackIds = (0 until idsArray.length()).map { idsArray.getLong(it) }
                // optLong defaults to -1 rather than 0 (a value that could collide with a real
                // track id) when reading a playlist saved before this field existed.
                val artworkTrackId = obj.optLong("artworkTrackId", -1L).takeIf { it != -1L }
                Playlist(id = obj.getLong("id"), name = obj.getString("name"), trackIds = trackIds, artworkTrackId = artworkTrackId)
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun savePlaylists(playlists: List<Playlist>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        playlists.forEach { playlist ->
            val obj = JSONObject()
            obj.put("id", playlist.id)
            obj.put("name", playlist.name)
            val idsArray = JSONArray()
            playlist.trackIds.forEach { idsArray.put(it) }
            obj.put("trackIds", idsArray)
            if (playlist.artworkTrackId != null) {
                obj.put("artworkTrackId", playlist.artworkTrackId)
            }
            array.put(obj)
        }
        prefs.edit { putString(KEY_PLAYLISTS, array.toString()) }
    }

    suspend fun loadPlayStats(): Map<Long, PlayStat> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_PLAY_STATS, null) ?: return@withContext emptyMap()
        try {
            val array = JSONArray(raw)
            (0 until array.length()).associate { i ->
                val obj = array.getJSONObject(i)
                val id = obj.getLong("id")
                id to PlayStat(trackId = id, playCount = obj.getInt("count"), lastPlayedAt = obj.getLong("last"))
            }
        } catch (e: Exception) {
            emptyMap()
        }
    }

    suspend fun savePlayStats(stats: Map<Long, PlayStat>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        stats.values.forEach { stat ->
            val obj = JSONObject()
            obj.put("id", stat.trackId)
            obj.put("count", stat.playCount)
            obj.put("last", stat.lastPlayedAt)
            array.put(obj)
        }
        prefs.edit { putString(KEY_PLAY_STATS, array.toString()) }
    }

    suspend fun loadSearchHistory(): List<String> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_SEARCH_HISTORY, null) ?: return@withContext emptyList()
        try {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getString(it) }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveSearchHistory(queries: List<String>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        queries.forEach { array.put(it) }
        prefs.edit { putString(KEY_SEARCH_HISTORY, array.toString()) }
    }

    suspend fun loadRecentlyOpenedFiles(): List<RecentAudioEntry> = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_RECENT_OPENED_FILES, null) ?: return@withContext emptyList()
        try {
            val array = JSONArray(raw)
            (0 until array.length()).map { i ->
                val obj = array.getJSONObject(i)
                RecentAudioEntry(
                    uri = obj.getString("uri").toUri(),
                    title = obj.getString("title"),
                    openedAtMs = obj.getLong("openedAt"),
                    artworkUri = obj.optString("artworkUri", "").takeIf { it.isNotEmpty() }?.let { it.toUri() },
                    sizeBytes = obj.optLong("sizeBytes", 0L)
                )
            }
        } catch (e: Exception) {
            emptyList()
        }
    }

    suspend fun saveRecentlyOpenedFiles(entries: List<RecentAudioEntry>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        entries.forEach { entry ->
            val obj = JSONObject()
            obj.put("uri", entry.uri.toString())
            obj.put("title", entry.title)
            obj.put("openedAt", entry.openedAtMs)
            obj.put("sizeBytes", entry.sizeBytes)
            if (entry.artworkUri != null) {
                obj.put("artworkUri", entry.artworkUri.toString())
            }
            array.put(obj)
        }
        prefs.edit { putString(KEY_RECENT_OPENED_FILES, array.toString()) }
    }

    private companion object {
        private const val KEY_FAVOURITE_IDS = "favourite_track_ids"
        private const val KEY_PLAYLISTS = "playlists_json"
        private const val KEY_PLAY_STATS = "play_stats_json"
        private const val KEY_RECENT_OPENED_FILES = "recent_opened_files_json"
        private const val KEY_SEARCH_HISTORY = "search_history_json"
    }
}
