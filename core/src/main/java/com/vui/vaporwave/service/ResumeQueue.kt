package com.vui.vaporwave.service

import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.net.URI
import java.net.URISyntaxException
import java.util.Locale

/** One queue item as it is stored for playback resumption: just what is needed to play and show it. */
internal data class SavedItem(
    val mediaId: String,
    val uri: String,
    val title: String?,
    val artist: String?,
    val album: String?,
    val artworkUri: String?,
    val userQueued: Boolean,
)

/** The queue to carry across a restart: [items] in the order they will play, with [index] the one that was playing. */
internal class ResumeSnapshot(
    val items: List<SavedItem>,
    val index: Int,
    val positionMs: Long,
)

/**
 * The slice of a play order that is saved: [indices] into the player's list, and where the playing one is among them.
 */
internal class ResumeWindow(
    val indices: List<Int>,
    val currentPosition: Int,
)

/**
 * Saving and reading the queue for playback resumption (a headset or notification play press after
 * the app was closed). Only a window around the playing item is kept, so a queue that is the whole
 * library costs a few tens of kilobytes, not megabytes, on every save. What is read back is checked
 * as strictly as what came from the network: a bad file means "nothing to resume", never a crash.
 */
internal object ResumeCodec {
    const val MAX_ITEMS = 300
    const val ITEMS_BEFORE_CURRENT = 20
    private const val MAX_FIELD_LENGTH = 2_048
    private const val MAX_SNAPSHOT_LENGTH = 4 * 1024 * 1024
    private const val VERSION = 1

    /** The part of [order] (indices in play order) to save, around [currentIndex]. */
    fun window(
        order: List<Int>,
        currentIndex: Int,
    ): ResumeWindow {
        val current = order.indexOf(currentIndex).coerceAtLeast(0)
        val start = maxOf(0, current - ITEMS_BEFORE_CURRENT)
        val end = minOf(order.size, start + MAX_ITEMS)
        return ResumeWindow(order.subList(start, end), current - start)
    }

    fun encode(snapshot: ResumeSnapshot): String =
        JSONObject()
            .put("v", VERSION)
            .put("index", snapshot.index)
            .put("pos", snapshot.positionMs)
            .put(
                "items",
                JSONArray().apply {
                    snapshot.items.forEach { item ->
                        put(
                            JSONObject()
                                .put("id", item.mediaId)
                                .put("uri", item.uri)
                                .put("t", item.title)
                                .put("a", item.artist)
                                .put("al", item.album)
                                .put("art", item.artworkUri)
                                .put("q", item.userQueued),
                        )
                    }
                },
            ).toString()

    /** The saved queue, or null if [raw] is not one this app wrote (or is damaged in any way). */
    fun decode(raw: String): ResumeSnapshot? =
        try {
            if (raw.length > MAX_SNAPSHOT_LENGTH) return null
            val root = JSONObject(raw)
            val array = root.getJSONArray("items")
            val index = root.getInt("index")
            val position = root.getLong("pos")
            val validQueue = array.length() in 1..MAX_ITEMS && index in 0 until array.length()
            if (root.getInt("v") != VERSION || !validQueue || position < 0) {
                null
            } else {
                val items = (0 until array.length()).map { itemFrom(array.getJSONObject(it)) ?: return null }
                ResumeSnapshot(items, index, position)
            }
        } catch (_: JSONException) {
            null
        }

    private fun itemFrom(json: JSONObject): SavedItem? {
        val mediaId = json.optShort("id")?.takeIf { it.toLongOrNull() != null }
        val uri = json.optShort("uri")?.takeIf(::isLocalMediaUri)
        val artworkUri = json.optShort("art")
        val artworkAllowed = artworkUri == null || isLocalMediaUri(artworkUri)
        return if (mediaId != null && uri != null && artworkAllowed) {
            SavedItem(
                mediaId = mediaId,
                uri = uri,
                title = json.optShort("t"),
                artist = json.optShort("a"),
                album = json.optShort("al"),
                artworkUri = artworkUri,
                userQueued = json.optBoolean("q", false),
            )
        } else {
            null
        }
    }

    private fun isLocalMediaUri(raw: String): Boolean =
        try {
            val uri = URI(raw)
            !uri.isOpaque &&
                when (uri.scheme?.lowercase(Locale.ROOT)) {
                    "content" -> !uri.rawAuthority.isNullOrBlank() && uri.rawUserInfo == null
                    "file" -> uri.rawAuthority.isNullOrEmpty() && uri.rawPath?.startsWith('/') == true
                    else -> false
                }
        } catch (_: URISyntaxException) {
            false
        }

    // Missing optional text is allowed; oversized text makes the whole snapshot invalid.
    private fun JSONObject.optShort(key: String): String? {
        if (isNull(key)) return null
        val value = getString(key)
        if (value.length > MAX_FIELD_LENGTH) throw JSONException("Saved field exceeds limit: $key")
        return value
    }
}
