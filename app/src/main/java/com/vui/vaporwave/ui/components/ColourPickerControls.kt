package com.vui.vaporwave.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.MAX_RECENT_COLOURS
import kotlinx.collections.immutable.ImmutableList

/** The hue slider and a preview of the chosen colour. */
@Composable
internal fun ColumnScope.PickerControls(draft: ModeDraft) {
    HueSlider(draft)
    Spacer(modifier = Modifier.height(16.dp))
    Box(
        modifier =
            Modifier
                .size(44.dp)
                .clip(CircleShape)
                .background(Color(draft.colorInt))
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
    )
}

private const val SWATCHES_PER_ROW = 5
private const val RGB_COLOR_MASK = 0xFFFFFF

/** The recently used colours, in rows of five swatches big enough to tap. */
@Composable
internal fun ColumnScope.PickerExtras(
    draft: ModeDraft,
    recentColors: ImmutableList<Int>,
) {
    Text(
        text = "Recent",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    Spacer(modifier = Modifier.height(8.dp))
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (rowSlots in (0 until MAX_RECENT_COLOURS).chunked(SWATCHES_PER_ROW)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
                for (slot in rowSlots) RecentSwatch(recentColors.getOrNull(slot), draft, Modifier.weight(1f))
                repeat(SWATCHES_PER_ROW - rowSlots.size) { Spacer(modifier = Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun RecentSwatch(
    color: Int?,
    draft: ModeDraft,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier =
            modifier
                .aspectRatio(1f)
                .clip(CircleShape)
                .then(if (color != null) Modifier.background(Color(color)) else Modifier)
                .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                .then(
                    if (color != null) {
                        // Without a description a screen reader could not say which colour this is.
                        Modifier
                            .semantics { contentDescription = "Recent colour #%06X".format(color and RGB_COLOR_MASK) }
                            .clickable(role = Role.Button, onClickLabel = "Use this colour") {
                                draft.setFromColor(color)
                                draft.isSet = true
                            }
                    } else {
                        Modifier
                    },
                ),
    )
}

@Composable
internal fun PickerButtons(
    onReset: () -> Unit,
    onCancel: () -> Unit,
    onUse: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        TextButton(onClick = onReset) { Text("Reset") }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text("Cancel") }
        TextButton(onClick = onUse) { Text("Use") }
    }
}

// Keyboard and D-pad step for the hue slider, in degrees.
private const val HUE_KEY_STEP = 5f
private const val MAX_HUE = 359.99f

@Composable
private fun HueSlider(draft: ModeDraft) {
    val currentDraft by rememberUpdatedState(draft)
    val rainbow = remember { (0..6).map { Color.hsv(it * 60f, 1f, 1f) } }

    fun nudge(degrees: Float) {
        currentDraft.hue = (currentDraft.hue + degrees).coerceIn(0f, MAX_HUE)
        currentDraft.isSet = true
    }

    Box(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .semantics {
                    contentDescription = "Colour hue"
                    progressBarRangeInfo = ProgressBarRangeInfo(currentDraft.hue, 0f..MAX_HUE)
                    setProgress { value ->
                        currentDraft.hue = value.coerceIn(0f, MAX_HUE)
                        currentDraft.isSet = true
                        true
                    }
                }.clip(RoundedCornerShape(14.dp))
                .drawBehind {
                    // The thumb travels between two insets so it never overhangs the ends; the rainbow
                    // spans the same stretch, so the colour under the thumb is the colour it shows.
                    val inset = THUMB_INSET.toPx()
                    val travel = size.width - 2 * inset
                    drawRect(Brush.horizontalGradient(rainbow, startX = inset, endX = inset + travel))
                    val center = Offset(inset + currentDraft.hue / 360f * travel, size.height / 2f)
                    drawCircle(Color.hsv(currentDraft.hue, 1f, 1f), radius = 11.dp.toPx(), center = center)
                    drawCircle(
                        Color.White,
                        radius = 11.dp.toPx(),
                        center = center,
                        style = Stroke(width = 2.5.dp.toPx()),
                    )
                }.onKeyEvent { event ->
                    if (event.type != KeyEventType.KeyDown) return@onKeyEvent false
                    when (event.key) {
                        Key.DirectionLeft -> nudge(-HUE_KEY_STEP)
                        Key.DirectionRight -> nudge(HUE_KEY_STEP)
                        else -> return@onKeyEvent false
                    }
                    true
                }.focusable()
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val inset = THUMB_INSET.toPx()

                        fun update(position: Offset) {
                            val travel = (size.width - 2 * inset).coerceAtLeast(1f)
                            currentDraft.hue = ((position.x - inset) / travel).coerceIn(0f, 1f) * MAX_HUE
                            currentDraft.isSet = true
                        }
                        val down = awaitFirstDown()
                        down.consume()
                        update(down.position)
                        do {
                            val event = awaitPointerEvent()
                            event.changes.firstOrNull { it.id == down.id }?.let {
                                if (it.pressed) update(it.position)
                                it.consume()
                            }
                        } while (event.changes.any { it.pressed })
                    }
                },
    )
}

private val THUMB_INSET = 14.dp
