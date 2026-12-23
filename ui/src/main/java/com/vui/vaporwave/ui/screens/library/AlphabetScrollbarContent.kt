package com.vui.vaporwave.ui.screens.library

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.collections.immutable.ImmutableList
import kotlin.math.roundToInt

@Composable
internal fun BoxScope.AlphabetBubble(
    letter: String,
    letters: ImmutableList<String>,
    isThinned: Boolean,
    touchY: () -> Float,
    trackHeight: () -> Float,
    edgeGap: Dp,
) {
    // Vertically align the bubble with this letter's actual row in the strip below.
    val activeIndex = letters.indexOf(letter)
    val bubbleSizePx = with(LocalDensity.current) { 52.dp.toPx() }
    // Read inside the offset lambda below, so following the finger doesn't recompose.
    val centerY = {
        when {
            trackHeight() <= 0f -> 0f

            // Only some letters are drawn, so a letter's row isn't where its index suggests:
            // follow the finger instead.
            isThinned -> touchY().coerceIn(0f, trackHeight())

            else -> (activeIndex + 0.5f) / letters.size * trackHeight()
        }
    }
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primary,
        shadowElevation = 5.dp,
        modifier =
            Modifier
                .align(Alignment.TopEnd)
                .padding(end = edgeGap + ALPHABET_SCROLLBAR_WIDTH + 8.dp)
                .offset { IntOffset(0, (centerY() - bubbleSizePx / 2f).roundToInt()) }
                .size(52.dp),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Text(
                text = letter,
                color = MaterialTheme.colorScheme.onPrimary,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
            )
        }
    }
}

@Composable
private fun AlphabetLetter(
    letter: String,
    isActive: Boolean,
    modifier: Modifier = Modifier,
) {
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
        color =
            if (isActive) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outline
            },
        modifier =
            modifier
                .fillMaxWidth()
                .graphicsLayer {
                    scaleX = scale.value
                    scaleY = scale.value
                },
    )
}

@Composable
internal fun AlphabetLetters(
    letters: ImmutableList<String>,
    shownIndices: ImmutableList<Int>,
    isThinned: Boolean,
    activeLetter: String?,
) {
    if (!isThinned) {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            letters.forEach { letter -> AlphabetLetter(letter, letter == activeLetter) }
        }
    } else {
        Column(
            modifier = Modifier.fillMaxHeight(),
            verticalArrangement = Arrangement.SpaceEvenly,
        ) {
            shownIndices.forEachIndexed { position, index ->
                AlphabetLetter(letters[index], letters[index] == activeLetter)
                if (position < shownIndices.lastIndex) {
                    Text(
                        text = "\u2022",
                        fontSize = 6.sp,
                        lineHeight = 6.sp,
                        textAlign = TextAlign.Center,
                        color = MaterialTheme.colorScheme.outlineVariant,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}
