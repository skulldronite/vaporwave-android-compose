package com.vui.vaporwave.data

import android.content.Context
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import com.vui.vaporwave.mediaAccess

/**
 * The sample rate of the audio at [uri] in hertz, or 0 when it can't be read. [retriever] must
 * already have the file open: Android 12+ reports the rate through it, older versions have no such
 * key and are asked through a [MediaExtractor] instead.
 */
internal fun readSampleRate(
    context: Context,
    uri: Uri,
    retriever: MediaMetadataRetriever,
): Int {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        return retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_SAMPLERATE)?.toIntOrNull() ?: 0
    }
    val extractor = MediaExtractor()
    return try {
        mediaAccess("Read media sample rate") {
            extractor.setDataSource(context, uri, null)
            (0 until extractor.trackCount).firstNotNullOfOrNull { index ->
                val format = extractor.getTrackFormat(index)
                val isAudio = format.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true
                if (isAudio &&
                    format.containsKey(MediaFormat.KEY_SAMPLE_RATE)
                ) {
                    format.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                } else {
                    null
                }
            } ?: 0
        }.getOrDefault(0)
    } finally {
        val _ = runCatching { extractor.release() }
    }
}
