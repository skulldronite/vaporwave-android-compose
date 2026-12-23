package com.vui.vaporwave.ui.components

import android.graphics.Bitmap
import androidx.compose.ui.geometry.Offset
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class CropperTransformTest {
    private fun bitmap(
        width: Int,
        height: Int,
    ) = mockk<Bitmap> {
        every { this@mockk.width } returns width
        every { this@mockk.height } returns height
    }

    @Test
    fun landscapeImageCannotPanPastItsEdgesOrExposeVerticalSpace() {
        val transform = CropperTransform(bitmap(400, 200))
        transform.resize(100f)

        transform.move(Offset(100f, -100f), 1f)

        assertEquals(50f, transform.offset.x, 0f)
        assertEquals(0f, transform.offset.y, 0f)
    }

    @Test
    fun zoomingOutClampsThePreviouslyPannedImageBackIntoTheViewport() {
        val transform = CropperTransform(bitmap(400, 200))
        transform.resize(100f)
        transform.move(Offset(1000f, 1000f), 6f)

        transform.move(Offset.Zero, 0.1f)

        assertEquals(1f, transform.zoom, 0f)
        assertEquals(50f, transform.offset.x, 0f)
        assertEquals(0f, transform.offset.y, 0f)
    }

    @Test
    fun resizingTheViewportReclampsTheOffset() {
        val transform = CropperTransform(bitmap(200, 400))
        transform.resize(100f)
        transform.move(Offset(0f, 50f), 1f)

        transform.resize(50f)

        assertEquals(Offset(0f, 25f), transform.offset)
    }
}
