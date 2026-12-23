package com.vui.vaporwave.ui.screens

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PathMeasure
import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.runtime.Immutable

/** The traced outline of the word, fitted and centred in its canvas, with each letter's length measured up front. */
@Immutable
internal class SignaturePath(
    private val path: Path,
    private val contourLengths: List<Float>,
    val totalLength: Float,
    /** The canvas size this was fitted to; used to rescale if the canvas later changes size. */
    val width: Float,
    val height: Float,
) {
    /** Points [measure] at the outline, which it only reads. */
    fun measureWith(measure: PathMeasure) = measure.setPath(path, false)

    /** The length of the contour at [index], or null past the last measured one. */
    fun contourLength(index: Int): Float? = contourLengths.getOrNull(index)
}

private const val CAPITAL_SCALE = 1.05f
private const val TILT_DEGREES = -15f
private const val FIT_WIDTH_FRACTION = 0.82f
private const val FIT_HEIGHT_FRACTION = 0.7f

// The glyph outlines are vectors that are scaled to fit anyway, so this only sets the units they are measured in.
private const val TEXT_SIZE_PX = 200f

/**
 * Builds "Vaporwave" as one path of outlines, fitted and centred in a [width] x [height] canvas. Heavy enough
 * (font glyph outlines and path maths) to belong off the main thread.
 *
 * A real signature's capital is bigger than the letters after it, so the "V" is its own path at a
 * larger size sharing the baseline, and the rest is shifted over by the V's advance width. (The V
 * was once cut out of the full word with a boolean path op instead; that scrambled the contour
 * order and the reveal stopped tracing left to right.)
 */
internal fun buildSignaturePath(
    typeface: Typeface?,
    width: Int,
    height: Int,
): SignaturePath {
    val paint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = TEXT_SIZE_PX
        }
    val capitalPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.typeface = typeface
            textSize = TEXT_SIZE_PX * CAPITAL_SCALE
        }

    val capitalPath = Path()
    capitalPaint.getTextPath("V", 0, 1, 0f, 0f, capitalPath)
    val capitalAdvance = capitalPaint.measureText("V")

    val restPath = Path()
    paint.getTextPath("aporwave", 0, "aporwave".length, 0f, 0f, restPath)
    restPath.offset(capitalAdvance, 0f)

    // getTextPath puts the first letter's baseline start at the origin; tilting around it makes the
    // word rise away from where it starts, as a hand lifts across a page. The pieces are rotated
    // separately so (0, 0) stays fixed, which the fit-to-width step relies on.
    val rotation = Matrix().apply { setRotate(TILT_DEGREES, 0f, 0f) }
    capitalPath.transform(rotation)
    restPath.transform(rotation)

    // Fit against the lowercase letters' extent, not the capital's: the swash on the "V" loops back
    // out to the left, and sizing against it would shrink the whole word whenever the capital grew.
    val referenceBounds = RectF()
    restPath.computeBounds(referenceBounds, true)
    val path = Path()
    path.addPath(capitalPath)
    path.addPath(restPath)

    // Fitted to the width, but never taller than the canvas allows: on a wide, short screen the
    // tilted word would otherwise run off the top and bottom.
    val fullBounds = RectF()
    path.computeBounds(fullBounds, true)
    val scale =
        minOf(
            (width * FIT_WIDTH_FRACTION) / referenceBounds.right,
            (height * FIT_HEIGHT_FRACTION) / fullBounds.height(),
        )
    path.transform(Matrix().apply { setScale(scale, scale) })

    val bounds = RectF()
    path.computeBounds(bounds, true)
    path.offset((width - bounds.width()) / 2f - bounds.left, (height - bounds.height()) / 2f - bounds.top)

    // Each letter is its own contour; measuring them once lets every frame just slice into this list.
    val lengths = mutableListOf<Float>()
    val measure = PathMeasure(path, false)
    var total = 0f
    do {
        lengths += measure.length
        total += measure.length
    } while (measure.nextContour())

    return SignaturePath(path, lengths, total, width.toFloat(), height.toFloat())
}
