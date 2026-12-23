package com.vui.vaporwave.model

import androidx.compose.runtime.Immutable

/**
 * The tracks matching [query]. The two always belong together, which a separately debounced query would not guarantee.
 */
@Immutable
data class SearchOutcome(
    val query: String,
    val tracks: List<AudioTrack>,
)
