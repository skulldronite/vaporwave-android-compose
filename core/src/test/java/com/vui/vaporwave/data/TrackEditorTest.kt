package com.vui.vaporwave.data

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import com.vui.vaporwave.model.track
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackEditorTest {
    private val resolver = mockk<ContentResolver>()
    private val context = mockk<Context> { every { contentResolver } returns resolver }
    private val uri = mockk<Uri>()
    private val editor = TrackEditor(context)

    @Test
    fun deletingNoRowsReportsFailure() =
        runTest {
            every { resolver.delete(uri, null, null) } returns 0
            val result = editor.deleteTrack(track(1L).copy(contentUri = uri))
            assertTrue(result is TrackDeleteResult.Failure)
        }

    @Test
    fun deletingARowReportsSuccess() =
        runTest {
            every { resolver.delete(uri, null, null) } returns 1
            assertEquals(TrackDeleteResult.Success, editor.deleteTrack(track(1L).copy(contentUri = uri)))
        }
}
