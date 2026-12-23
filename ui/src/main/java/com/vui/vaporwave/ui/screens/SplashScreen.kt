package com.vui.vaporwave.ui.screens

import android.graphics.Path
import android.graphics.PathMeasure
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asComposePath
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.vui.vaporwave.theme.SplashPinkBright
import com.vui.vaporwave.theme.SplashPinkGlow
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporPink
import com.vui.vaporwave.ui.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.min

// A vivid violet mid-stop keeps the gradient saturated: a plain two-colour pink-to-cyan blend mixes
// to a washed-out pale blue-grey in the middle, which reads as pastel rather than lit.
private val NeonViolet = Color(0xFFD44BFF)

private const val SPLASH_HOLD_MS = 200L
private val FlickerFrames = listOf(0.35f to 25, 1f to 35, 0.5f to 25, 1f to 45, 0.7f to 20, 1f to 75)

/**
 * A one-shot "handwriting" intro: the word "Vaporwave" is traced on screen in a cursive script,
 * stroke by stroke, before the real app appears. Calls [onTraceFinish] when the last letter is
 * drawn (the app can start composing underneath while the tube flickers to life) and [onFinish]
 * once the reveal, the flicker and a short hold complete.
 *
 * The dark theme draws the tube in a pink-violet-cyan neon gradient with a light glow halo. That
 * combination washes out to near-illegible against a light [backgroundColor], so with [isDark]
 * false the tube is a single saturated pink and the glow is a soft pink instead -- same reveal and
 * flicker timing either way.
 */
@Composable
fun SplashScreen(
    backgroundColor: Color,
    isDark: Boolean,
    onTraceFinish: () -> Unit,
    onFinish: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current

    var canvasSize by remember { mutableStateOf(IntSize.Zero) }
    var signature by remember { mutableStateOf<SignaturePath?>(null) }

    val progress = remember { Animatable(0f) }
    // Real neon tubes don't snap on at full brightness, they stutter a couple of times first, so
    // this dips and recovers a few times right after the trace finishes.
    val glow = remember { Animatable(1f) }

    val latestOnTraceFinished by rememberUpdatedState(onTraceFinish)
    val latestOnFinished by rememberUpdatedState(onFinish)

    // Keyed on Unit, not canvasSize: this must run exactly once. Keying on canvasSize looked
    // equivalent, but a recomposition shortly after launch restarted it with the same size, which
    // cancelled the first run mid-animation and never restarted it -- progress stuck at ~0.
    LaunchedEffect(Unit) {
        val size = snapshotFlow { canvasSize }.first { it.width > 0 && it.height > 0 }
        signature =
            withContext(Dispatchers.Default) {
                buildSignaturePath(ResourcesCompat.getFont(context, R.font.alex_brush), size.width, size.height)
            }

        progress.animateTo(1f, animationSpec = tween(durationMillis = 1100, easing = FastOutSlowInEasing))
        latestOnTraceFinished()

        for ((level, durationMs) in FlickerFrames) glow.animateTo(level, tween(durationMs))
        delay(SPLASH_HOLD_MS)
        latestOnFinished()
    }

    val tubeBrush =
        remember(isDark) {
            if (isDark) Brush.linearGradient(listOf(VaporPink, NeonViolet, VaporCyan)) else SolidColor(SplashPinkBright)
        }
    val glowBrush = remember(isDark, tubeBrush) { if (isDark) tubeBrush else SolidColor(SplashPinkGlow) }

    val reveal = remember { SignatureReveal() }

    Canvas(
        modifier =
            modifier
                .fillMaxSize()
                .background(backgroundColor)
                .semantics { contentDescription = "Vaporwave" }
                .onSizeChanged { canvasSize = it },
    ) {
        with(reveal) { draw(signature, progress.value, glow.value, tubeBrush, glowBrush) }
    }
}
