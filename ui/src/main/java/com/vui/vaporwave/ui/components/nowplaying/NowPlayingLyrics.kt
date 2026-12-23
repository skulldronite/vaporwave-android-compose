package com.vui.vaporwave.ui.components.nowplaying

import android.util.Log
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.LyricLine
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive

private const val LYRICS_POLL_MS = 250L
private const val ACTIVE_LYRIC_SCROLL_OFFSET = -200
private const val ACTIVE_LYRIC_SCALE_DELTA = 0.12f
private const val INACTIVE_LYRIC_ALPHA = 0.6f
private const val ACTIVE_LYRIC_ALPHA_DELTA = 0.4f

/**
 * Synced lyrics, auto-scrolling to whichever line is current and highlighting it. Tapping any
 * line jumps playback there. Isolated from [NowPlayingSheet] for the same reason as
 * [SeekSection] -- this polls the playback position on its own timer rather than the sheet
 * recomposing four times a second.
 */
@Composable
internal fun LyricsView(
    lines: ImmutableList<LyricLine>,
    positionProvider: () -> Long,
    onSeekTo: (Long) -> Unit,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    // Per lyrics, so the next song's lines don't start at the previous song's scroll position.
    val listState = remember(lines) { LazyListState() }
    var activeIndex by remember(lines) { mutableIntStateOf(-1) }

    // Same 250ms cadence as the rest of the app's playback-position polling (see
    // PlayerEvents' own position ticker) -- no need to poll faster than lyric lines change.
    val currentPositionProvider by rememberUpdatedState(positionProvider)
    LaunchedEffect(lines) {
        while (true) {
            val position = currentPositionProvider()
            // Last line whose timestamp has already passed -- i.e. the currently active one.
            val index = lines.indexOfLast { it.timestampMs <= position }
            if (index != activeIndex) {
                activeIndex = index
                if (index >= 0) {
                    // Keeps the active line roughly centered rather than pinned to the top.
                    try {
                        listState.animateScrollToItem(index, scrollOffset = ACTIVE_LYRIC_SCROLL_OFFSET)
                    } catch (e: CancellationException) {
                        // Dragging the list takes over from this animation and cancels it. Only an
                        // effect that is itself being cancelled should stop the loop.
                        ensureActive()
                        Log.d("VaporwaveLyrics", "User gesture interrupted automatic lyric scroll", e)
                    }
                }
            }
            delay(LYRICS_POLL_MS)
        }
    }

    LazyColumn(
        state = listState,
        modifier = modifier,
        contentPadding = PaddingValues(vertical = 96.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        itemsIndexed(lines) { index, line ->
            val isActive = index == activeIndex
            // Every line keeps the exact same text style, so a line becoming active never changes
            // its height (or re-wraps it). Switching between two different sizes did: the list
            // scrolls toward the active line while its own and its neighbour's heights are
            // changing underneath that scroll, which is what made it settle with a judder at the
            // end. Emphasis is opacity and a draw-time scale instead, neither of which affects layout.
            // Held as State and read in the draw phase, so the animation doesn't recompose the line.
            val emphasis = animateFloatAsState(targetValue = if (isActive) 1f else 0f, label = "lyric_emphasis")
            Text(
                text = line.text,
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Medium,
                color = textColor,
                textAlign = TextAlign.Center,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer {
                            val scale = 1f + ACTIVE_LYRIC_SCALE_DELTA * emphasis.value
                            scaleX = scale
                            scaleY = scale
                            alpha = INACTIVE_LYRIC_ALPHA + ACTIVE_LYRIC_ALPHA_DELTA * emphasis.value
                        }.clickable(role = Role.Button) { onSeekTo(line.timestampMs) }
                        .padding(vertical = 10.dp, horizontal = 8.dp),
            )
        }
    }
}

/**
 * Embedded, unsynced lyrics -- just a static scrollable block. No per-line timestamps means no
 * auto-scroll and nothing to seek to, unlike [LyricsView].
 */
@Composable
internal fun PlainLyricsView(
    text: String,
    textColor: Color,
    modifier: Modifier = Modifier,
) {
    // Per text, so the next song's lyrics start at the top.
    val scrollState = remember(text) { ScrollState(0) }
    Box(
        modifier = modifier.verticalScroll(scrollState),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = textColor,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 32.dp),
        )
    }
}
