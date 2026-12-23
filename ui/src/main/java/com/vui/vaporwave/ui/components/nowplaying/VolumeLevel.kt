package com.vui.vaporwave.ui.components.nowplaying

private const val QUIET_VOLUME_MAX = 30
private const val MEDIUM_VOLUME_MAX = 70
private const val LOUD_ICON_LEVEL = 3

/** Which of the volume icon's four levels (0 = muted .. 3 = loud) shows for [percent] of the maximum volume. */
internal fun volumeLevel(percent: Int): Int =
    when {
        percent <= 0 -> 0
        percent <= QUIET_VOLUME_MAX -> 1
        percent <= MEDIUM_VOLUME_MAX -> 2
        else -> LOUD_ICON_LEVEL
    }
