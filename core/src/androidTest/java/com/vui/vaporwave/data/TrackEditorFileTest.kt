package com.vui.vaporwave.data

import android.content.Context
import android.net.Uri
import androidx.test.core.app.ApplicationProvider
import com.vui.vaporwave.data.tagging.AudioTagWriter
import com.vui.vaporwave.data.tagging.MetadataFields
import com.vui.vaporwave.data.tagging.TagSaveResult
import com.vui.vaporwave.model.AudioTrack
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Uses real descriptors to catch close-before-sync and descriptor ownership regressions. */
class TrackEditorFileTest {
    @Test
    fun metadataCanBeSavedAndReopenedWithRealFileDescriptors() =
        runBlocking {
            val context = ApplicationProvider.getApplicationContext<Context>()
            val file = File.createTempFile("metadata-save-", ".wav", context.cacheDir)
            try {
                val pcm = ByteArray(16) { it.toByte() }
                val header =
                    ByteBuffer
                        .allocate(44)
                        .order(ByteOrder.LITTLE_ENDIAN)
                        .apply {
                            put("RIFF".toByteArray()).putInt(36 + pcm.size).put("WAVEfmt ".toByteArray())
                            putInt(16)
                                .putShort(1)
                                .putShort(1)
                                .putInt(8000)
                                .putInt(16000)
                            putShort(2).putShort(16).put("data".toByteArray()).putInt(pcm.size)
                        }.array()
                file.writeBytes(header + pcm)
                val track =
                    AudioTrack(1L, "Original", "Artist", "Album", 1L, Uri.fromFile(file), mimeType = "audio/wav")
                val editor = TrackEditor(context)
                val first = MetadataFields("First", "Artist", "Album", "", "", "", 0, 0)
                var expected = AudioTagWriter.rewrite(file.readBytes(), "WAV", first)
                assertEquals(TagSaveResult.Success, editor.saveTrackMetadata(track, first))
                assertArrayEquals(expected, file.readBytes())
                val second = first.copy(title = "Second")
                expected = AudioTagWriter.rewrite(expected, "WAV", second)
                assertEquals(TagSaveResult.Success, editor.saveTrackMetadata(track, second))
                assertArrayEquals(expected, file.readBytes())
            } finally {
                file.delete()
            }
        }
}
