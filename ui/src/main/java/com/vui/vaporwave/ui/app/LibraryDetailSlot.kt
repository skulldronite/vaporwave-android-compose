package com.vui.vaporwave.ui.app

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.LibraryDetail
import com.vui.vaporwave.ui.playback.PlaybackStatus
import com.vui.vaporwave.ui.playback.QueueController
import com.vui.vaporwave.ui.playback.TransportControls
import com.vui.vaporwave.ui.state.LibraryState
import com.vui.vaporwave.ui.state.MetadataEditing
import com.vui.vaporwave.ui.state.NavigationState
import com.vui.vaporwave.ui.state.UserData

/** A page and its own measured mini player, owned by a saveable stack slot. */
@Composable
internal fun LibraryDetailSlot(
    detail: LibraryDetail,
    playback: PlaybackStatus,
    navigation: NavigationState,
    userData: UserData,
    library: LibraryState,
    metadata: MetadataEditing,
    playbackQueue: QueueController,
    transport: TransportControls,
    sheet: SheetController,
    hasCurrentTrack: Boolean,
    modifier: Modifier = Modifier,
) {
    Box(modifier = modifier.fillMaxSize()) {
        // The MiniPlayer is a sibling of the page, not wired through a Scaffold, so its measured
        // height (it varies with the navigation bar style) becomes the list's bottom padding.
        val miniPlayerDensity = LocalDensity.current
        var miniPlayerHeight by remember { mutableStateOf(120.dp) }
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background,
            // Rounded top corners, matching the search card.
            shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        ) {
            LibraryDetailPage(
                detail = detail,
                playback = playback,
                navigation = navigation,
                userData = userData,
                library = library,
                metadata = metadata,
                playbackQueue = playbackQueue,
                transport = transport,
                bottomContentPadding = miniPlayerHeight,
            )
        }

        // The Scaffold's mini player is covered by this overlay, so it is drawn again here. It
        // rides
        // the overlay's own slide/fade; a separate enter/exit doubled up into a second fade on
        // close.
        if (hasCurrentTrack) {
            AppMiniPlayer(
                playback = playback,
                navigation = navigation,
                transport = transport,
                sheet = sheet,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .windowInsetsPadding(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal),
                        ).onSizeChanged { size ->
                            miniPlayerHeight = with(miniPlayerDensity) { size.height.toDp() }
                        },
            )
        }
    }
}
