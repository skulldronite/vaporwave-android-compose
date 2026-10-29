package com.vui.vaporwave.ui.screens.settings

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

/** A rounded card holding one group of settings. */
@Composable
internal fun SettingsCard(content: @Composable () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer)
    ) {
        content()
    }
}

/**
 * One settings line: an icon, a title with a description under it, and an optional [trailing]
 * control (a switch, a preview) at the end.
 */
@Composable
internal fun SettingRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    modifier: Modifier = Modifier,
    trailing: @Composable () -> Unit = {}
) {
    Row(
        modifier = Modifier.fillMaxWidth().then(modifier),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f).padding(end = 16.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        trailing()
    }
}

/** A [SettingRow] ending in a switch. */
@Composable
internal fun SettingSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    enabled: Boolean = true
) {
    SettingRow(icon = icon, iconTint = iconTint, title = title, subtitle = subtitle) {
        Switch(checked = checked, onCheckedChange = onCheckedChange, enabled = enabled)
    }
}

/**
 * A colour-wheel icon: a rainbow ring, filled in the middle with the chosen colour once there is
 * one. A small dot at the corner means the other mode (light/dark) has a colour of its own too.
 */
@Composable
internal fun SpectrumIcon(selectedColor: Color?, otherModeSet: Boolean, enabled: Boolean, modifier: Modifier = Modifier) {
    val rainbow = remember {
        Brush.sweepGradient(listOf(Color.Red, Color.Yellow, Color.Green, Color.Cyan, Color.Blue, Color.Magenta, Color.Red))
    }
    val outline = MaterialTheme.colorScheme.outline
    val dotColor = MaterialTheme.colorScheme.primary
    // The canvas is a little bigger than the wheel, with the wheel kept to its top-left, so the small
    // "other mode" dot at the bottom-right corner has room and isn't cut off at the canvas edge.
    Canvas(modifier = modifier.size(40.dp).graphicsLayer { alpha = if (enabled) 1f else 0.38f }) {
        val wheelRadius = 18.dp.toPx()
        val wheelCenter = Offset(wheelRadius, wheelRadius)
        drawCircle(brush = rainbow, radius = wheelRadius, center = wheelCenter)
        val inner = wheelRadius * 0.55f
        drawCircle(color = selectedColor ?: Color.White, radius = inner, center = wheelCenter)
        drawCircle(color = outline, radius = inner, center = wheelCenter, style = Stroke(width = 1.dp.toPx()))
        if (otherModeSet) {
            val dotCenter = Offset(33.dp.toPx(), 33.dp.toPx())
            drawCircle(color = Color.Black, radius = 6.dp.toPx(), center = dotCenter)
            drawCircle(color = dotColor, radius = 4.5.dp.toPx(), center = dotCenter)
        }
    }
}
