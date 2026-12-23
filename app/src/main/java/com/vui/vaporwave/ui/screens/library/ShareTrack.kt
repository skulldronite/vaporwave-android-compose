package com.vui.vaporwave.ui.screens.library

import android.content.Context
import android.content.Intent
import com.vui.vaporwave.model.AudioTrack

/** Hands the track's own file off to whatever the user picks from the system share sheet. */
fun shareTrack(
    context: Context,
    track: AudioTrack,
) {
    val uri = track.contentUri ?: return
    val intent =
        Intent(Intent.ACTION_SEND).apply {
            type = track.mimeType ?: "audio/*"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    context.startActivity(Intent.createChooser(intent, track.title))
}
