package com.vui.vaporwave.data

import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import com.vui.vaporwave.mediaAccess

/**
 * The real on-disk path behind a track's content Uri, via MediaStore's (deprecated but still
 * functional) DATA column. Only resolvable for MediaStore-scanned tracks -- externally opened
 * files (SAF) have no on-disk path the app is given direct access to, just the content Uri
 * itself.
 */
internal fun Context.resolveFilePath(uri: Uri): String? {
    if (uri.scheme != "content") return null
    return mediaAccess("Resolve media file path") {
        contentResolver
            .query(
                uri,
                arrayOf(MediaStore.Audio.Media.DATA),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
    }.getOrNull()
}
