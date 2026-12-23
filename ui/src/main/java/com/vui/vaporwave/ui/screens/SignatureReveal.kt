package com.vui.vaporwave.ui.screens

import android.graphics.Path
import android.graphics.PathMeasure
import androidx.compose.runtime.Stable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.unit.dp
import kotlin.math.min

// A real tube's glow falls off smoothly around it; stacking widening, fading passes approximates
// that without a real blur (BlurMaskFilter needs a software layer, RenderEffect is API 31+ and
// this app's minSdk is 29).
private val GlowLayers = listOf(36.dp to 0.05f, 26.dp to 0.09f, 18.dp to 0.16f, 11.dp to 0.26f)

/** Owns the reusable drawing buffers for the splash; drawing reads animation state only once per frame. */
@Stable
internal class SignatureReveal {
    private val revealed = Path()
    private val revealedPath = revealed.asComposePath()
    private val measure = PathMeasure()

    fun DrawScope.draw(
        signature: SignaturePath?,
        progress: Float,
        glowAmount: Float,
        tubeBrush: Brush,
        glowBrush: Brush,
    ) {
        val source = signature ?: return
        val revealLength = source.totalLength * progress
        if (revealLength <= 0f) return

        // Walk each letter's contour in order, taking it whole once the reveal has passed it and
        // stopping mid-letter on the one being traced -- it reads as written left to right.
        revealed.rewind()
        source.measureWith(measure)
        var remaining = revealLength
        var contourIndex = 0
        do {
            val length = source.contourLength(contourIndex) ?: measure.length
            if (remaining <= 0f) break
            val take = min(remaining, length)
            measure.getSegment(0f, take, revealed, true)
            remaining -= take
            contourIndex++
        } while (measure.nextContour())

        // The path was fitted to the canvas as it was then; if the canvas has since changed size
        // (rotation during the splash), scale it to fit the new one.
        val fit = min(size.width / source.width, size.height / source.height)
        withTransform({
            translate((size.width - source.width * fit) / 2f, (size.height - source.height * fit) / 2f)
            scale(fit, fit, pivot = Offset.Zero)
        }) {
            for ((width, alpha) in GlowLayers) {
                drawPath(
                    path = revealedPath,
                    brush = glowBrush,
                    alpha = alpha * glowAmount,
                    style = Stroke(width = width.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
                )
            }
            // The tube's own colour.
            drawPath(
                path = revealedPath,
                brush = tubeBrush,
                alpha = glowAmount,
                style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
            // A near-white hot core, like the glowing glass itself seen through the colour.
            drawPath(
                path = revealedPath,
                color = Color.White,
                alpha = 0.8f * glowAmount,
                style = Stroke(width = 1.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
