package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.playback.NIGHTCORE_SPEED
import com.vui.vaporwave.ui.playback.SLOWED_SPEED
import com.vui.vaporwave.ui.playback.approxEquals
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

internal fun isNightcoreSpeed(playbackSpeed: Float): Boolean = playbackSpeed.approxEquals(NIGHTCORE_SPEED)

internal fun isSlowedSpeed(playbackSpeed: Float): Boolean = playbackSpeed.approxEquals(SLOWED_SPEED)

/**
 * A 5-bar visualizer, hand-drawn like [VolumeLevelIcon] below rather than Material's static
 * Equalizer glyph -- this one actually animates with playback instead of just changing tint.
 * Bars are bottom-anchored (only their top edge moves), and bar motion speed follows whichever
 * speed mode is active (slower while Slowed, faster while Nightcore). Pausing doesn't freeze the
 * bars mid-motion -- it eases them into a fixed "standby" arch shape (quarter/half/max/half/
 * quarter), and resuming eases back out of it into live motion -- see [standbyBlend] below.
 */
@Composable
internal fun PlaybackVisualizerIcon(
    isPlaying: Boolean,
    playbackSpeed: Float,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val targetSpeedMultiplier =
        when {
            playbackSpeed < 0.99f -> 0.4f
            isNightcoreSpeed(playbackSpeed) -> 1.6f
            else -> 1f
        }
    // Animating the multiplier itself (rather than jumping straight to it) is what makes a mode
    // switch read as the visualizer naturally speeding up or slowing down instead of snapping --
    // the frame loop below always reads its current (in-between) value on every frame.
    val speedMultiplier by animateFloatAsState(
        targetValue = targetSpeedMultiplier,
        animationSpec = tween(durationMillis = 1920, easing = FastOutSlowInEasing),
        label = "visualizerSpeed",
    )
    val phase = remember { mutableFloatStateOf(0f) }
    // 0 = fully live (sine-driven) motion, 1 = fully the fixed standby arch. Not reset on every
    // isPlaying flip -- Animatable.animateTo always eases from whatever value it's currently at,
    // which is what makes both the pause-in and resume-out transitions smooth instead of an
    // instant cut to/from the standby shape.
    val standbyBlend = remember { Animatable(0f) }

    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            launch { standbyBlend.animateTo(0f, animationSpec = tween(STANDBY_BLEND_MS, easing = FastOutSlowInEasing)) }
            var lastFrameTimeNanos = 0L
            while (isActive) {
                withFrameNanos { frameTimeNanos ->
                    if (lastFrameTimeNanos != 0L) {
                        val deltaSeconds = (frameTimeNanos - lastFrameTimeNanos) / NANOS_PER_SECOND
                        // Wrapped: the bars repeat every cycle, and an ever-growing float would slowly lose precision.
                        phase.floatValue =
                            (phase.floatValue + deltaSeconds * speedMultiplier * VISUALIZER_BASE_CYCLES_PER_SECOND) % 1f
                    }
                    lastFrameTimeNanos = frameTimeNanos
                }
            }
        } else {
            // phase itself is simply left alone here (the frame loop above isn't running), so
            // the live shape this eases away from is whatever it last was, not reset to zero.
            standbyBlend.animateTo(1f, animationSpec = tween(STANDBY_BLEND_MS, easing = FastOutSlowInEasing))
        }
    }

    Canvas(modifier = modifier.size(20.dp)) {
        val barCount = 5
        val barWidth = size.width * 0.12f
        val gap = (size.width - barWidth * barCount) / (barCount - 1)
        val minHeightFraction = 0.22f
        val maxHeightFraction = 0.95f
        for (i in 0 until barCount) {
            // Each bar offset by its own slice of a cycle so they undulate across the icon like
            // a real equalizer rather than all bouncing perfectly in sync.
            val cycles = phase.floatValue + i * 0.15f
            val amplitude = abs(sin(cycles * 2f * PI.toFloat()))
            val liveFraction = minHeightFraction + (maxHeightFraction - minHeightFraction) * amplitude
            val heightFraction = liveFraction + (VISUALIZER_STANDBY_FRACTIONS[i] - liveFraction) * standbyBlend.value
            val barHeight = size.height * heightFraction
            val x = i * (barWidth + gap)
            // Bottom-anchored: only the top edge moves with barHeight, the bottom edge always
            // sits flush against the icon's own bottom edge.
            drawRoundRect(
                color = tint,
                topLeft = Offset(x, size.height - barHeight),
                size = Size(barWidth, barHeight),
                cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
            )
        }
    }
}

private const val NANOS_PER_SECOND = 1_000_000_000f
private const val STANDBY_BLEND_MS = 1120
private const val VOLUME_RADIUS_START = 0.14f
private const val VOLUME_RADIUS_STEP = 0.10f
private const val MIN_DRAWN_STROKE = 0.01f
private const val MUTE_MORPH_MS = 380

private const val VISUALIZER_BASE_CYCLES_PER_SECOND = 0.4375f

/** Standby arch shown while paused: 1/3 / 3/4 / max / 3/4 / 1/3, as fractions of the icon's full height. */
private val VISUALIZER_STANDBY_FRACTIONS = listOf(1f / 3f, 0.75f, 1f, 0.75f, 1f / 3f)

/**
 * A speaker glyph with 1, 2, or 3 bars, hand-drawn rather than picked from Material's icon set --
 * none of the built-in volume icons split cleanly into three tiers (VolumeDown/VolumeUp only
 * really give a two-way split). Each bar fades in/out independently on its own
 * [animateFloatAsState], so crossing a threshold (e.g. 30 -> 31%) grows or fades that bar in
 * smoothly instead of the icon just snapping to a different glyph.
 */
@Composable
internal fun VolumeLevelIcon(
    level: Int,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    val bar1Alpha by animateFloatAsState(if (level >= 1) 1f else 0.25f, label = "vol_bar1")
    val bar2Alpha by animateFloatAsState(if (level >= 2) 1f else 0.25f, label = "vol_bar2")
    val bar3Alpha by animateFloatAsState(if (level >= 3) 1f else 0.25f, label = "vol_bar3")
    // 0 = the sound bars, 1 = a muted "X". At zero volume the bars physically morph into the X (and
    // back out again when the volume returns), rather than fading between two different glyphs.
    val muteProgress =
        animateFloatAsState(
            targetValue = if (level == 0) 1f else 0f,
            animationSpec = tween(MUTE_MORPH_MS, easing = FastOutSlowInEasing),
            label = "vol_mute",
        )

    Canvas(modifier = modifier.size(30.dp)) {
        drawVolumeGlyph(tint, muteProgress.value, listOf(bar1Alpha, bar2Alpha, bar3Alpha))
    }
}

private fun DrawScope.drawVolumeGlyph(
    tint: Color,
    muteFraction: Float,
    barAlphas: List<Float>,
) {
    val w = size.width
    val h = size.height

    // The speaker cone: a small square (the driver) merged with a trapezoid (the flare),
    // traced as one closed path -- the classic volume-icon silhouette.
    val cone =
        Path().apply {
            moveTo(w * 0.12f, h * 0.38f)
            lineTo(w * 0.30f, h * 0.38f)
            lineTo(w * 0.46f, h * 0.20f)
            lineTo(w * 0.46f, h * 0.80f)
            lineTo(w * 0.30f, h * 0.62f)
            lineTo(w * 0.12f, h * 0.62f)
            close()
        }
    drawPath(cone, color = tint)

    val m = muteFraction
    val center = Offset(w * 0.46f, h * 0.5f)
    val xCenter = Offset(w * 0.72f, h * 0.5f)
    val strokeWidth = w * 0.05f
    val samples = 18

    // Each bar is a polyline of points along its arc. Morphing is just sliding every point toward
    // its place on the X: the outer bar straightens into one stroke of the X, the middle bar into
    // the other, and the inner bar shrinks to nothing at the X's centre.
    fun arcPoint(
        radius: Float,
        t: Float,
    ): Offset {
        val angle = Math.toRadians((-45.0 + 90.0 * t))
        return Offset(
            center.x + radius * cos(angle).toFloat(),
            center.y + radius * sin(angle).toFloat(),
        )
    }

    fun lerpOffset(
        a: Offset,
        b: Offset,
        f: Float,
    ) = Offset(a.x + (b.x - a.x) * f, a.y + (b.y - a.y) * f)

    // A compact X, about a fifth of the icon across -- roughly the size of a normal "muted" cross.
    val topRight = Offset(w * 0.82f, h * 0.40f)
    val bottomLeft = Offset(w * 0.62f, h * 0.60f)
    val topLeft = Offset(w * 0.62f, h * 0.40f)
    val bottomRight = Offset(w * 0.82f, h * 0.60f)

    for (index in 0..2) {
        val radius = w * (VOLUME_RADIUS_START + index * VOLUME_RADIUS_STEP)
        val path = Path()
        for (i in 0 until samples) {
            val t = i / (samples - 1f)
            val arc = arcPoint(radius, t)
            val target =
                when (index) {
                    2 -> lerpOffset(topRight, bottomLeft, t)
                    1 -> lerpOffset(topLeft, bottomRight, t)
                    else -> xCenter
                }
            val point = lerpOffset(arc, target, m)
            if (i == 0) path.moveTo(point.x, point.y) else path.lineTo(point.x, point.y)
        }
        // The two bars that become the X end up fully opaque; the inner one thins away as it collapses.
        val alpha = if (index == 0) barAlphas[index] else barAlphas[index] + (1f - barAlphas[index]) * m
        val width = if (index == 0) strokeWidth * (1f - m) else strokeWidth
        if (width > MIN_DRAWN_STROKE) {
            drawPath(
                path = path,
                color = tint.copy(alpha = alpha),
                style = Stroke(width = width, cap = StrokeCap.Round, join = StrokeJoin.Round),
            )
        }
    }
}
