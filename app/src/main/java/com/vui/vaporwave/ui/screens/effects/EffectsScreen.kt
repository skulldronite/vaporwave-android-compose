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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.rememberIsLandscape

@Composable
fun EffectsScreen(
    currentSpeed: Float,
    currentPitch: Float,
    isSlowedAndReverb: Boolean,
    onSetSpeedAndPitch: (Float, Float) -> Unit,
    isEqEnabled: Boolean,
    eqBandGains: List<Float>,
    onSetEqualizer: (Boolean, List<Float>) -> Unit,
    modifier: Modifier = Modifier
) {
    // Local drag state gives the slider immediate visual feedback while dragging, without
    // flooding ExoPlayer's Sonic audio processor with a playbackParameters update on every
    // touch frame -- the controller is only touched once the drag settles.
    var speedDrag by remember(currentSpeed) { mutableFloatStateOf(currentSpeed) }
    var pitchDrag by remember(currentPitch) { mutableFloatStateOf(currentPitch) }
    Column(
        modifier = modifier
            .fillMaxSize()
            // Padding goes *inside* the scroll: outside it, the 16dp margin clipped scrolled
            // content short of the top and bottom edges, leaving a visible opaque strip there.
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (rememberIsLandscape()) {
            // Landscape: presets (title, then bigger buttons underneath) on the left, the
            // tempo/pitch sliders on the right.
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                LandscapePresets(currentSpeed, currentPitch, onSetSpeedAndPitch)
                SpeedPitchCard(
                    speed = speedDrag,
                    pitch = pitchDrag,
                    onSpeedChange = { speedDrag = it },
                    onPitchChange = { pitchDrag = it },
                    onSetSpeedAndPitch = onSetSpeedAndPitch,
                    modifier = Modifier.weight(0.5f)
                )
            }
        } else {
            PortraitPresets(currentSpeed, currentPitch, onSetSpeedAndPitch)

            Spacer(modifier = Modifier.height(16.dp))

            SpeedPitchCard(
                speed = speedDrag,
                pitch = pitchDrag,
                onSpeedChange = { speedDrag = it },
                onPitchChange = { pitchDrag = it },
                onSetSpeedAndPitch = onSetSpeedAndPitch,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Spacer(modifier = Modifier.height(16.dp))

        EqualizerCard(
            isEnabled = isEqEnabled,
            bandGains = eqBandGains,
            onSetEqualizer = onSetEqualizer
        )
    }
}
