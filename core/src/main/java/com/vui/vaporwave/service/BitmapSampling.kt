package com.vui.vaporwave.service

/**
 * The `inSampleSize` to decode an image of [width] x [height] with so that its longest side stays at
 * least [maxSide]: the largest power of two that does not shrink it below that.
 */
internal fun sampleSizeFor(
    width: Int,
    height: Int,
    maxSide: Int,
): Int {
    require(maxSide > 0) { "Target image size must be positive" }
    val longest = maxOf(width, height)
    var sample = 1
    while (longest / (sample.toLong() * 2) >= maxSide) sample *= 2
    return sample
}
