package com.vui.vaporwave.ui.screens.library

import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.widget.Toast
import com.vui.vaporwave.model.AudioTrack

/** Hands the track's own file off to whatever the user picks from the system share sheet. */
fun shareTrack(
    context: Context,
    track: AudioTrack,
) {
    val uri = track.contentUri ?: return
    // A file opened from a file manager can arrive as file://, which Android refuses to let out of the app
    // (FileUriExposedException), and the app has nothing of its own that could serve it.
    if (uri.scheme != ContentResolver.SCHEME_CONTENT) {
        Toast.makeText(context, "This file can't be shared from here.", Toast.LENGTH_SHORT).show()
        return
    }
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = track.mimeType ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, track.title))
}
