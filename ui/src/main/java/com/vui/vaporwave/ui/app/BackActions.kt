package com.vui.vaporwave.ui.app

import com.vui.vaporwave.model.AppDestination
import com.vui.vaporwave.model.LibraryTab

/** What the back button does right now. */
internal enum class BackAction {
    /** Back from FX Studio / Settings opened out of Now Playing: return to Now Playing and what was under it. */
    ReturnToNowPlayingFromPage,

    /** Back from Files / FX Studio / Settings to the Library's Tracks tab. */
    GoToLibraryTracks,

    /** Back from another Library tab to Tracks. */
    JumpToTracksTab,
    CloseTrackDetails,
    CloseMetadataEditor,
    CloseLibraryDetail,
    CloseSearch,
    CollapseNowPlaying,
}

/** The parts of the app state that decide what back does. */
internal data class BackState(
    val destination: AppDestination,
    val libraryTab: LibraryTab,
    val isNowPlayingExpanded: Boolean,
    val isSearchOpen: Boolean,
    val hasLibraryDetail: Boolean,
    val hasTrackDetails: Boolean,
    val hasMetadataEditor: Boolean,
    /** The page Now Playing handed off to, if back should return there. */
    val returnToFrom: AppDestination?,
    val searchParked: Boolean,
)

/**
 * The one thing back should do, or null when nothing in the app is above the Library's Tracks tab
 * (the system then closes the app). Whatever is drawn on top is closed first: the checks run from
 * the topmost layer down, so back never skips past a layer that is on screen.
 */
internal fun resolveBackAction(state: BackState): BackAction? =
    if (state.isNowPlayingExpanded) {
        BackAction.CollapseNowPlaying
    } else {
        resolvePageBackAction(state) ?: resolveOverlayBackAction(state)
    }

private fun resolvePageBackAction(state: BackState): BackAction? =
    with(state) {
        val nothingAbove = !hasLibraryDetail && !hasTrackDetails && !hasMetadataEditor
        when {
            nothingAbove && canReturnToNowPlaying() -> {
                BackAction.ReturnToNowPlayingFromPage
            }

            nothingAbove && !isSearchOpen && destination != AppDestination.LIBRARY -> {
                BackAction.GoToLibraryTracks
            }

            nothingAbove && !isSearchOpen && libraryTab != LibraryTab.TRACKS -> {
                BackAction.JumpToTracksTab
            }

            else -> {
                null
            }
        }
    }

private fun resolveOverlayBackAction(state: BackState): BackAction? =
    with(state) {
        when {
            hasTrackDetails && !hasMetadataEditor -> BackAction.CloseTrackDetails
            hasMetadataEditor -> BackAction.CloseMetadataEditor
            hasLibraryDetail && !hasTrackDetails -> BackAction.CloseLibraryDetail
            isSearchOpen -> BackAction.CloseSearch
            else -> null
        }
    }

private fun BackState.canReturnToNowPlaying(): Boolean =
    returnToFrom != null && destination == returnToFrom && (!isSearchOpen || searchParked)
