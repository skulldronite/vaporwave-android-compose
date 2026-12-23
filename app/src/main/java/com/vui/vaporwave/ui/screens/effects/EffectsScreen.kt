package com.vui.vaporwave.ui.screens.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val CONTROLS_COLUMN_WEIGHT = 0.5f

@Composable
fun EffectsScreen(
    currentSpeed: Float,
    currentPitch: Float,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    isEqEnabled: Boolean,
    eqBandGains: ImmutableList<Float>,
    onSetEqualizer: (Boolean, List<Float>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isLandscape = rememberIsLandscape()
    Column(
        modifier =
            modifier
                .fillMaxSize()
                // Padding goes *inside* the scroll: outside it, the 16dp margin clipped scrolled
                // content short of the top and bottom edges, leaving a visible opaque strip there.
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        if (isLandscape) {
            // Landscape: presets (title, then bigger buttons underneath) on the left, the
            // tempo/pitch sliders on the right.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                LandscapePresets(currentSpeed, currentPitch, onSetSpeedAndPitch)
                SpeedPitchCard(
                    speed = currentSpeed,
                    pitch = currentPitch,
                    onSetSpeedAndPitch = onSetSpeedAndPitch,
                    modifier = Modifier.weight(CONTROLS_COLUMN_WEIGHT),
                )
            }
        } else {
            PortraitPresets(currentSpeed, currentPitch, onSetSpeedAndPitch)

            Spacer(modifier = Modifier.height(16.dp))

            SpeedPitchCard(
                speed = currentSpeed,
                pitch = currentPitch,
                onSetSpeedAndPitch = onSetSpeedAndPitch,
                modifier = Modifier.fillMaxWidth(),
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        EqualizerCard(
            isEnabled = isEqEnabled,
            bandGains = eqBandGains,
            onSetEqualizer = onSetEqualizer,
        )
    }
}
