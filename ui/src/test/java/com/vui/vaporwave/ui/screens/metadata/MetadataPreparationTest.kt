package com.vui.vaporwave.ui.screens.metadata

import android.graphics.Bitmap
import com.vui.vaporwave.data.tagging.MetadataPreparation
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.MetadataEditTarget
import com.vui.vaporwave.model.track
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

class MetadataPreparationTest {
    private val artwork = mockk<Bitmap>()
    private val form = MetadataFormState(MetadataEditTarget.Track(track(1L)), ExtendedTrackMetadata())

    @Test
    fun aRejectedEncodingNeverBecomesAnArtworkReplacement() =
        runTest {
            form.croppedArtwork = artwork
            every { artwork.compress(any(), any(), any()) } returns false
            val result = form.prepareForSave()
            assertTrue(result is MetadataPreparation.Failed)
            assertTrue((result as MetadataPreparation.Failed).cause is IOException)
        }

    @Test
    fun anEmptyEncodingIsAlsoRejected() =
        runTest {
            form.croppedArtwork = artwork
            every { artwork.compress(any(), any(), any()) } returns true
            assertTrue(form.prepareForSave() is MetadataPreparation.Failed)
        }

    @Test
    fun aRecycledBitmapProducesAnEditableError() =
        runTest {
            val error = IllegalStateException("recycled bitmap")
            form.croppedArtwork = artwork
            every { artwork.compress(any(), any(), any()) } throws error
            val result = form.prepareForSave() as MetadataPreparation.Failed
            assertTrue(generateSequence(result.cause) { it.cause }.any { it === error })
        }

    @Test
    fun anEncodingAllocationFailureProducesAnEditableError() =
        runTest {
            val error = OutOfMemoryError("encoding")
            form.croppedArtwork = artwork
            every { artwork.compress(any(), any(), any()) } throws error
            val result = form.prepareForSave() as MetadataPreparation.Failed
            assertTrue(generateSequence(result.cause) { it.cause }.any { it === error })
        }

    @Test
    fun cancellationStillCancelsPreparation() =
        runTest {
            val error = CancellationException("editor closed")
            form.croppedArtwork = artwork
            every { artwork.compress(any(), any(), any()) } throws error
            val thrown = runCatching { form.prepareForSave() }.exceptionOrNull()
            assertTrue(thrown is CancellationException)
            assertTrue(generateSequence(thrown) { it.cause }.any { it === error })
        }

    @Test
    fun textEditsWithoutNewArtworkAreReadyToSave() =
        runTest {
            form.title = "Updated title"
            val result = form.prepareForSave() as MetadataPreparation.Ready
            assertEquals("Updated title", result.fields.title)
            assertEquals(null, result.fields.artworkJpeg)
        }
}
