package com.vui.vaporwave.service.engine

/** The C++ engine (Oboe output, SignalSmith time-stretch) behind [EngineBackend]. */
internal class NativeEngine private constructor(
    private val handle: NativeHandle,
) : EngineBackend,
    EngineSound by NativeSound(handle) {
    private val values = DoubleArray(SNAPSHOT_SIZE)

    override fun load(
        source: EngineSource,
        hintSec: Double,
        startSec: Double,
        autoplay: Boolean,
    ) {
        if (!handle.isOpen) {
            source.closeDescriptor()
            return
        }
        NativeBridge.nativeLoad(
            handle.value,
            source.fd,
            source.offset,
            source.length,
            source.mime,
            source.name,
            hintSec,
            startSec,
            autoplay,
        )
        if (autoplay) check(NativeBridge.nativeEnsureOutput(handle.value)) { "Audio output is unavailable" }
    }

    override fun clear() = handle.ifOpen { NativeBridge.nativeClear(it) }

    override fun play() =
        handle.ifOpen {
            NativeTransport.nativePlay(it)
            check(NativeBridge.nativeEnsureOutput(it)) { "Audio output is unavailable" }
        }

    override fun pause() = handle.ifOpen { NativeTransport.nativePause(it) }

    override fun seek(seconds: Double) = handle.ifOpen { NativeTransport.nativeSeek(it, seconds) }

    override fun positionSec(): Double = if (handle.isOpen) NativeBridge.nativePosition(handle.value) else 0.0

    override fun snapshot(): EngineSnapshot {
        if (!handle.isOpen) return EngineSnapshot()
        NativeBridge.nativeSnapshot(handle.value, values)
        val flags = values[FLAGS].toInt()
        val events = values[EVENTS].toInt()
        return EngineSnapshot(
            positionSec = values[POSITION],
            durationSec = values[DURATION],
            playing = flags and FLAG_PLAYING != 0,
            hasTrack = flags and FLAG_HAS_TRACK != 0,
            loading = flags and FLAG_LOADING != 0,
            underruns = values[UNDERRUNS].toLong(),
            audioSessionId = values[SESSION].toInt(),
            trackEnded = events and EVENT_ENDED != 0,
            loadFailed = events and EVENT_LOAD_FAILED != 0,
        )
    }

    override fun release() {
        val old = handle.take()
        if (old != 0L) NativeBridge.nativeDestroy(old)
    }

    /** Pulls audio without a device, as the output stream would; for instrumented tests. */
    fun render(
        out: FloatArray,
        frames: Int,
    ) = handle.ifOpen { NativeBridge.nativeRender(it, out, frames) }

    companion object {
        private const val SNAPSHOT_SIZE = 6
        private const val POSITION = 0
        private const val DURATION = 1
        private const val FLAGS = 2
        private const val UNDERRUNS = 3
        private const val SESSION = 4
        private const val EVENTS = 5
        private const val FLAG_PLAYING = 1
        private const val FLAG_HAS_TRACK = 2
        private const val FLAG_LOADING = 4
        private const val EVENT_ENDED = 1
        private const val EVENT_LOAD_FAILED = 2

        /** Starts an engine, or returns null if the native library is missing, outdated or cannot start. */
        fun create(): NativeEngine? {
            val loaded = runCatching { NativeBridge.isCompatible() }.getOrDefault(false)
            if (!loaded) return null
            val handle = NativeBridge.nativeCreate()
            return if (handle == 0L) null else NativeEngine(NativeHandle(handle))
        }
    }
}
