package com.vui.vaporwave.service.engine

import android.content.ContentValues
import android.content.Context
import android.net.Uri
import android.provider.MediaStore
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata

/** Publishes three test tones to MediaStore, recording their URIs so the test can delete them. */
internal fun createTracks(
    context: Context,
    createdUris: MutableList<Uri>,
): List<MediaItem> {
    val file = TestAudio.wav(context.cacheDir)
    return (1..3).map { index ->
        val values =
            ContentValues().apply {
                put(MediaStore.Audio.Media.DISPLAY_NAME, "Vaporwave verification $index.wav")
                put(MediaStore.Audio.Media.MIME_TYPE, "audio/wav")
                put(MediaStore.Audio.Media.RELATIVE_PATH, "Music/VaporwaveVerification")
                put(MediaStore.Audio.Media.IS_PENDING, 1)
            }
        val uri = checkNotNull(context.contentResolver.insert(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, values))
        createdUris += uri
        checkNotNull(context.contentResolver.openOutputStream(uri)).use { output ->
            file.inputStream().use { it.copyTo(output) }
        }
        val published = ContentValues().apply { put(MediaStore.Audio.Media.IS_PENDING, 0) }
        context.contentResolver.update(uri, published, null, null)
        val metadata =
            MediaMetadata
                .Builder()
                .setTitle("Verification $index")
                .setArtist("Test tone")
                .build()
        MediaItem
            .Builder()
            .setUri(uri)
            .setMediaId(checkNotNull(uri.lastPathSegment))
            .setMediaMetadata(metadata)
            .build()
    }
}
