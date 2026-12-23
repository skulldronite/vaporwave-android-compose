package com.vui.vaporwave.service.engine

/**
 * An open file for the engine to play. The engine takes over [fd] (it was detached from its
 * ParcelFileDescriptor) and closes it; [length] 0 means "to the end of the file".
 */
internal data class EngineSource(
    val fd: Int,
    val offset: Long = 0,
    val length: Long = 0,
    val mime: String = "",
    val name: String = "",
)

/** What the engine reports at one moment; the two event flags are true only in the first snapshot after they happen. */
internal data class EngineSnapshot(
    val positionSec: Double = 0.0,
    val durationSec: Double = 0.0,
    val playing: Boolean = false,
    val hasTrack: Boolean = false,
    val loading: Boolean = false,
    val underruns: Long = 0,
    /** Audio session of the output stream, for audio effects; 0 while no stream is open. */
    val audioSessionId: Int = 0,
    val trackEnded: Boolean = false,
    val loadFailed: Boolean = false,
)

/** How the engine's output sounds, as opposed to what it plays. */
internal interface EngineSound {
    fun setSpeed(speed: Float)

    fun setPitch(pitch: Float)

    fun setDucked(ducked: Boolean)
}

/** The playback engine as [EnginePlayer] sees it, so it can be replaced by a fake in unit tests. */
internal interface EngineBackend : EngineSound {
    fun load(
        source: EngineSource,
        hintSec: Double,
        startSec: Double,
        autoplay: Boolean,
    )

    fun clear()

    fun play()

    fun pause()

    fun seek(seconds: Double)

    fun snapshot(): EngineSnapshot

    fun positionSec(): Double

    fun release()
}
