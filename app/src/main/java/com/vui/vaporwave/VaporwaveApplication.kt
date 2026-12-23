package com.vui.vaporwave

import android.app.Application
import android.content.Intent
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.disk.DiskCache
import coil3.disk.directory
import coil3.memory.MemoryCache
import com.vui.vaporwave.service.ContentUriBitmapLoader
import com.vui.vaporwave.service.PlaybackHost

private const val THUMBNAIL_DISK_CACHE_BYTES = 250L * 1024 * 1024

/**
 * Without this, Coil falls back to an implicit default [ImageLoader] with whatever cache sizing
 * it decides on its own. Explicit here instead: a disk cache large enough that album art and
 * other thumbnails decoded once don't need re-decoding from MediaStore on a future cold start,
 * and a memory cache sized deliberately for same-session reuse.
 */
class VaporwaveApplication :
    Application(),
    PlaybackHost,
    SingletonImageLoader.Factory {
    // Shared (not one-per-consumer) so a prewarm kicked off from QueueController (a track tap, a
    // shuffle pick) and the actual load VaporwavePlaybackService's MediaSession triggers for the
    // system notification hit the same cache -- otherwise the prewarm would just populate a
    // cache nothing else ever reads from.
    override val notificationBitmapLoader: ContentUriBitmapLoader by lazy { ContentUriBitmapLoader(this) }

    override fun playerIntent(): Intent =
        Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }

    override fun onCreate() {
        super.onCreate()
        ArtworkCache.load(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader
            .Builder(context)
            .components {
                add(AudioThumbnailKeyer())
                add(AudioThumbnailFetcher.Factory())
            }.memoryCache {
                MemoryCache
                    .Builder()
                    .maxSizePercent(context, percent = 0.25)
                    .build()
            }.diskCache {
                DiskCache
                    .Builder()
                    .directory(cacheDir.resolve("thumbnail_cache"))
                    .maxSizeBytes(THUMBNAIL_DISK_CACHE_BYTES)
                    .build()
            }.build()
}
