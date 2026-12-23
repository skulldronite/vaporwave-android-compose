package com.vui.vaporwave.ui.state

import androidx.compose.runtime.Stable
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LibraryDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/** The detail back stack and track-details target, independent of destination/search navigation. */
@Stable
class NavigationOverlays {
    private val _libraryDetailStack = MutableStateFlow<List<LibraryDetail>>(emptyList())
    val libraryDetailStack: StateFlow<List<LibraryDetail>> = _libraryDetailStack.asStateFlow()
    private val _trackDetailsTarget = MutableStateFlow<AudioTrack?>(null)
    val trackDetailsTarget: StateFlow<AudioTrack?> = _trackDetailsTarget.asStateFlow()

    fun openLibraryDetail(detail: LibraryDetail) {
        _libraryDetailStack.update { it + detail }
    }

    /** Replaces the whole detail stack after a page opened over it. */
    fun setLibraryDetailStack(stack: List<LibraryDetail>) {
        _libraryDetailStack.value = stack
    }

    /** Pops the top entry, closing the overlay only when the stack is empty. */
    fun closeLibraryDetail() {
        _libraryDetailStack.update { it.dropLast(1) }
    }

    fun openTrackDetails(track: AudioTrack) {
        _trackDetailsTarget.value = track
    }

    fun closeTrackDetails() {
        _trackDetailsTarget.value = null
    }
}
