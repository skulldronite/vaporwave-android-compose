package com.vui.vaporwave.ui.screens.effects

import android.media.audiofx.Equalizer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

/** The device's real EQ capabilities -- fixed properties of its DSP, not of any playback session. */
internal data class EqualizerBandInfo(
    val bandCount: Int,
    val minGainDb: Float,
    val maxGainDb: Float,
    val centerFreqsHz: List<Int>
)

/**
 * audioSessionId 0 is a valid "unattached" session purely for reading capabilities (band count,
 * gain range, center frequencies) -- these are fixed properties of the device's DSP, not of any
 * particular playback session, so there's no need to wait for real playback to query them. Most
 * devices report 5-6 bands, not literally 10 -- android.media.audiofx.Equalizer's band layout is
 * fixed by the device/OEM's DSP and can't be subdivided further, so this adapts to however many
 * the device actually has rather than faking extra sliders that wouldn't do anything distinct.
 * Null when the device has no equalizer.
 */
@Composable
internal fun rememberEqualizerBandInfo(): EqualizerBandInfo? = remember {
    var eq: Equalizer? = null
    try {
        eq = Equalizer(0, 0)
        val range = eq.bandLevelRange
        EqualizerBandInfo(
            bandCount = eq.numberOfBands.toInt(),
            minGainDb = range[0] / 100f,
            maxGainDb = range[1] / 100f,
            centerFreqsHz = (0 until eq.numberOfBands).map { eq.getCenterFreq(it.toShort()) / 1000 }
        )
    } catch (e: Exception) {
        null
    } finally {
        eq?.release()
    }
}

/** One vertical slider per band, each with its dB readout above and frequency label below. */
@Composable
internal fun EqualizerBands(
    info: EqualizerBandInfo,
    workingGains: SnapshotStateList<Float>,
    isEnabled: Boolean,
    onSetEqualizer: (Boolean, List<Float>) -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        for (band in 0 until info.bandCount) {
            val freqHz = info.centerFreqsHz.getOrElse(band) { 0 }
            val freqLabel = if (freqHz >= 1000) "${freqHz / 1000}k" else "$freqHz"

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                // Same animate-in-place-via-graphicsLayer treatment as the speed/pitch
                // reset icons above -- always occupies its layout space so appearing
                // doesn't judder the surrounding column, only fades/scales when the band
                // actually drifts off its untouched 0dB point.
                val isBandAtDefault = approxEquals(workingGains[band], 0f)
                ResetButton(
                    isAtDefault = isBandAtDefault,
                    contentDescription = "Reset band to 0dB",
                    tint = MaterialTheme.colorScheme.tertiary,
                    onClick = {
                        workingGains[band] = 0f
                        onSetEqualizer(isEnabled, workingGains.toList())
                    },
                    buttonSize = 18.dp,
                    iconSize = 12.dp
                )
                Text(
                    text = String.format(Locale.US, "%+.0f", workingGains[band]),
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = if (isEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant
                )
                Box(
                    modifier = Modifier
                        .width(28.dp)
                        .height(110.dp)
                ) {
                    VerticalEqSlider(
                        value = workingGains[band],
                        onValueChange = { workingGains[band] = it },
                        onValueChangeFinished = { onSetEqualizer(isEnabled, workingGains.toList()) },
                        valueRange = info.minGainDb..info.maxGainDb,
                        enabled = isEnabled,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.tertiary,
                            activeTrackColor = MaterialTheme.colorScheme.tertiary
                        ),
                        modifier = Modifier.fillMaxSize()
                    )
                }
                Text(
                    text = freqLabel,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 9.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}
