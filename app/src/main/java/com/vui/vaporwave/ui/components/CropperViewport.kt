package com.vui.vaporwave.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

private const val MAX_ZOOM = 6f

@Stable
internal class CropperTransform(
    val source: Bitmap,
) {
    private val width = source.width.toFloat()
    private val height = source.height.toFloat()

    var zoom by mutableFloatStateOf(1f)
        private set
    var offset by mutableStateOf(Offset.Zero)
        private set
    var cropPx by mutableFloatStateOf(0f)
        private set

    fun resize(pixels: Float) {
        cropPx = pixels
        clamp()
    }

    fun move(
        pan: Offset,
        zoomFactor: Float,
    ) {
        zoom = (zoom * zoomFactor).coerceIn(1f, MAX_ZOOM)
        offset += pan
        clamp()
    }

    private fun clamp() {
        if (cropPx == 0f) return
        val cover = cropPx / min(width, height)
        val maxX = max(0f, (width * cover * zoom - cropPx) / 2f)
        val maxY = max(0f, (height * cover * zoom - cropPx) / 2f)
        offset = Offset(offset.x.coerceIn(-maxX, maxX), offset.y.coerceIn(-maxY, maxY))
    }
}

@Composable
internal fun CropperViewport(
    transform: CropperTransform,
    modifier: Modifier = Modifier,
) {
    BoxWithConstraints(modifier = modifier) {
        val density = LocalDensity.current
        val sideDp = maxWidth.coerceAtMost(maxHeight)
        val sidePx = with(density) { sideDp.toPx() }
        LaunchedEffect(sidePx) {
            transform.resize(sidePx)
        }

        val source = transform.source
        val cover = sidePx / min(source.width, source.height)
        val imgWDp = with(density) { (source.width * cover).toDp() }
        val imgHDp = with(density) { (source.height * cover).toDp() }

        CropperImage(transform, sideDp, imgWDp, imgHDp)

        // A plain border stands in for the circular cropper's ring. No dimmed
        // outside-the-shape overlay is needed here (unlike the circular version, where
        // a square bounding box extends past the visible circle) -- the crop window
        // is itself the whole square that gets kept.
        Box(
            modifier =
                Modifier
                    .size(sideDp)
                    .border(2.dp, Color.White.copy(alpha = 0.85f), RoundedCornerShape(4.dp)),
        )
    }
}

@Composable
private fun CropperImage(
    transform: CropperTransform,
    sideDp: Dp,
    imgWDp: Dp,
    imgHDp: Dp,
) {
    Box(
        modifier =
            Modifier
                .size(sideDp)
                .clipToBounds()
                .background(Color.Black)
                .pointerInput(Unit) {
                    detectTransformGestures { _, pan, gestureZoom, _ ->
                        transform.move(pan, gestureZoom)
                    }
                },
    ) {
        Image(
            bitmap = remember(transform) { transform.source.asImageBitmap() },
            contentDescription = null,
            modifier =
                Modifier
                    // requiredSize: the image is allowed to be larger than the crop
                    // window (the Box would otherwise clamp it and the pan clamp
                    // would let empty space into the frame).
                    .requiredSize(imgWDp, imgHDp)
                    .align(Alignment.Center)
                    .graphicsLayer {
                        scaleX = transform.zoom
                        scaleY = transform.zoom
                        translationX = transform.offset.x
                        translationY = transform.offset.y
                    },
        )
    }
}
