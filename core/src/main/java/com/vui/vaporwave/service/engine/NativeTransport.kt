package com.vui.vaporwave.service.engine

/**
 * The JNI entry points that steer a running engine (cpp/jni/TransportJni.cpp). A handle only exists once
 * [NativeBridge] has loaded the library and created the engine.
 */
internal object NativeTransport {
    external fun nativePlay(handle: Long)

    external fun nativePause(handle: Long)

    external fun nativeSeek(
        handle: Long,
        seconds: Double,
    )

    external fun nativeSetSpeed(
        handle: Long,
        speed: Float,
    )

    external fun nativeSetPitch(
        handle: Long,
        pitch: Float,
    )

    external fun nativeSetDucked(
        handle: Long,
        ducked: Boolean,
    )
}
