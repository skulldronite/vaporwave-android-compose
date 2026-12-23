package com.vui.vaporwave.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.util.Log
import com.vui.vaporwave.mediaAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.max

// A photo picked for artwork is far larger than the square it ends up as; decoding it at full
// resolution (a 50MP camera shot is ~200MB as a bitmap) can exhaust memory.
private const val MAX_SOURCE_EDGE_PX = 2048

/**
 * Decodes the picked image for cropping, downsampled so its longer edge is at most
 * [MAX_SOURCE_EDGE_PX], with its EXIF rotation applied. Null if it can't be read or decoded.
 */
internal suspend fun loadCropperBitmap(
    context: Context,
    uri: Uri,
): Bitmap? =
    withContext(Dispatchers.IO) {
        try {
            mediaAccess("Decode artwork for cropping") {
                val source = ImageDecoder.createSource(context.contentResolver, uri)
                ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                    val longEdge = max(info.size.width, info.size.height)
                    if (longEdge > MAX_SOURCE_EDGE_PX) {
                        val scale = MAX_SOURCE_EDGE_PX.toFloat() / longEdge
                        decoder.setTargetSize(
                            (info.size.width * scale).toInt().coerceAtLeast(1),
                            (info.size.height * scale).toInt().coerceAtLeast(1),
                        )
                    }
                    // The crop reads pixels back out of the bitmap, which a hardware bitmap doesn't allow.
                    decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                }
            }.getOrNull()
        } catch (error: OutOfMemoryError) {
            Log.d("VaporwaveCropper", "Insufficient memory for artwork decoding", error)
            null
        }
    }
