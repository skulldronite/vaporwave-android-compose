package com.vui.vaporwave.service.engine

import android.content.Context
import android.media.AudioManager
import androidx.media3.common.DeviceInfo
import androidx.media3.common.util.UnstableApi

@androidx.annotation.OptIn(UnstableApi::class)
internal class DeviceVolume(
    context: Context,
) {
    private val audio = context.getSystemService(AudioManager::class.java)
    val info: DeviceInfo =
        DeviceInfo
            .Builder(DeviceInfo.PLAYBACK_TYPE_LOCAL)
            .setMinVolume(audio.getStreamMinVolume(AudioManager.STREAM_MUSIC))
            .setMaxVolume(audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC))
            .build()
    val volume: Int get() = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
    val muted: Boolean get() = audio.isStreamMute(AudioManager.STREAM_MUSIC)

    fun set(
        volume: Int,
        flags: Int,
    ) = audio.setStreamVolume(
        AudioManager.STREAM_MUSIC,
        volume.coerceIn(info.minVolume, info.maxVolume),
        flags,
    )

    fun adjust(
        direction: Int,
        flags: Int,
    ) = audio.adjustStreamVolume(AudioManager.STREAM_MUSIC, direction, flags)
}
