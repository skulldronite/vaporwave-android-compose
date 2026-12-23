package com.vui.vaporwave.ui.screens.effects

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.rememberIsLandscape
import kotlinx.collections.immutable.ImmutableList

private const val EQ_HEADER_WEIGHT = 0.36f
private const val EQ_BANDS_WEIGHT = 0.64f

/**
 * A tile underneath the tempo/pitch card for a real, hardware-backed equalizer -- attaches
 * android.media.audiofx.Equalizer to the playback session inside VaporwavePlaybackService (see
 * that file's comment for why it can't live here) via a custom session command. Off by default;
 * enabling it warns that layering this on top of the device's own OEM sound enhancements can
 * cause glitches, since both are independent DSP effects fighting over the same audio session.
 */
@Composable
internal fun EqualizerCard(
    isEnabled: Boolean,
    bandGains: ImmutableList<Float>,
    onSetEqualizer: (Boolean, List<Float>) -> Unit,
    modifier: Modifier = Modifier,
) {
    val support = rememberEqualizerSupport()
    val bandInfo = (support as? EqualizerSupport.Available)?.info
    var showWarningDialog by remember { mutableStateOf(false) }

    // Local working copy for immediate slider feedback, matching the speed/pitch sliders' own
    // drag-locally-commit-on-release pattern. Keyed on bandInfo (computed once) rather than on
    // bandGains itself -- this screen is also mounted, invisibly, in the 0dp pre-warm box before
    // the persisted gains finish loading from disk, and re-keying on bandGains would otherwise
    // reset this list back to flat zeros the moment that late load lands, wiping out whatever the
    // user had just been dragging in the real, visible instance.
    val draft = rememberEqualizerDraft(bandInfo, bandGains)
    val workingGains = draft.values

    if (showWarningDialog) {
        EqualizerWarningDialog(
            onDismiss = { showWarningDialog = false },
            onEnable = { onSetEqualizer(true, workingGains.toList()) },
        )
    }

    val header: @Composable () -> Unit = {
        EqualizerHeader(
            title = if (bandInfo != null) "${bandInfo.bandCount}-Band Equalizer" else "Equalizer",
            isEnabled = isEnabled,
            switchEnabled = bandInfo != null,
            onToggle = { turningOn ->
                if (turningOn) {
                    showWarningDialog = true
                } else {
                    onSetEqualizer(false, workingGains.toList())
                }
            },
        )
    }
    val bands: @Composable () -> Unit = {
        if (bandInfo != null) EqualizerBands(bandInfo, draft, isEnabled, onSetEqualizer)
    }

    EqualizerLayout(support is EqualizerSupport.Unsupported, bandInfo != null, header, bands, modifier)
}

@Composable
private fun EqualizerHeader(
    title: String,
    isEnabled: Boolean,
    switchEnabled: Boolean,
    onToggle: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Default.GraphicEq,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.tertiary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
        Switch(
            checked = isEnabled,
            onCheckedChange = onToggle,
            enabled = switchEnabled,
        )
    }
}

@Composable
private fun NotSupportedNote() {
    Text(
        text = "Not supported on this device.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
private fun EqualizerWarningDialog(
    onDismiss: () -> Unit,
    onEnable: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = { onDismiss() },
        title = { Text("Enable Equalizer?") },
        text = {
            Text(
                "Using this equalizer on top of your device's built-in (OEM) sound " +
                    "enhancements could cause audio glitches or unexpected behavior. If you " +
                    "notice issues, try disabling your device's own sound effects first.",
            )
        },
        confirmButton = {
            TextButton(onClick = {
                onDismiss()
                onEnable()
            }) {
                Text("Enable Anyway")
            }
        },
        dismissButton = {
            TextButton(onClick = { onDismiss() }) {
                Text("Cancel")
            }
        },
    )
}

@Composable
private fun EqualizerLayout(
    isUnsupported: Boolean,
    hasBands: Boolean,
    header: @Composable () -> Unit,
    bands: @Composable () -> Unit,
    modifier: Modifier = Modifier,
) {
    val currentHeader = rememberUpdatedState(header)
    val currentBands = rememberUpdatedState(bands)
    val movableHeader = remember { movableContentOf { currentHeader.value() } }
    val movableBands = remember { movableContentOf { currentBands.value() } }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
    ) {
        if (rememberIsLandscape()) {
            // Landscape: title + switch on the left, the band sliders on the right.
            Row(
                modifier = Modifier.padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(EQ_HEADER_WEIGHT)) {
                    movableHeader()
                    if (isUnsupported) {
                        Spacer(modifier = Modifier.height(8.dp))
                        NotSupportedNote()
                    }
                }
                if (hasBands) {
                    Spacer(modifier = Modifier.width(16.dp))
                    Box(modifier = Modifier.weight(EQ_BANDS_WEIGHT)) {
                        movableBands()
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(16.dp)) {
                movableHeader()

                if (isUnsupported) {
                    Spacer(modifier = Modifier.height(8.dp))
                    NotSupportedNote()
                } else if (hasBands) {
                    Spacer(modifier = Modifier.height(16.dp))
                    movableBands()
                }
            }
        }
    }
}
