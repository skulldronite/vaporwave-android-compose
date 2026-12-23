package com.vui.vaporwave.ui.components.nowplaying

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.vui.vaporwave.model.LyricsResult

@Stable
internal class NowPlayingPanels {
    var showDeleteConfirmation by mutableStateOf(false)
    var showLyrics by mutableStateOf(false)
    var showQueue by mutableStateOf(false)
}

@Composable
internal fun rememberNowPlayingPanels(
    trackId: Long,
    lyrics: LyricsResult?,
    actions: NowPlayingActions,
): NowPlayingPanels {
    val panels = remember { NowPlayingPanels() }

    LaunchedEffect(panels.showQueue) { if (panels.showQueue) actions.onQueueOpened() }

    // Back peels off the top layer first -- the queue, then lyrics -- before the sheet itself
    // closes (AppBackHandlers' own handler, which this one takes priority over while enabled).
    BackHandler(enabled = panels.showQueue || (panels.showLyrics && lyrics != null)) {
        if (panels.showQueue) panels.showQueue = false else panels.showLyrics = false
    }
    // Back to album art on every track change, rather than carrying "showing lyrics" over onto
    // whatever plays next.
    // The delete confirmation goes too: confirming acts on whatever is current, so a song that changed
    // underneath the open dialog would be the one deleted.
    LaunchedEffect(trackId) {
        panels.showLyrics = false
        panels.showDeleteConfirmation = false
    }

    return panels
}
