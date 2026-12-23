package com.vui.vaporwave.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

@Immutable
data class Playlist(
    val id: Long,
    val name: String,
    val trackIds: ImmutableList<Long> = persistentListOf(),
    /** Id of the track whose artwork stands in for this playlist's own; null means "not chosen
     *  yet", falling back to the first track's artwork. */
    val artworkTrackId: Long? = null,
)
