package com.vui.vaporwave.ui.screens.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.vui.vaporwave.ui.playback.NIGHTCORE_SPEED
import com.vui.vaporwave.ui.playback.SLOWED_SPEED
import com.vui.vaporwave.ui.playback.approxEquals

private const val PRESET_COLUMN_WEIGHT = 0.5f

private enum class PresetTone { SLOW, NORMAL, FAST }

/** A speed that is applied to speed and pitch together, as the vaporwave and nightcore presets are. */
private data class SpeedPreset(
    val label: String,
    val value: Float,
    val tone: PresetTone,
)

private val SLOWED = SpeedPreset("0.85x", SLOWED_SPEED, PresetTone.SLOW)
private val NORMAL = SpeedPreset("1x", 1.0f, PresetTone.NORMAL)
private val NIGHTCORE = SpeedPreset("1.25x", NIGHTCORE_SPEED, PresetTone.FAST)

private val PORTRAIT_PRESETS = listOf(SLOWED, NORMAL, NIGHTCORE)

private val LANDSCAPE_PRESETS =
    listOf(
        SpeedPreset("0.7x", 0.7f, PresetTone.SLOW),
        SLOWED,
        NORMAL,
        SpeedPreset("1.1x", 1.1f, PresetTone.NORMAL),
        NIGHTCORE,
        SpeedPreset("1.5x", 1.5f, PresetTone.FAST),
    )

/** One preset as a pill: highlighted while speed and pitch both sit at its value. */
@Composable
private fun PresetPill(
    preset: SpeedPreset,
    currentSpeed: Float,
    currentPitch: Float,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    width: Dp,
    height: Dp,
    fontSize: TextUnit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) =
        when (preset.tone) {
            PresetTone.SLOW -> scheme.primary to scheme.onPrimary
            PresetTone.NORMAL -> scheme.tertiary to scheme.onTertiary
            PresetTone.FAST -> scheme.secondary to scheme.onSecondary
        }
    CompactPresetButton(
        value = preset.label,
        description = "${preset.label} speed and pitch preset",
        width = width,
        selected = currentSpeed.approxEquals(preset.value) && currentPitch.approxEquals(preset.value),
        containerColor = container,
        contentColor = content,
        onClick = { onSetSpeedAndPitch(preset.value, preset.value) },
        modifier = modifier,
        height = height,
        fontSize = fontSize,
    )
}

/**
 * Landscape presets: a grid of six, two per row, under the "Presets" title. Landscape has room for
 * more presets than the three portrait shows. Speed and pitch always move together, same as the
 * originals.
 */
@Composable
internal fun RowScope.LandscapePresets(
    currentSpeed: Float,
    currentPitch: Float,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
) {
    Column(modifier = Modifier.weight(PRESET_COLUMN_WEIGHT)) {
        Text(
            text = "Presets",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.padding(start = 4.dp),
        )
        Spacer(modifier = Modifier.height(12.dp))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            LANDSCAPE_PRESETS.chunked(2).forEach { rowPresets ->
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowPresets.forEach { preset ->
                        PresetPill(
                            preset = preset,
                            currentSpeed = currentSpeed,
                            currentPitch = currentPitch,
                            onSetSpeedAndPitch = onSetSpeedAndPitch,
                            width = Dp.Unspecified,
                            height = 44.dp,
                            fontSize = 14.sp,
                            modifier = Modifier.weight(1f),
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
    onSetSpeedAndPitch: (Float, Float) -> Unit,
) {
    var titleWidthPx by remember { mutableIntStateOf(0) }
    // Until the title has been measured the pills size themselves, instead of flashing at zero width.
    val pillWidth = if (titleWidthPx > 0) with(LocalDensity.current) { titleWidthPx.toDp() } else Dp.Unspecified

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Presets",
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.onSizeChanged { titleWidthPx = it.width },
        )

        Spacer(modifier = Modifier.weight(1f))

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            PORTRAIT_PRESETS.forEach { preset ->
                PresetPill(
                    preset = preset,
                    currentSpeed = currentSpeed,
                    currentPitch = currentPitch,
                    onSetSpeedAndPitch = onSetSpeedAndPitch,
                    width = pillWidth,
                    height = 32.dp,
                    fontSize = 12.sp,
                )
            }
        }
    }
}
