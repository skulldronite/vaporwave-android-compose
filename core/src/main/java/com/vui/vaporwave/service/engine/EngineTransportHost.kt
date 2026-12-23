package com.vui.vaporwave.service.engine

/** Queue/loading operations required by transport commands, all on the application looper. */
internal interface EngineTransportHost {
    val backend: EngineBackend
    val focus: PlaybackFocus
    val startPositionMs: Long
    val isOpening: Boolean
    val hasLoadedItem: Boolean
    val hasCurrentItem: Boolean

    fun loadCurrent(position: Long)

    fun reset(position: Long)

    fun positionMs(): Long

    fun sample()

    fun changed()

    fun fail(cause: Throwable)
}
