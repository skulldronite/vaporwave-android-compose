package com.vui.vaporwave

import android.content.ContentResolver
import android.graphics.Bitmap
import android.net.Uri
import android.os.CancellationSignal
import android.os.OperationCanceledException
import android.provider.MediaStore
import coil3.ImageLoader
import coil3.decode.DataSource
import coil3.decode.ImageSource
import coil3.disk.DiskCache
import coil3.fetch.FetchResult
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.size.Size
import coil3.size.pxOrElse
import coil3.toAndroidUri
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import okio.Buffer
import okio.FileSystem
import java.io.FileNotFoundException
import kotlin.coroutines.coroutineContext
import android.util.Size as AndroidSize

/**
 * Loads MediaStore thumbnails (album art, or the art inside an audio file) for Coil.
 *
 * Coil 3 matches fetchers against its own [coil3.Uri], not [android.net.Uri], so this is a
 * `Fetcher.Factory<coil3.Uri>`; its default content fetcher would treat the URI as a plain byte
 * stream, but only [ContentResolver.loadThumbnail] knows how to read a thumbnail out of a MediaStore row.
 *
 * Coil only persists a result to the disk cache when the fetcher writes it there itself and returns
 * a source backed by that entry, so this reads and writes [diskCache] explicitly.
 */
class AudioThumbnailFetcher(
    private val contentResolver: ContentResolver,
    private val uri: Uri,
    private val requestedSize: Size,
    private val diskCache: DiskCache?,
) : Fetcher {
    override suspend fun fetch(): FetchResult {
        // Every track points at its album's art row whether or not the album has art, and the only
        // way to find out is to ask MediaProvider; once it has said no, do not ask again on every
        // scroll past that album.
        val uriKey = uri.toString()
        if (ArtworkCache.isKnownMissing(uriKey)) {
            throw FileNotFoundException("No artwork for $uriKey (cached miss)")
        }

        // The caller's requested size, so a 52dp list row decodes a small thumbnail instead of a 512px one.
        val width = requestedSize.width.pxOrElse { DEFAULT_THUMBNAIL_DIMENSION }
        val height = requestedSize.height.pxOrElse { DEFAULT_THUMBNAIL_DIMENSION }
        val cacheKey = "$uri@${width}x$height${ArtworkCache.keySuffix}"

        diskCache?.openSnapshot(cacheKey)?.let { return diskResult(diskCache, it, cacheKey) }

        val bytes = loadJpeg(uriKey, AndroidSize(width, height))

        val stored = diskCache?.let { writeDiskEntry(it, cacheKey, bytes) }
        return stored ?: SourceFetchResult(
            source = ImageSource(source = Buffer().write(bytes), fileSystem = FileSystem.SYSTEM),
            mimeType = "image/jpeg",
            dataSource = DataSource.MEMORY,
        )
    }

    private fun writeDiskEntry(
        cache: DiskCache,
        cacheKey: String,
        bytes: ByteArray,
    ): SourceFetchResult? {
        val editor = cache.openEditor(cacheKey) ?: return null
        return mediaAccess("Persist thumbnail cache entry") {
            cache.fileSystem.write(editor.data) { write(bytes) }
            editor.commitAndOpenSnapshot()?.let { diskResult(cache, it, cacheKey) }
        }.onFailure { editor.abort() }.getOrNull()
    }

    private fun diskResult(
        cache: DiskCache,
        snapshot: DiskCache.Snapshot,
        cacheKey: String,
    ) = SourceFetchResult(
        source =
            ImageSource(
                file = snapshot.data,
                fileSystem = cache.fileSystem,
                diskCacheKey = cacheKey,
                closeable = snapshot,
            ),
        mimeType = "image/jpeg",
        dataSource = DataSource.DISK,
    )

    // loadThumbnail blocks on a MediaProvider call; the signal lets a scrolled-away request stop it.
    private suspend fun loadJpeg(
        uriKey: String,
        size: AndroidSize,
    ): ByteArray {
        val signal = CancellationSignal()
        val cancelOnStop = coroutineContext[Job]?.invokeOnCompletion { if (it != null) signal.cancel() }
        val bitmap =
            try {
                contentResolver.loadThumbnail(uri, size, signal)
            } catch (e: FileNotFoundException) {
                ArtworkCache.markMissing(uriKey)
                throw e
            } catch (e: OperationCanceledException) {
                throw CancellationException("Thumbnail request cancelled", e)
            } finally {
                cancelOnStop?.dispose()
            }
        return try {
            bitmap.encodeJpeg(JPEG_QUALITY)
        } finally {
            bitmap.recycle()
        }
    }

    class Factory : Fetcher.Factory<coil3.Uri> {
        override fun create(
            data: coil3.Uri,
            options: Options,
            imageLoader: ImageLoader,
        ): Fetcher? {
            val androidUri = data.toAndroidUri()
            if (androidUri.scheme != ContentResolver.SCHEME_CONTENT || androidUri.authority != MediaStore.AUTHORITY) {
                return null
            }
            return AudioThumbnailFetcher(
                options.context.contentResolver,
                androidUri,
                options.size,
                imageLoader.diskCache,
            )
        }
    }

    private companion object {
        const val DEFAULT_THUMBNAIL_DIMENSION = 512
        const val JPEG_QUALITY = 90
    }
}
