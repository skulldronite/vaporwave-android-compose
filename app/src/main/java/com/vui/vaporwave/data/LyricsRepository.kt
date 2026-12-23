package com.vui.vaporwave.data

import android.content.Context
import android.net.Uri
import android.os.Environment
import android.provider.DocumentsContract
import androidx.core.content.edit
import androidx.core.net.toUri
import com.vui.vaporwave.data.lyrics.LrcLocations
import com.vui.vaporwave.data.lyrics.LrcParser
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricLine
import com.vui.vaporwave.model.LyricsResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val CACHE_ENTRIES = 32

/**
 * Finds lyrics for a track: a sibling .lrc file (three access strategies) or lyrics embedded in the file's own tags.
 */
class LyricsRepository(
    private val context: Context,
) {
    // Touching SharedPreferences for the first time reads and parses its XML off disk, so every
    // accessor below is suspending and hops to Dispatchers.IO -- including the writes, whose JSON
    // serialization would otherwise run on whichever thread called them (in practice, the main one).
    private val prefs by lazy {
        context.getSharedPreferences("vaporwave_prefs", Context.MODE_PRIVATE)
    }

    /** A remembered answer; [result] is null for "this track has no lyrics", which is worth remembering too. */
    private class CachedLyrics(
        val result: LyricsResult?,
    )

    /** The file could not be opened right now: unlike "no lyrics", that answer is not worth remembering. */
    private val files = LyricsFileAccess(context)

    private val mediaStore = LyricsMediaStore(context, files)

    // Looking for lyrics touches the disk and MediaProvider, and most tracks have none, so the
    // answer (including "none") is kept for the tracks played lately. Cleared when a rescan or a
    // new lyrics folder grant could change it.
    private val cache =
        object : LinkedHashMap<Uri, CachedLyrics>(CACHE_ENTRIES, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<Uri, CachedLyrics>): Boolean =
                size > CACHE_ENTRIES
        }

    // .lrc paths already handed to the media scanner this process, so a track isn't scanned twice.
    private var cacheGeneration = 0L

    fun clearCache() {
        synchronized(cache) {
            cacheGeneration++
            cache.clear()
        }
        mediaStore.clearScannedPaths()
    }

    /**
     * Synced lyrics from a sibling .lrc file take priority; if none is found, falls back to
     * lyrics embedded in the track's own tags (ID3 USLT / FLAC Vorbis comment / MP4 ©lyr -- see
     * the `data.lyrics` readers), which are shown synced when they carry timestamps. Null means
     * neither exists.
     *
     * The .lrc lookup has three fallbacks in order, each only reached if the previous found nothing:
     * 1. A direct java.io.File read (works on plenty of devices, e.g. plain Android 12+ with
     *    READ_MEDIA_AUDIO).
     * 2. MediaProvider (query MediaStore.Files by exact path and open the content:// Uri it gives
     *    back, scanning the file in first if it wasn't indexed). MediaStore.Files is the generic
     *    files collection, not covered by READ_MEDIA_AUDIO, so on some devices opening the Uri
     *    throws SecurityException -- this is opportunistic and does nothing when blocked.
     * 3. A user-granted SAF folder (see [saveLyricsTreeUri]), addressing the file directly by
     *    its path. The only one guaranteed to work under scoped storage for a non-owned,
     *    non-audio file.
     */
    suspend fun fetchLyrics(track: AudioTrack): LyricsResult? =
        withContext(Dispatchers.IO) {
            val uri = track.contentUri ?: return@withContext null
            val generation =
                synchronized(cache) {
                    cache[uri]?.let { return@withContext it.result }
                    cacheGeneration
                }

            val result =
                try {
                    findLyrics(track, uri)
                } catch (_: LyricsLookupFailed) {
                    return@withContext null
                }
            synchronized(cache) {
                if (cacheGeneration == generation) cache[uri] = CachedLyrics(result)
            }
            result
        }

    private suspend fun findLyrics(
        track: AudioTrack,
        uri: Uri,
    ): LyricsResult? {
        val sidecar = fetchSyncedLyrics(uri)
        return if (sidecar != null) {
            LyricsResult.Synced(sidecar)
        } else {
            files.readEmbedded(uri, track.formatBadge)?.let(::embeddedResult)
        }
    }

    // Some taggers store a whole .lrc file in the lyrics field.
    private fun embeddedResult(embedded: String): LyricsResult {
        val synced = LrcParser.parse(embedded)
        return if (synced.isNotEmpty()) LyricsResult.Synced(synced) else LyricsResult.Plain(embedded)
    }

    private suspend fun fetchSyncedLyrics(uri: Uri): List<LyricLine>? {
        val filePath = context.resolveFilePath(uri) ?: return null
        val lrcPath = LrcLocations.lrcPathFor(filePath)

        val lrcText = files.readSidecar(lrcPath) ?: mediaStore.read(lrcPath) ?: readLrcViaSafTree(lrcPath)
        return lrcText?.let { text -> LrcParser.parse(text).takeIf { it.isNotEmpty() } }
    }

    /** Opens the .lrc at exactly [lrcPath] inside the folder the user granted, if there is one. */

    private fun readLrcViaSafTree(lrcPath: String): String? {
        val treeUri = prefs.getString(KEY_LYRICS_TREE_URI, null)?.toUri()
        val documentId = treeUri?.let { safDocumentId(it, lrcPath) }
        return if (treeUri == null || documentId == null) {
            null
        } else {
            files.readText(DocumentsContract.buildDocumentUriUsingTree(treeUri, documentId))
        }
    }

    private fun safDocumentId(
        treeUri: Uri,
        lrcPath: String,
    ): String? {
        val treeDocumentId =
            try {
                DocumentsContract.getTreeDocumentId(treeUri)
            } catch (_: IllegalArgumentException) {
                null
            }
        val primaryRoot = Environment.getExternalStorageDirectory().absolutePath
        return treeDocumentId?.let { LrcLocations.safDocumentId(it, primaryRoot, lrcPath) }
    }

    /** Null when the user has never granted a folder for lyrics access. */
    suspend fun loadLyricsTreeUri(): Uri? =
        withContext(Dispatchers.IO) {
            prefs.getString(KEY_LYRICS_TREE_URI, null)?.toUri()
        }

    suspend fun saveLyricsTreeUri(uri: Uri) =
        withContext(Dispatchers.IO) {
            prefs.edit { putString(KEY_LYRICS_TREE_URI, uri.toString()) }
            clearCache()
        }

    private companion object {
        private const val KEY_LYRICS_TREE_URI = "lyrics_tree_uri"
    }
}
