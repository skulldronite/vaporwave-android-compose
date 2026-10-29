package com.vui.vaporwave.ui.components.nowplaying

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioManager
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlin.math.roundToInt

/**
 * Live handle on the real AudioManager media stream -- half the slider bound to [volume] means
 * half the actual system media volume, the same way the hardware rocker or the system's own
 * volume dialog behaves, rather than an app-side gain layered on top of it. [maxVolume] is
 * whatever the device's own STREAM_MUSIC step count is: fixed by the OS/OEM and not something an
 * app can exceed, so this reads it live instead of assuming a fixed range -- some devices expose
 * noticeably more steps than others.
 */
internal class VolumeState(private val audioManager: AudioManager) {
    val maxVolume = audioManager.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
    var volume by mutableIntStateOf(audioManager.getStreamVolume(AudioManager.STREAM_MUSIC))
        private set

    // The device's real step index, rescaled to a universal 0-100 so it reads the same
    // regardless of how many steps this particular device's STREAM_MUSIC actually has (e.g. a
    // device with 15 steps and one with 30 both show "50" at the halfway point).
    val volumePercent: Int
        get() = (volume * 100f / maxVolume).roundToInt()

    fun refreshFromSystem() {
        volume = audioManager.getStreamVolume(AudioManager.STREAM_MUSIC)
    }
}

/**
 * Keeps [VolumeState] in sync if the volume changes from outside this sheet -- the hardware
 * rocker, another app, or a Bluetooth device's own volume control.
 */
@Composable
internal fun rememberVolumeState(): VolumeState {
    val context = LocalContext.current
    val audioManager = remember { context.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val state = remember { VolumeState(audioManager) }

    DisposableEffect(Unit) {
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(receiverContext: Context, intent: Intent) {
                state.refreshFromSystem()
            }
        }
        // AudioManager.VOLUME_CHANGED_ACTION is a hidden/non-public constant -- its literal
        // value is stable API surface (system apps like Samsung Music rely on the same
        // broadcast), just not exposed as a symbol in the public SDK.
        ContextCompat.registerReceiver(
            context,
            receiver,
            IntentFilter("android.media.VOLUME_CHANGED_ACTION"),
            ContextCompat.RECEIVER_NOT_EXPORTED
        )
        onDispose { context.unregisterReceiver(receiver) }
    }

    return state
}
