package com.vui.vaporwave.service

import android.content.ContentResolver
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Size
import androidx.annotation.OptIn
import androidx.media3.common.util.BitmapLoader
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.ListenableFuture
import com.google.common.util.concurrent.MoreExecutors
import com.vui.vaporwave.ArtworkCache
import com.vui.vaporwave.completedResult
import java.util.Collections
import java.util.concurrent.Executors

/**
 * Media3's default [BitmapLoader] (used for the system notification's artwork) is built around
 * HTTP(S) URLs. This one loads what the app's artwork URIs really are: a MediaStore item, through
 * [ContentResolver.loadThumbnail] (the same API the in-app thumbnail fetcher uses), or the cover
 * cached as a file for a file opened from outside the library.
 *
 * Each load is a MediaProvider round trip with no bound on latency, and Media3 only attaches artwork
 * to the notification once it resolves. A small cache and [prewarm] let callers that already know
 * which track comes next start the load early, so the bitmap is often ready when Media3 asks.
 * Cache keys carry the [ArtworkCache] version, so a saved cover is not served from the old entry.
 */
@OptIn(UnstableApi::class)
class ContentUriBitmapLoader(
    private val context: Context,
) : BitmapLoader {
    // A couple of worker threads rather than one: a prewarm request for the next track must not
    // queue up behind a still-in-flight load for the track that's merely about to be superseded.
    private val executor = MoreExecutors.listeningDecorator(Executors.newFixedThreadPool(2))

    // Access-ordered and small on purpose: only the current and next tracks' artwork are ever asked for.
    private val cache =
        Collections.synchronizedMap(
            object : LinkedHashMap<String, ListenableFuture<Bitmap>>(MAX_CACHE_ENTRIES, 0.75f, true) {
                override fun removeEldestEntry(
                    eldest: MutableMap.MutableEntry<String, ListenableFuture<Bitmap>>,
                ): Boolean = size > MAX_CACHE_ENTRIES
            },
        )

    override fun decodeBitmap(data: ByteArray): ListenableFuture<Bitmap> =
        executor.submit<Bitmap> {
            decodeSampled { options -> BitmapFactory.decodeByteArray(data, 0, data.size, options) }
        }

    override fun loadBitmap(uri: Uri): ListenableFuture<Bitmap> {
        val key = uri.toString() + ArtworkCache.keySuffix
        // Check and insert under one lock, so two threads asking for the same artwork share a
        // single load instead of both starting one.
        val future =
            synchronized(cache) {
                cache[key]?.let { return it }
                executor.submit<Bitmap> { loadArtwork(uri) }.also { cache[key] = it }
            }
        // A failed load must not poison the cache forever: one transient MediaProvider error would
        // otherwise keep returning that same failure instead of letting a later request try again.
        future.addListener({
            if (!didSucceed(future)) cache.remove(key, future)
        }, MoreExecutors.directExecutor())
        return future
    }

    /** Drops every cached bitmap, e.g. when the service that needed them goes away. */
    fun clear() {
        cache.clear()
    }

    /**
     * Fire-and-forget: starts (or reuses an already in-flight or cached) [loadBitmap] for [uri]
     * purely to warm the cache. A no-op for a null uri (a track with no artwork at all).
     */
    fun prewarm(uri: Uri?) {
        uri?.let { val _ = loadBitmap(it) }
    }

    // loadThumbnail only works for content providers; the cover cached for an opened file is a file: uri.
    private fun loadArtwork(uri: Uri): Bitmap =
        if (uri.scheme == ContentResolver.SCHEME_CONTENT) {
            context.contentResolver.loadThumbnail(uri, Size(THUMBNAIL_PX, THUMBNAIL_PX), null)
        } else {
            decodeSampled { options ->
                context.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, options) }
            }
        }

    // Reads the size first, then decodes at no more than about THUMBNAIL_PX: embedded covers can be 3000px.
    private fun decodeSampled(decode: (BitmapFactory.Options) -> Bitmap?): Bitmap {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        val _ = decode(bounds)
        val options =
            BitmapFactory.Options().apply {
                inSampleSize = sampleSizeFor(bounds.outWidth, bounds.outHeight, THUMBNAIL_PX)
            }
        return decode(options) ?: throw IllegalStateException("Could not decode artwork")
    }

    private fun didSucceed(future: ListenableFuture<Bitmap>): Boolean = future.completedResult()?.getOrNull() != null

    override fun supportsMimeType(mimeType: String): Boolean = true

    private companion object {
        const val MAX_CACHE_ENTRIES = 8
        const val THUMBNAIL_PX = 512
    }
}
