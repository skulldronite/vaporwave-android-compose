package com.vui.vaporwave.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList

/**
 * The tracks matching [query]. The two always belong together, which a separately debounced query would not guarantee.
 */
@Immutable
data class SearchOutcome(
    val query: String,
    val tracks: ImmutableList<AudioTrack>,
)
