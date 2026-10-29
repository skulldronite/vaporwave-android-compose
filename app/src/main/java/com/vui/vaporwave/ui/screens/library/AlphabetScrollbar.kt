package com.vui.vaporwave.ui.screens.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.coroutines.flow.first
import kotlin.math.roundToInt

private val ALPHABET_SCROLLBAR_WIDTH = 28.dp

private val ALPHABET_LANDSCAPE_EDGE_GAP = 12.dp

// How much a list reserves at its end for the alphabet strip -- landscape's strip sits in from
// the edge.
@Composable
internal fun alphabetScrollbarReserve(): Dp = if (rememberIsLandscape()) ALPHABET_SCROLLBAR_WIDTH + ALPHABET_LANDSCAPE_EDGE_GAP else ALPHABET_SCROLLBAR_WIDTH

// Minimum slot height per letter on the alphabet strip -- in landscape the strip is shorter than
// 26 of these, so only a spread of its letters is drawn instead of squishing them together.
private val ALPHABET_MIN_LETTER_SLOT = 14.dp

/**
 * A-Z fast-scroller for a list. Tap or drag along the strip to jump to (and briefly highlight)
 * the first item whose label starts with that letter; a bubble previews the letter while
 * touching. `onJump`'s actual scroll-and-highlight behaviour is supplied by the caller via
 * rememberTrackHighlight.
 */
@Composable
internal fun AlphabetScrollbar(
    labels: List<String>,
    onJump: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** True when a touch starts on the strip, false when it ends. */
    onActiveChange: (Boolean) -> Unit = {}
) {
    val currentOnActiveChange by rememberUpdatedState(onActiveChange)
    var trackHeightPx by remember { mutableFloatStateOf(0f) }

    // First index in `labels` for each letter; labels that don't start with A-Z group under '#'.
    val letterIndex = remember(labels) {
        val map = HashMap<String, Int>()
        labels.forEachIndexed { index, label ->
            val first = label.firstOrNull()?.uppercaseChar()
            val key = if (first != null && first in 'A'..'Z') first.toString() else "#"
            if (key !in map) map[key] = index
        }
        map
    }
    // Only the letters actually present, not a fixed A-Z -- with a fixed alphabet, a short list
    // (e.g. only 5 titles, starting with A/C/E/F/L) still laid out all 26 slots evenly, so most of
    // the strip pointed at empty gaps between real letters. Dragging through one of those gaps
    // still computed a nearest letter (there's always a nearest slot), so the active-letter bubble
    // and scale-up kept jumping to whatever real letter was closest rather than tracking smoothly
    // under the finger. Sizing the strip to only the letters that actually have a match means
    // every slot is real, so every position on the strip lands on one.
    val allLetters = remember(letterIndex) { letterIndex.keys.sorted() }
    // When the strip is too short to give every letter its minimum slot (landscape), only a few
    // are drawn -- always the first and last, and evenly spaced ones between -- with a dot in each
    // gap standing for the letters that aren't drawn, so nothing is squished. Touch still resolves
    // against *every* letter by position, so dragging through a gap lands on (and shows a bubble
    // for) the letters that aren't drawn. Until the strip's height is measured, everything is drawn.
    val isLandscape = rememberIsLandscape()
    val letters = allLetters
    val minSlotPx = with(LocalDensity.current) { ALPHABET_MIN_LETTER_SLOT.toPx() }
    val fit = if (trackHeightPx > 0f) (trackHeightPx / minSlotPx).toInt().coerceAtLeast(2) else letters.size
    val isThinned = letters.size > fit
    // Indices into `letters` that get drawn. Letters and the dots between them each need a slot, so
    // only about half as many letters as slots fit.
    val shownIndices = remember(letters, fit) {
        if (letters.size <= fit) {
            letters.indices.toList()
        } else {
            val shownCount = ((fit + 1) / 2).coerceAtLeast(2)
            (0 until shownCount).map { (it * (letters.size - 1).toFloat() / (shownCount - 1)).roundToInt() }.distinct()
        }
    }
    // Landscape pulls the strip in from the screen edge so a back swipe from that edge isn't
    // swallowed by the strip (and the strip stays out of the system gesture zone).
    val edgeGap = if (isLandscape) ALPHABET_LANDSCAPE_EDGE_GAP else 0.dp

    var activeLetter by remember { mutableStateOf<String?>(null) }

    fun jumpTo(letter: String) {
        if (activeLetter == null) currentOnActiveChange(true)
        activeLetter = letter
        letterIndex[letter]?.let { index -> onJump(index) }
    }

    Box(modifier = modifier) {
        activeLetter?.let { letter ->
            // Vertically align the bubble with this letter's actual row in the strip below.
            val activeIndex = letters.indexOf(letter)
            val bubbleSizePx = with(LocalDensity.current) { 52.dp.toPx() }
            val centerY = if (trackHeightPx > 0f) {
                (activeIndex + 0.5f) / letters.size * trackHeightPx
            } else {
                trackHeightPx / 2f
            }
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary,
                shadowElevation = 5.dp,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(end = edgeGap + ALPHABET_SCROLLBAR_WIDTH + 8.dp)
                    .offset { IntOffset(0, (centerY - bubbleSizePx / 2f).roundToInt()) }
                    .size(52.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = letter,
                        color = MaterialTheme.colorScheme.onPrimary,
                        fontWeight = FontWeight.Bold,
                        fontSize = 22.sp
                    )
                }
            }
        }

        @Composable
        fun LetterText(letter: String, modifier: Modifier = Modifier) {
            val isActive = letter == activeLetter
            // Read via graphicsLayer's draw-phase lambda rather than `by` in the composable
            // body, so animating the active letter's scale doesn't recompose all 26 Texts
            // on every animation frame -- only the draw phase re-runs.
            val scale = animateFloatAsState(targetValue = if (isActive) 2.4f else 1f, label = "letterScale")
            Text(
                text = letter,
                style = MaterialTheme.typography.labelSmall,
                fontSize = 10.sp,
                lineHeight = 10.sp,
                textAlign = TextAlign.Center,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal,
                color = if (isActive) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.outline
                },
                modifier = modifier
                    .fillMaxWidth()
                    .graphicsLayer {
                        scaleX = scale.value
                        scaleY = scale.value
                    }
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.CenterEnd)
                .padding(end = edgeGap)
                .fillMaxHeight()
                .width(ALPHABET_SCROLLBAR_WIDTH)
                // Portrait only: the strip sits against the edge there and keeps its drag from
                // being read as the back gesture. In landscape it's inset instead (see edgeGap).
                .then(if (isLandscape) Modifier else Modifier.systemGestureExclusion())
                .onGloballyPositioned { trackHeightPx = it.size.height.toFloat() }
                .pointerInput(letters, letterIndex) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        val height = size.height.toFloat()
                        fun letterForY(y: Float): String {
                            val index = (y / height * letters.size).toInt().coerceIn(0, letters.size - 1)
                            return letters[index]
                        }
                        down.consume()
                        jumpTo(letterForY(down.position.y))
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            change.consume()
                            jumpTo(letterForY(change.position.y))
                        }
                        activeLetter = null
                        currentOnActiveChange(false)
                    }
                }
        ) {
            if (!isThinned) {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    letters.forEach { letter -> LetterText(letter) }
                }
            } else {
                Column(
                    modifier = Modifier.fillMaxHeight(),
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    shownIndices.forEachIndexed { position, index ->
                        LetterText(letters[index])
                        if (position < shownIndices.lastIndex) {
                            Text(
                                text = "\u2022",
                                fontSize = 6.sp,
                                lineHeight = 6.sp,
                                textAlign = TextAlign.Center,
                                color = MaterialTheme.colorScheme.outlineVariant,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }
        }
    }
}
