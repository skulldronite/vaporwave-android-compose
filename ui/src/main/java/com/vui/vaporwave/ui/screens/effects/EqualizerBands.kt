package com.vui.vaporwave.ui.screens.effects

import android.content.Context
import android.media.AudioManager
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.mediaAccess
import com.vui.vaporwave.ui.playback.approxEquals
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.roundToInt

private const val MILLIBELS_PER_DECIBEL = 100
private const val FREQUENCY_SCALE = 1_000

/** The device's real EQ capabilities -- fixed properties of its DSP, not of any playback session. */
internal data class EqualizerBandInfo(
    val bandCount: Int,
    val minGainDb: Float,
    val maxGainDb: Float,
    val centerFreqsHz: ImmutableList<Int>,
)

/** Whether the device's equalizer has been queried yet, and what it offers. */
internal sealed interface EqualizerSupport {
    data object Checking : EqualizerSupport

    data object Unsupported : EqualizerSupport

    data class Available(
        val info: EqualizerBandInfo,
    ) : EqualizerSupport
}

// A device's capabilities never change, so a successful read is kept for the life of the process.
// A failed one is not: it may only have been the audio service being busy, and caching it would
// hide the equalizer until the app restarts.
private var cachedSupport: EqualizerSupport.Available? = null

/**
 * Reads the device's equalizer capabilities off the main thread (creating the effect binds to the
 * audio service). Most devices report 5-6 bands, not literally 10 -- android.media.audiofx.Equalizer's
 * band layout is fixed by the device's DSP, so this adapts to however many it has.
 */
@Composable
internal fun rememberEqualizerSupport(): EqualizerSupport {
    val context = LocalContext.current.applicationContext
    val support by produceState<EqualizerSupport>(cachedSupport ?: EqualizerSupport.Checking) {
        if (value is EqualizerSupport.Checking) {
            val result = withContext(Dispatchers.Default) { queryEqualizerSupport(context) }
            if (result is EqualizerSupport.Available) cachedSupport = result
            value = result
        }
    }
    return support
}

/**
 * Reads the capabilities from an effect on a fresh, unused audio session: it touches no playing
 * track, and does not rely on session 0 (the global output mix), which Android has deprecated for
 * effects. Session 0 is only a fallback.
 */
private fun queryEqualizerSupport(context: Context): EqualizerSupport {
    val audioManager = context.getSystemService(AudioManager::class.java)
    val sessions = listOfNotNull(audioManager?.generateAudioSessionId()?.takeIf { it > 0 }, 0)
    for (session in sessions) {
        readCapabilities(session)?.let { return EqualizerSupport.Available(it) }
    }
    return EqualizerSupport.Unsupported
}

private fun readCapabilities(session: Int): EqualizerBandInfo? {
    var eq: Equalizer? = null
    return try {
        mediaAccess("Read device equalizer capabilities") {
            val probe = Equalizer(0, session)
            eq = probe
            val range = probe.bandLevelRange
            val bands = probe.numberOfBands
            EqualizerBandInfo(
                bandCount = bands.toInt(),
                minGainDb = range[0] / MILLIBELS_PER_DECIBEL.toFloat(),
                maxGainDb = range[1] / MILLIBELS_PER_DECIBEL.toFloat(),
                centerFreqsHz =
                    (0 until bands)
                        .map { probe.getCenterFreq(it.toShort()) / FREQUENCY_SCALE }
                        .toImmutableList(),
            )
        }.getOrNull()
    } finally {
        mediaAccess("Release equalizer capability probe") { eq?.release() }
    }
}

private fun formatGainDb(gainDb: Float): String {
    val rounded = gainDb.roundToInt()
    return if (rounded > 0) "+$rounded" else rounded.toString()
}

/** "60", "910", "3.6k", "14k": whole kilohertz are shown without a decimal. */
private fun formatFrequency(hz: Int): String =
    when {
        hz < FREQUENCY_SCALE -> hz.toString()
        hz % FREQUENCY_SCALE == 0 -> "${hz / FREQUENCY_SCALE}k"
        else -> String.format(Locale.US, "%.1fk", hz / FREQUENCY_SCALE.toFloat())
    }

/** The same frequency in words, for screen readers. */
private fun spokenFrequency(hz: Int): String =
    when {
        hz < FREQUENCY_SCALE -> "$hz hertz"
        hz % FREQUENCY_SCALE == 0 -> "${hz / FREQUENCY_SCALE} kilohertz"
        else -> String.format(Locale.US, "%.1f kilohertz", hz / FREQUENCY_SCALE.toFloat())
    }

/** One vertical slider per band, each with its dB readout above and frequency label below. */
@Composable
internal fun EqualizerBands(
    info: EqualizerBandInfo,
    draft: EqualizerDraft,
    isEnabled: Boolean,
    onSetEqualizer: (Boolean, List<Float>) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        for (band in 0 until info.bandCount) {
            EqualizerBand(band, info, draft, isEnabled, onSetEqualizer)
        }
    }
}

// One band in its own composable, so dragging a slider recomposes only that band: the gain is
// read here, not in the loop above.
@Composable
private fun EqualizerBand(
    band: Int,
    info: EqualizerBandInfo,
    draft: EqualizerDraft,
    isEnabled: Boolean,
    onSetEqualizer: (Boolean, List<Float>) -> Unit,
) {
    val freqHz = info.centerFreqsHz.getOrElse(band) { 0 }
    val gain = draft.values[band]
    val gainLabel = formatGainDb(gain)
    val spokenName = "${spokenFrequency(freqHz)} band"

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        // Always occupies its layout space so appearing doesn't judder the surrounding column;
        // it only fades and scales in when the band drifts off its untouched 0 dB point.
        ResetButton(
            isAtDefault = gain.approxEquals(0f),
            contentDescription = "Reset $spokenName to 0 decibels",
            tint = MaterialTheme.colorScheme.tertiary,
            onClick = {
                draft.set(band, 0f)
                onSetEqualizer(isEnabled, draft.values.toList())
            },
            buttonSize = 18.dp,
            iconSize = 12.dp,
        )
        Text(
            text = gainLabel,
            style = MaterialTheme.typography.labelSmall,
            color = if (isEnabled) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier =
                Modifier
                    .width(28.dp)
                    .height(110.dp)
                    // Merged so a screen reader says which band the slider belongs to and its level in dB.
                    .semantics(mergeDescendants = true) {
                        contentDescription = spokenName
                        stateDescription = "$gainLabel decibels"
                    },
        ) {
            VerticalEqSlider(
                value = gain,
                onValueChange = { draft.set(band, it) },
                onValueChangeFinished = { onSetEqualizer(isEnabled, draft.values.toList()) },
                valueRange = info.minGainDb..info.maxGainDb,
                enabled = isEnabled,
                colors =
                    SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.tertiary,
                        activeTrackColor = MaterialTheme.colorScheme.tertiary,
                    ),
                modifier = Modifier.fillMaxSize(),
            )
        }
        Text(
            text = formatFrequency(freqHz),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
