package com.vui.vaporwave.service.engine

import android.content.Context
import android.os.Handler
import android.os.ParcelFileDescriptor
import androidx.media3.common.MediaItem
import java.util.concurrent.Executors

internal interface SourceLoader {
    fun open(
        item: MediaItem,
        complete: (Result<EngineSource>) -> Unit,
    )

    fun release()
}

/** Only descriptor opening runs here; all decoding stays on the native decoder thread. */
internal class TrackLoader(
    context: Context,
    private val handler: Handler,
) : SourceLoader {
    private val resolver = context.applicationContext.contentResolver
    private val executor = Executors.newSingleThreadExecutor()

    override fun open(
        item: MediaItem,
        complete: (Result<EngineSource>) -> Unit,
    ) {
        executor.execute {
            val result =
                runCatching {
                    val uri = checkNotNull(item.localConfiguration?.uri) { "Track has no URI" }
                    val mime = item.localConfiguration?.mimeType ?: resolver.getType(uri).orEmpty()
                    checkNotNull(resolver.openAssetFileDescriptor(uri, "r")) { "Track is unavailable" }.use { asset ->
                        EngineSource(
                            fd = asset.parcelFileDescriptor.detachFd(),
                            offset = asset.startOffset,
                            length = asset.declaredLength.coerceAtLeast(0),
                            mime = mime,
                            name = uri.lastPathSegment.orEmpty(),
                        )
                    }
                }
            if (!handler.post { complete(result) }) result.getOrNull()?.closeDescriptor()
        }
    }

    override fun release() {
        executor.shutdown()
    }
}

internal fun EngineSource.closeDescriptor() = ParcelFileDescriptor.adoptFd(fd).close()
