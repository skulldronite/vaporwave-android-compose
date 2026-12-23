package com.vui.vaporwave.service.engine

internal class NativeSound(
    private val handle: NativeHandle,
) : EngineSound {
    override fun setSpeed(speed: Float) = handle.ifOpen { NativeTransport.nativeSetSpeed(it, speed) }

    override fun setPitch(pitch: Float) = handle.ifOpen { NativeTransport.nativeSetPitch(it, pitch) }

    override fun setDucked(ducked: Boolean) = handle.ifOpen { NativeTransport.nativeSetDucked(it, ducked) }
}
