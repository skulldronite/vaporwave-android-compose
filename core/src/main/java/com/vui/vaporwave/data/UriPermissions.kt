package com.vui.vaporwave.data

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri

/**
 * Keeps read access to [uri] across restarts, so "Recently Opened Audio" can open it again in a
 * later session. Not every provider (nor every uri an ACTION_VIEW supplies) offers a persistable
 * grant; that must never stop the file opening now, so a refusal is ignored.
 */
fun ContentResolver.takeReadAccess(uri: Uri) {
    try {
        takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) {
        // Not persistable: it plays now, it just may not be re-openable after this process dies.
    }
}

/**
 * Gives back the persistable read grants for [uris]. Android keeps only a limited number per app
 * (128 on Android 10) and drops the oldest when it is full -- which would be the lyrics folder's.
 * A uri without a grant is ignored.
 */
fun ContentResolver.releaseReadAccess(uris: List<Uri>) {
    uris.forEach { uri ->
        try {
            releasePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
        } catch (_: SecurityException) {
            // Never granted persistently (or already released): nothing to give back.
        }
    }
}
