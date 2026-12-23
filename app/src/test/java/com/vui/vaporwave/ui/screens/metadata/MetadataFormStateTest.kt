package com.vui.vaporwave.ui.screens.metadata

import android.graphics.Bitmap
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.model.track
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.OutputStream

class MetadataFormStateTest {
    @Test
    fun savingSnapshotsTextBeforeArtworkEncoding() =
        runTest {
            val form = MetadataFormState(MetadataEditTarget.Track(track(1L)), ExtendedTrackMetadata())
            val artwork = mockk<Bitmap>()
            form.title = "Saved title"
            form.croppedArtwork = artwork
            every { artwork.compress(any(), any(), any()) } answers {
                form.title = "Typed during encoding"
                thirdArg<OutputStream>().write(byteArrayOf(1, 2, 3))
                true
            }

            val fields = form.toFields()

            assertEquals("Saved title", fields.title)
            assertArrayEquals(byteArrayOf(1, 2, 3), fields.artworkJpeg)
            assertEquals("Typed during encoding", form.title)
        }
}
