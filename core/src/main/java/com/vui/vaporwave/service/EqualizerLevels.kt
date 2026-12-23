package com.vui.vaporwave.service

private const val MILLIBELS_PER_DECIBEL = 100f

/**
 * The band levels, in millibels, to give the device's equalizer for gains in decibels from the UI.
 * Each is clamped to the range the equalizer reports, and only bands the device really has (and
 * the UI sent a gain for) are returned.
 */
internal fun equalizerLevels(
    gainsDb: FloatArray,
    bandCount: Int,
    minLevel: Int,
    maxLevel: Int,
): List<Int> =
    (
        0 until
            minOf(gainsDb.size, bandCount)
    ).map { band ->
        ((gainsDb[band].takeIf(Float::isFinite) ?: 0f) * MILLIBELS_PER_DECIBEL).toInt().coerceIn(minLevel, maxLevel)
    }
