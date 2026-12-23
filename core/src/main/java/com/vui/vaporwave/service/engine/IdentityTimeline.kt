package com.vui.vaporwave.service.engine

import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi

/** Timeline's structural equality scans all windows. Each instance here is an immutable version. */
@androidx.annotation.OptIn(UnstableApi::class)
internal abstract class IdentityTimeline : Timeline() {
    override fun equals(other: Any?): Boolean = this === other

    override fun hashCode(): Int = System.identityHashCode(this)
}
