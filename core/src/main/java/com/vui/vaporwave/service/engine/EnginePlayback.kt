package com.vui.vaporwave.service.engine

import android.os.Handler
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player

private const val ENGINE_POLL_INTERVAL_MS = 250L
private const val MILLIS_PER_SECOND = 1000.0

/** Transport, descriptor generations and native events. All methods run on the application looper. */
@androidx.annotation.OptIn(androidx.media3.common.util.UnstableApi::class)
internal class EnginePlayback(
    override val backend: EngineBackend,
    private val loader: SourceLoader,
    private val handler: Handler,
    private val onChanged: () -> Unit,
) : EngineTransportHost {
    val queue = QueueModel<MediaItem>()
    override lateinit var focus: PlaybackFocus
    var snapshot = EngineSnapshot()
        private set
    val transport = EngineTransport(this)
    val prepared get() = transport.prepared
    val wantsPlay get() = transport.wantsPlay
    val suppressed get() = transport.suppressed
    val ended get() = transport.ended
    val error get() = transport.error
    val parameters get() = transport.parameters
    val reason get() = transport.reason
    var discontinuity: Int? = null
    override var startPositionMs = 0L
        private set
    private var generation = 0L
    private var loadedUid: Long? = null
    private var opening = false
    private var released = false
    override val isOpening get() = opening
    override val hasLoadedItem get() = loadedUid != null
    override val hasCurrentItem get() = queue.currentIndex >= 0

    override fun changed() = onChanged()

    private val poll =
        object : Runnable {
            override fun run() {
                if (released) return
                sample()
                val events = snapshot
                snapshot = snapshot.copy(trackEnded = false, loadFailed = false)
                when {
                    events.loadFailed -> {
                        fail(IllegalStateException("Audio decoder could not open this track"))
                    }

                    events.trackEnded -> {
                        val next = queue.nextIndex(automatic = true)
                        if (next < 0) {
                            transport.markEnded()
                            focus.abandon()
                        } else {
                            queue.select(next)
                            discontinuity = Player.DISCONTINUITY_REASON_AUTO_TRANSITION
                            loadCurrent(0)
                        }
                    }
                }
                focus.setPlaying(prepared && wantsPlay && !suppressed && !ended)
                changed()
                handler.postDelayed(this, ENGINE_POLL_INTERVAL_MS)
            }
        }

    fun startPolling() {
        handler.post(poll)
    }

    override fun positionMs(): Long =
        when {
            opening || !snapshot.hasTrack -> startPositionMs
            else -> (backend.positionSec() * MILLIS_PER_SECOND).toLong().coerceAtLeast(0)
        }

    fun setItems(
        items: List<MediaItem>,
        index: Int,
        positionMs: Long,
    ) {
        val oldPosition = this.positionMs()
        val oldIndex = queue.currentIndex
        queue.set(items, if (index == C.INDEX_UNSET) oldIndex.coerceAtLeast(0) else index)
        val position = if (index == C.INDEX_UNSET) oldPosition else positionMs.coerceAtLeast(0)
        reset(position)
        if (prepared) loadCurrent(position)
    }

    fun edit(operation: () -> Unit) {
        val oldUid = queue.entries.getOrNull(queue.currentIndex)?.uid
        operation()
        val newUid = queue.entries.getOrNull(queue.currentIndex)?.uid
        if (oldUid != newUid) {
            reset(0)
            discontinuity = Player.DISCONTINUITY_REASON_REMOVE
            if (prepared) loadCurrent(0)
        }
    }

    fun seek(
        index: Int,
        position: Long,
    ) {
        if (index !in queue.entries.indices) return
        val target = position.coerceAtLeast(0)
        transport.clearFailure()
        if (index != queue.currentIndex || loadedUid == null) {
            queue.select(index)
            reset(target)
            if (prepared) loadCurrent(target)
        } else {
            startPositionMs = target
            if (!opening) backend.seek(target / MILLIS_PER_SECOND)
            snapshot = snapshot.copy(positionSec = target / MILLIS_PER_SECOND, trackEnded = false)
        }
        // EOF stops the native transport, possibly just before polling observes its ended event.
        if (wantsPlay && prepared && !suppressed) transport.setPlaying(true)
    }

    fun release() {
        released = true
        generation++
        handler.removeCallbacks(poll)
        focus.release()
        loader.release()
        backend.release()
    }

    override fun reset(position: Long) {
        generation++
        loadedUid = null
        opening = false
        startPositionMs = position
        transport.clearFailure()
        backend.clear()
        snapshot = EngineSnapshot()
    }

    override fun loadCurrent(position: Long) {
        val entry = queue.entries.getOrNull(queue.currentIndex) ?: return
        reset(position)
        val serial = generation
        loadedUid = entry.uid
        opening = true
        loader.open(entry.item) { result ->
            if (released || generation != serial) {
                result.getOrNull()?.closeDescriptor()
                return@open
            }
            opening = false
            val _ =
                result.fold(
                    onSuccess = { source ->
                        val autoplay = wantsPlay && !suppressed
                        runCatching {
                            backend.load(source, 0.0, startPositionMs / MILLIS_PER_SECOND, autoplay)
                            sample()
                        }.onFailure(::fail)
                    },
                    onFailure = ::fail,
                )
            changed()
        }
    }

    override fun fail(cause: Throwable) {
        loadedUid = null
        opening = false
        transport.fail(cause)
    }

    // Commands may sample before the poll. Preserve one-shot events until the poll handles them.
    override fun sample() {
        val next = backend.snapshot()
        snapshot =
            next.copy(
                trackEnded = next.trackEnded || snapshot.trackEnded,
                loadFailed = next.loadFailed || snapshot.loadFailed,
            )
    }
}
