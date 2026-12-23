package com.vui.vaporwave.ui.playback

import kotlin.math.abs

/** The speed (and pitch) of the vaporwave "slowed" preset. */
const val SLOWED_SPEED = 0.85f

/** The speed (and pitch) of the nightcore preset. */
const val NIGHTCORE_SPEED = 1.25f

/** What the speed and pitch sliders offer. */
val SPEED_SLIDER_RANGE = 0.5f..2.0f
val PITCH_SLIDER_RANGE = 0.5f..1.5f

/** What the audio engine accepts; anything outside is clamped (a preset or restored value may be). */
internal val ENGINE_SPEED_RANGE = 0.25f..2.5f
internal val ENGINE_PITCH_RANGE = 0.5f..2.0f

/**
 * Tolerant float comparison for playback speed/pitch, which can drift by an ULP or two
 * from slider step accumulation or serialization through the media session.
 */
fun Float.approxEquals(
    other: Float,
    epsilon: Float = 0.01f,
) = abs(this - other) < epsilon
