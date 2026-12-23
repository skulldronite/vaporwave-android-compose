package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.TouchApp
import androidx.compose.material.icons.outlined.Smartphone
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.launch
import kotlin.math.cos
import kotlin.math.sin

private const val SEEK_TURN_DEGREES = 360f
private const val SEEK_SPIN_DURATION_MS = 500

/**
 * A phone glyph with a small hand badge in the corner -- there's no single Material icon for
 * "one-handed mode", so this layers [Icons.Default.TouchApp] over [Icons.Outlined.Smartphone].
 * The outlined variant is a thin stroke tracing just the phone's silhouette (no solid fill), so
 * its bezel reads noticeably thinner than the filled version's solid chrome-thickness edge.
 */
@Composable
internal fun OneHandedModeIcon(
    tint: Color,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier) {
        Icon(
            imageVector = Icons.Outlined.Smartphone,
            contentDescription = "One-handed mode",
            tint = tint,
            modifier = Modifier.fillMaxSize(),
        )
        Icon(
            imageVector = Icons.Default.TouchApp,
            contentDescription = null,
            tint = tint,
            modifier =
                Modifier
                    .size(11.dp)
                    .align(Alignment.BottomEnd),
        )
    }
}

/**
 * The Rewind/Forward 5s control, drawn as two independent layers so only the arrow spins --
 * Material's own Forward5/Replay5 glyphs fuse the arrow and the digit into one path, which would
 * spin the "5" right along with the arrow. [forward] mirrors the arrow horizontally for the
 * rewind direction. Each tap adds one more full turn on top of whatever rotation is already
 * there (never resetting to 0), so the arrow keeps spinning further in the same direction on
 * repeated taps rather than snapping back before turning again.
 */
@Composable
internal fun SeekArrowButton(
    forward: Boolean,
    tint: Color,
    onClick: () -> Unit,
) {
    val rotation = remember { Animatable(0f) }
    // Where the spin is heading, kept apart from where it currently is: a quick second tap adds
    // its turn to the unfinished one, so the arrow always comes to rest upright.
    var targetRotation by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    BouncyIconButton(
        onClick = {
            targetRotation += if (forward) SEEK_TURN_DEGREES else -SEEK_TURN_DEGREES
            scope.launch { rotation.animateTo(targetRotation, tween(SEEK_SPIN_DURATION_MS)) }
            onClick()
        },
        modifier = Modifier.semantics { contentDescription = if (forward) "Forward 5 seconds" else "Rewind 5 seconds" },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Canvas(
                modifier =
                    Modifier
                        .size(24.dp)
                        .graphicsLayer {
                            rotationZ = rotation.value
                            scaleX = if (forward) 1f else -1f
                        },
            ) {
                val strokeWidth = size.minDimension * 0.09f
                val radius = size.minDimension * 0.36f
                val center = Offset(size.width / 2f, size.height / 2f)
                // A ~270 degree arc, open at the bottom-right where the arrowhead sits.
                drawArc(
                    color = tint,
                    startAngle = -225f,
                    sweepAngle = 270f,
                    useCenter = false,
                    topLeft = Offset(center.x - radius, center.y - radius),
                    size = Size(radius * 2, radius * 2),
                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                )
                // Arrowhead at the arc's open end, pointing clockwise.
                val tipAngle = Math.toRadians(45.0)
                val tipX = center.x + radius * cos(tipAngle).toFloat()
                val tipY = center.y + radius * sin(tipAngle).toFloat()
                val headLength = size.minDimension * 0.18f
                val arrowHead =
                    Path().apply {
                        moveTo(tipX, tipY - headLength / 2f)
                        lineTo(tipX + headLength * 0.7f, tipY)
                        lineTo(tipX, tipY + headLength / 2f)
                        close()
                    }
                drawPath(arrowHead, color = tint)
            }
            Text(
                text = "5",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                color = tint,
            )
        }
    }
}

/**
 * Morphs its own glyph between the pause bars and the play triangle rather than crossfading
 * between two separate icons -- the same technique used by Android's own animated play/pause
 * icon. Both shapes are drawn as two 4-point quadrilaterals; because the vertex *count* never
 * changes, lerping each vertex's position between the "bars" layout and the "triangle-half"
 * layout reads as the bars sweeping and merging into the triangle's tip (and back), instead of
 * one shape fading out while another fades in.
 */
@Composable
internal fun MorphingPlayPauseIcon(
    isPlaying: Boolean,
    tint: Color,
    modifier: Modifier = Modifier,
) {
    // t=0 is the pause bars (shown while playing -- tapping pauses), t=1 is the play triangle
    // (shown while paused -- tapping plays). This is the same mapping the plain Icon ternary
    // used before (Pause while isPlaying, PlayArrow otherwise); it's easy to get backwards since
    // the *shape* named "Pause" is the one associated with isPlaying == true, not false.
    val morphProgress = remember { Animatable(if (isPlaying) 0f else 1f) }
    LaunchedEffect(isPlaying) {
        morphProgress.animateTo(
            targetValue = if (isPlaying) 0f else 1f,
            animationSpec = spring(dampingRatio = Spring.DampingRatioNoBouncy, stiffness = Spring.StiffnessLow),
        )
    }

    Canvas(modifier = modifier) {
        val s = size.minDimension / 24f

        val t = morphProgress.value
        // Each quad's four corners, sliding from the pause-bar position to the play-triangle one.
        for (quad in PLAY_PAUSE_QUADS) {
            val path = Path()
            for (i in quad.pause.indices) {
                val x = (quad.pause[i].x + (quad.play[i].x - quad.pause[i].x) * t) * s
                val y = (quad.pause[i].y + (quad.play[i].y - quad.pause[i].y) * t) * s
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            path.close()
            drawPath(path, color = tint)
        }
    }
}

/**
 * Repeat's three states as two independently faded/scaled layers rather than three separate
 * icons: a "1" digit (visible in OFF and REPEAT_ONE) and a ring of arrows (visible in REPEAT_ONE
 * and REPEAT_ALL, reusing the plain Repeat glyph). OFF -> ONE grows the ring in around the digit;
 * ONE -> ALL fades the digit out, leaving the ring; ALL -> OFF fades the ring back out while the
 * digit fades back in.
 */
@Composable
internal fun RepeatModeIcon(
    repeatMode: Int,
    tint: Color,
) {
    val ringVisible = repeatMode != Player.REPEAT_MODE_OFF
    val digitVisible = repeatMode != Player.REPEAT_MODE_ALL
    val ringScale by animateFloatAsState(if (ringVisible) 1f else 0.4f, label = "repeat_ring_scale")
    val ringAlpha by animateFloatAsState(if (ringVisible) 1f else 0f, label = "repeat_ring_alpha")
    val digitScale by animateFloatAsState(if (digitVisible) 1f else 0.4f, label = "repeat_digit_scale")
    val digitAlpha by animateFloatAsState(if (digitVisible) 1f else 0f, label = "repeat_digit_alpha")

    Box(contentAlignment = Alignment.Center) {
        Icon(
            imageVector = Icons.Default.Repeat,
            contentDescription =
                when (repeatMode) {
                    Player.REPEAT_MODE_OFF -> "Repeat off"
                    Player.REPEAT_MODE_ONE -> "Repeat one"
                    else -> "Repeat all"
                },
            tint = tint,
            modifier =
                Modifier.graphicsLayer {
                    alpha = ringAlpha
                    scaleX = ringScale
                    scaleY = ringScale
                },
        )
        Text(
            text = "1",
            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
            color = tint,
            modifier =
                Modifier.graphicsLayer {
                    alpha = digitAlpha
                    scaleX = digitScale
                    scaleY = digitScale
                },
        )
    }
}

/**
 * One of the two shapes of the play/pause morph, as corners on a 24-unit grid. Pause: a full bar. Play: half the
 * triangle.
 */
private class MorphQuad(
    val pause: List<Offset>,
    val play: List<Offset>,
)

private val PLAY_PAUSE_QUADS =
    listOf(
        MorphQuad(
            pause = listOf(Offset(4f, 3f), Offset(10f, 3f), Offset(10f, 21f), Offset(4f, 21f)),
            play = listOf(Offset(7f, 3f), Offset(7f, 12f), Offset(19f, 12f), Offset(19f, 12f)),
        ),
        MorphQuad(
            pause = listOf(Offset(20f, 3f), Offset(20f, 21f), Offset(14f, 21f), Offset(14f, 3f)),
            play = listOf(Offset(19f, 12f), Offset(19f, 12f), Offset(7f, 21f), Offset(7f, 12f)),
        ),
    )
