package com.vui.vaporwave.model

import androidx.compose.runtime.Immutable

/** One line of synced lyrics, timestamped to the position (ms) it should become active at. */
@Immutable
data class LyricLine(
    val timestampMs: Long,
    val text: String,
)
