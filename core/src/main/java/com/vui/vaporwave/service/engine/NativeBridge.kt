package com.vui.vaporwave.service.engine

/**
 * The raw JNI entry points of the native playback engine (cpp/jni/EngineJni.cpp). Use [NativeEngine], which
 * wraps these for the rest of the app; the first access to this object loads the library.
 */
internal object NativeBridge {
    /** Must equal `kNativeApiVersion` in cpp/jni/EngineJni.cpp. */
    const val EXPECTED_API_VERSION = 5

    init {
        System.loadLibrary("vaporwave_engine")
    }

    /** False means the library and the app are out of step. */
    fun isCompatible(): Boolean = nativeApiVersion() == EXPECTED_API_VERSION

    external fun nativeApiVersion(): Int

    external fun nativeCreate(): Long

    external fun nativeDestroy(handle: Long)

    external fun nativeEnsureOutput(handle: Long): Boolean

    external fun nativeLoad(
        handle: Long,
        fd: Int,
        offset: Long,
        length: Long,
        mime: String,
        name: String,
        hintSec: Double,
        startSec: Double,
        autoplay: Boolean,
    )

    external fun nativeClear(handle: Long)

    external fun nativeSnapshot(
        handle: Long,
        out: DoubleArray,
    )

    external fun nativePosition(handle: Long): Double

    external fun nativeRender(
        handle: Long,
        out: FloatArray,
        frames: Int,
    )
}
