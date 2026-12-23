package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.systemGestureExclusion
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.nameInitial
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlin.math.roundToInt

internal val ALPHABET_SCROLLBAR_WIDTH = 28.dp

private val ALPHABET_LANDSCAPE_EDGE_GAP = 12.dp

// How much a list reserves at its end for the alphabet strip -- landscape's strip sits in from
// the edge.
@Composable
@ReadOnlyComposable
internal fun alphabetScrollbarReserve(): Dp =
    if (rememberIsLandscape()) {
        ALPHABET_SCROLLBAR_WIDTH +
            ALPHABET_LANDSCAPE_EDGE_GAP
    } else {
        ALPHABET_SCROLLBAR_WIDTH
    }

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
    labels: ImmutableList<String>,
    onJump: (index: Int) -> Unit,
    modifier: Modifier = Modifier,
    /** True when a touch starts on the strip, false when it ends. */
    onActiveChange: (Boolean) -> Unit = {},
) {
    if (labels.isEmpty()) return

    val currentOnActiveChange by rememberUpdatedState(onActiveChange)
    val currentOnJump by rememberUpdatedState(onJump)
    // Where the finger is along the strip, read only by the bubble's offset lambda.
    var touchY by remember { mutableFloatStateOf(0f) }
    var trackHeightPx by remember { mutableFloatStateOf(0f) }

    val letterIndex = remember(labels) { firstIndexPerLetter(labels) }
    // Only the letters actually present, not a fixed A-Z -- with a fixed alphabet, a short list
    // (e.g. only 5 titles, starting with A/C/E/F/L) still laid out all 26 slots evenly, so most of
    // the strip pointed at empty gaps between real letters. Dragging through one of those gaps
    // still computed a nearest letter (there's always a nearest slot), so the active-letter bubble
    // and scale-up kept jumping to whatever real letter was closest rather than tracking smoothly
    // under the finger. Sizing the strip to only the letters that actually have a match means
    // every slot is real, so every position on the strip lands on one.
    val letters = remember(letterIndex) { letterIndex.keys.sorted().toImmutableList() }
    // When the strip is too short to give every letter its minimum slot (landscape), only a few
    // are drawn -- always the first and last, and evenly spaced ones between -- with a dot in each
    // gap standing for the letters that aren't drawn, so nothing is squished. Touch still resolves
    // against *every* letter by position, so dragging through a gap lands on (and shows a bubble
    // for) the letters that aren't drawn. Until the strip's height is measured, everything is drawn.
    val isLandscape = rememberIsLandscape()
    val minSlotPx = with(LocalDensity.current) { ALPHABET_MIN_LETTER_SLOT.toPx() }
    val fit = if (trackHeightPx > 0f) (trackHeightPx / minSlotPx).toInt().coerceAtLeast(2) else letters.size
    val isThinned = letters.size > fit
    val shownIndices = remember(letters, fit) { drawnLetterIndices(letters.size, fit) }
    // Landscape pulls the strip in from the screen edge so a back swipe from that edge isn't
    // swallowed by the strip (and the strip stays out of the system gesture zone).
    val edgeGap = if (isLandscape) ALPHABET_LANDSCAPE_EDGE_GAP else 0.dp

    var activeLetter by remember { mutableStateOf<String?>(null) }

    fun jumpTo(letter: String) {
        if (activeLetter == null) currentOnActiveChange(true)
        // Dragging within one letter's slot must not re-fire the jump for every pointer event.
        if (letter == activeLetter) return
        activeLetter = letter
        letterIndex[letter]?.let { index -> currentOnJump(index) }
    }

    Box(modifier = modifier) {
        activeLetter?.let { letter ->
            AlphabetBubble(letter, letters, isThinned, { touchY }, { trackHeightPx }, edgeGap)
        }

        Box(
            modifier =
                Modifier
                    .align(Alignment.CenterEnd)
                    .padding(end = edgeGap)
                    .fillMaxHeight()
                    .width(ALPHABET_SCROLLBAR_WIDTH)
                    // Portrait only: the strip sits against the edge there and keeps its drag from
                    // being read as the back gesture. In landscape it's inset instead (see edgeGap).
                    .then(if (isLandscape) Modifier else Modifier.systemGestureExclusion())
                    .onGloballyPositioned { trackHeightPx = it.size.height.toFloat() }
                    .pointerInput(letters, letterIndex) {
                        trackAlphabetGesture(
                            letters,
                            onTouch = { y, letter ->
                                touchY = y
                                jumpTo(letter)
                            },
                            onEnd = {
                                activeLetter = null
                                currentOnActiveChange(false)
                            },
                        )
                    },
        ) {
            AlphabetLetters(letters, shownIndices, isThinned, activeLetter)
        }
    }
}

// First index in [labels] for each letter; labels that don't start with a letter A-Z (accents ignored) group under '#'.
private fun firstIndexPerLetter(labels: List<String>): Map<String, Int> {
    val map = HashMap<String, Int>()
    labels.forEachIndexed { index, label ->
        val key = nameInitial(label).toString()
        if (key !in map) map[key] = index
    }
    return map
}

// Indices into the letters that get drawn. Letters and the dots between them each need a slot, so only about half
// as many letters as slots fit.
private fun drawnLetterIndices(
    letterCount: Int,
    fit: Int,
): ImmutableList<Int> {
    val indices =
        if (letterCount <= fit) {
            (0 until letterCount).toList()
        } else {
            val shownCount = ((fit + 1) / 2).coerceAtLeast(2)
            (0 until shownCount)
                .map { (it * (letterCount - 1).toFloat() / (shownCount - 1)).roundToInt() }
                .distinct()
        }
    return indices.toImmutableList()
}
