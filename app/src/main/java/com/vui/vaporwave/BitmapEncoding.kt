package com.vui.vaporwave

import android.graphics.Bitmap
import java.io.ByteArrayOutputStream
import java.io.IOException

/** Encoding failure must never become an empty image in a file or cache. Ownership stays with the caller. */
internal fun Bitmap.encodeJpeg(quality: Int): ByteArray =
    ByteArrayOutputStream().use { out ->
        val encoded = compress(Bitmap.CompressFormat.JPEG, quality, out)
        if (!encoded || out.size() == 0) throw IOException("Could not encode the selected artwork")
        out.toByteArray()
    }
