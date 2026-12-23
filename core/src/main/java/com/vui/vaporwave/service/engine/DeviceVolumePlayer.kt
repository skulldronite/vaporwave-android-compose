package com.vui.vaporwave.service.engine

import android.content.Context
import android.media.AudioManager
import android.os.Looper
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** The device-volume half of the player, and the base for running its synchronous commands. */
@androidx.annotation.OptIn(UnstableApi::class)
internal abstract class DeviceVolumePlayer(
    context: Context,
) : SimpleBasePlayer(Looper.getMainLooper()) {
    protected val volume = DeviceVolume(context)

    override fun handleSetDeviceVolume(
        deviceVolume: Int,
        flags: Int,
    ) = command { volume.set(deviceVolume, flags) }

    override fun handleIncreaseDeviceVolume(flags: Int) = command { volume.adjust(AudioManager.ADJUST_RAISE, flags) }

    override fun handleDecreaseDeviceVolume(flags: Int) = command { volume.adjust(AudioManager.ADJUST_LOWER, flags) }

    override fun handleSetDeviceMuted(
        muted: Boolean,
        flags: Int,
    ) = command {
        volume.adjust(if (muted) AudioManager.ADJUST_MUTE else AudioManager.ADJUST_UNMUTE, flags)
    }

    protected inline fun command(action: () -> Unit): ListenableFuture<*> {
        action()
        return Futures.immediateVoidFuture()
    }
}
