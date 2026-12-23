package com.vui.vaporwave.service.engine

import androidx.media3.common.AdPlaybackState
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi

/** One window/period per stable queue entry; both the controller and the engine walk this order. */
@androidx.annotation.OptIn(UnstableApi::class)
internal class QueueTimeline(
    private val entries: List<QueueModel.Entry<MediaItem>>,
    private val order: List<Int>,
    private val current: Int,
    private val durationUs: Long,
) : IdentityTimeline() {
    private val indices = entries.withIndex().associate { it.value.uid to it.index }
    private val playOrder = PlayOrder(order)

    override fun getWindowCount(): Int = entries.size

    override fun getPeriodCount(): Int = entries.size

    override fun getWindow(
        index: Int,
        window: Window,
        defaultPositionProjectionUs: Long,
    ): Window =
        window.set(
            entries[index].uid,
            entries[index].item,
            null,
            C.TIME_UNSET,
            C.TIME_UNSET,
            C.TIME_UNSET,
            true,
            false,
            null,
            0,
            duration(index),
            index,
            index,
            0,
        )

    override fun getPeriod(
        index: Int,
        period: Period,
        setIds: Boolean,
    ): Period =
        period.set(
            if (setIds) entries[index].uid else null,
            if (setIds) entries[index].uid else null,
            index,
            duration(index),
            0,
            AdPlaybackState.NONE,
            false,
        )

    override fun getIndexOfPeriod(uid: Any): Int = indices[uid] ?: C.INDEX_UNSET

    override fun getUidOfPeriod(periodIndex: Int): Any = entries[periodIndex].uid

    override fun getFirstWindowIndex(shuffleModeEnabled: Boolean): Int = playOrder.first(shuffleModeEnabled)

    override fun getLastWindowIndex(shuffleModeEnabled: Boolean): Int = playOrder.last(shuffleModeEnabled)

    override fun getNextWindowIndex(
        windowIndex: Int,
        repeatMode: Int,
        shuffleModeEnabled: Boolean,
    ): Int {
        require(windowIndex in entries.indices)
        return playOrder.adjacent(windowIndex, repeatMode, shuffleModeEnabled, 1)
    }

    override fun getPreviousWindowIndex(
        windowIndex: Int,
        repeatMode: Int,
        shuffleModeEnabled: Boolean,
    ): Int {
        require(windowIndex in entries.indices)
        return playOrder.adjacent(windowIndex, repeatMode, shuffleModeEnabled, -1)
    }

    private fun duration(index: Int): Long = if (index == current) durationUs else C.TIME_UNSET
}
