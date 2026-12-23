package com.vui.vaporwave.ui.app

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData

/**
 * The contents of one level of the library-detail overlay: an artist page, or a track list for an
 * album, playlist, spotlight category or genre. Each kind is its own composable that collects only
 * the library data it shows, so a change elsewhere (play statistics, say, which change on every
 * track) doesn't make an unrelated page redo its work.
 */
@Composable
fun LibraryDetailPage(
    detail: LibraryDetail,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    metadata: MetadataEditing,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    when (detail) {
        is LibraryDetail.Artist -> {
            ArtistDetailPage(
                detail,
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                bottomContentPadding,
            )
        }

        is LibraryDetail.Album -> {
            AlbumDetailPage(
                detail,
                playback,
                navigation,
                userData,
                library,
                metadata,
                playbackQueue,
                transport,
                bottomContentPadding,
            )
        }

        is LibraryDetail.PlaylistDetail, is LibraryDetail.Spotlight, is LibraryDetail.Genre -> {
            CollectionDetailPage(
                detail,
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                bottomContentPadding,
            )
        }
    }
}

/** The pages that are a list of tracks gathered by something other than an album. */
@Composable
private fun CollectionDetailPage(
    detail: LibraryDetail,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    playbackQueue: QueueController,
    transport: TransportControls,
    bottomContentPadding: Dp,
) {
    when (detail) {
        is LibraryDetail.PlaylistDetail -> {
            PlaylistDetailPage(
                detail,
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                bottomContentPadding,
            )
        }

        is LibraryDetail.Spotlight -> {
            SpotlightDetailPage(
                detail,
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                bottomContentPadding,
            )
        }

        is LibraryDetail.Genre -> {
            GenreDetailPage(
                detail,
                playback,
                navigation,
                userData,
                library,
                playbackQueue,
                transport,
                bottomContentPadding,
            )
        }

        is LibraryDetail.Artist, is LibraryDetail.Album -> {}
    }
}

/** What a detail page keeps clear of: the status bar and, in landscape, a punch-hole or notch on a side edge. */
@Composable
internal fun detailPageInsets(): WindowInsets =
    WindowInsets.statusBars.union(WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal))
