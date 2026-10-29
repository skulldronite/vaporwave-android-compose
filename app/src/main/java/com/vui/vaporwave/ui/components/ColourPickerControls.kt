package com.vui.vaporwave.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp

/** The square, the hue slider and the preview + hex field. */
@Composable
internal fun PickerControls(draft: ModeDraft) {
    HueSlider(draft)
    Spacer(modifier = Modifier.height(16.dp))
    Box(
        modifier = Modifier
            .size(44.dp)
            .clip(CircleShape)
            .background(Color(draft.colorInt))
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
    )
}

/** The recently used colours. */
@Composable
internal fun PickerExtras(draft: ModeDraft, recentColors: List<Int>) {
    Text(
        text = "Recent",
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
    Spacer(modifier = Modifier.height(8.dp))
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), modifier = Modifier.fillMaxWidth()) {
        repeat(9) { index ->
            val color = recentColors.getOrNull(index)
            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(26.dp)
                    .clip(CircleShape)
                    .then(
                        if (color != null) {
                            Modifier.background(Color(color))
                        } else {
                            Modifier
                        }
                    )
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .then(
                        if (color != null) {
                            Modifier.clickable {
                                draft.setFromColor(color)
                                draft.isSet = true
                            }
                        } else {
                            Modifier
                        }
                    )
            )
        }
    }
}

@Composable
internal fun PickerButtons(onReset: () -> Unit, onCancel: () -> Unit, onUse: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TextButton(onClick = onReset) { Text("Reset") }
        Spacer(modifier = Modifier.weight(1f))
        TextButton(onClick = onCancel) { Text("Cancel") }
        TextButton(onClick = onUse) { Text("Use") }
    }
}

@Composable
private fun HueSlider(draft: ModeDraft) {
    val currentDraft by rememberUpdatedState(draft)
    val rainbow = remember { (0..6).map { Color.hsv(it * 60f, 1f, 1f) } }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(28.dp)
            .clip(RoundedCornerShape(14.dp))
            .drawBehind {
                drawRect(Brush.horizontalGradient(rainbow))
                val x = currentDraft.hue / 360f * size.width
                val center = Offset(x.coerceIn(14.dp.toPx(), size.width - 14.dp.toPx()), size.height / 2f)
                drawCircle(Color.hsv(currentDraft.hue, 1f, 1f), radius = 11.dp.toPx(), center = center)
                drawCircle(Color.White, radius = 11.dp.toPx(), center = center, style = Stroke(width = 2.5.dp.toPx()))
            }
            .pointerInput(Unit) {
                awaitEachGesture {
                    fun update(position: Offset) {
                        currentDraft.hue = (position.x / size.width).coerceIn(0f, 1f) * 359.99f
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
            }
    )
}
