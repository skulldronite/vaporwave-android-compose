package com.vui.vaporwave.ui.screens.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Landscape presets: a grid of six, two per row, under the "Presets" title. Landscape has room for
 * more presets than the three portrait shows. Speed and pitch always move together, same as the
 * originals.
 */
@Composable
internal fun RowScope.LandscapePresets(
    currentSpeed: Float,
    currentPitch: Float,
    onSetSpeedAndPitch: (Float, Float) -> Unit
) {
    val scheme = MaterialTheme.colorScheme
    val presets = remember(scheme) {
        listOf(
            Triple("0.7x", 0.7f, scheme.primary to scheme.onPrimary),
            Triple("0.85x", 0.85f, scheme.primary to scheme.onPrimary),
            Triple("1x", 1.0f, scheme.tertiary to scheme.onTertiary),
            Triple("1.1x", 1.1f, scheme.tertiary to scheme.onTertiary),
            Triple("1.25x", 1.25f, scheme.secondary to scheme.onSecondary),
            Triple("1.5x", 1.5f, scheme.secondary to scheme.onSecondary)
        )
    }
    Column(modifier = Modifier.weight(0.5f)) {
        Text(
            text = "Presets",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp)
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            presets.chunked(2).forEach { rowPresets ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowPresets.forEach { (label, value, colors) ->
                        CompactPresetButton(
                            value = label,
                            width = Dp.Unspecified,
                            selected = approxEquals(currentSpeed, value) && approxEquals(currentPitch, value),
                            containerColor = colors.first,
                            contentColor = colors.second,
                            onClick = { onSetSpeedAndPitch(value, value) },
                            modifier = Modifier.weight(1f),
                            height = 44.dp,
                            fontSize = 14.sp
                        )
                    }
                }
            }
        }
    }
}

/**
 * Portrait presets: thin pills sitting directly next to the title (not pushed to the row's
 * trailing edge), each exactly as wide as the "Presets" text itself.
 */
@Composable
internal fun PortraitPresets(
    currentSpeed: Float,
    currentPitch: Float,
    onSetSpeedAndPitch: (Float, Float) -> Unit
) {
    var titleWidthPx by remember { mutableIntStateOf(0) }
    val titleWidthDp = with(LocalDensity.current) { titleWidthPx.toDp() }
    val scheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Presets",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = scheme.onSurface,
            modifier = Modifier.onGloballyPositioned { titleWidthPx = it.size.width }
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            // Vaporwave Classic
            CompactPresetButton(
                value = "0.85x",
                width = titleWidthDp,
                selected = approxEquals(currentSpeed, 0.85f) && approxEquals(currentPitch, 0.85f),
                containerColor = scheme.primary,
                contentColor = scheme.onPrimary,
                onClick = { onSetSpeedAndPitch(0.85f, 0.85f) }
            )

            // Normal 1.0x
            CompactPresetButton(
                value = "1x",
                width = titleWidthDp,
                selected = approxEquals(currentSpeed, 1.0f) && approxEquals(currentPitch, 1.0f),
                containerColor = scheme.tertiary,
                contentColor = scheme.onTertiary,
                onClick = { onSetSpeedAndPitch(1.0f, 1.0f) }
            )

            // Nightcore Sped Up
            CompactPresetButton(
                value = "1.25x",
                width = titleWidthDp,
                selected = approxEquals(currentSpeed, 1.25f) && approxEquals(currentPitch, 1.25f),
                containerColor = scheme.secondary,
                contentColor = scheme.onSecondary,
                onClick = { onSetSpeedAndPitch(1.25f, 1.25f) }
            )
        }
    }
}
