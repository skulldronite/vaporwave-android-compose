package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporMint
import com.vui.vaporwave.theme.VaporPink
import com.vui.vaporwave.ui.components.QueuePanel
import kotlinx.collections.immutable.ImmutableList

/** The album artwork square with its glow, which lyrics or the queue can replace. */
@Composable
internal fun NowPlayingArtwork(
    track: AudioTrack,
    isPlaying: Boolean,
    isShuffle: Boolean,
    isLandscape: Boolean,
    isLightSurface: Boolean,
    glowAmbientColor: Color,
    glowSpotColor: Color,
    lyrics: LyricsResult?,
    queue: ImmutableList<QueueEntry>,
    showLyrics: Boolean,
    showQueue: Boolean,
    positionProvider: () -> Long,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onQueueEntryClick: (position: Int) -> Unit,
    onQueueMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    // Large Album Artwork with Vaporwave Ambient Glow -- a halo that pulses while playing
    // (a slow breathing loop layered on top of an eased on/off envelope, so starting or
    // stopping playback isn't an abrupt cut) and settles to a small static glow otherwise.
    // The pulse only runs while playing: a loop that animates forever would keep this screen
    // redrawing every frame even when paused. Both values are read in the draw / layer phase
    // (see [artworkGlow]), so neither recomposes the artwork.
    val glowPulse = rememberArtworkGlowPulse(isPlaying)
    val playingEnvelope =
        animateFloatAsState(
            targetValue = if (isPlaying) 1f else 0f,
            animationSpec = tween(500),
            label = "art_glow_envelope",
        )
    val panelCoverProgress =
        animateFloatAsState(
            targetValue = if (showQueue || (showLyrics && lyrics != null)) 1f else 0f,
            animationSpec = tween(300),
            label = "art_panel_cover",
        )

    val artworkBrush =
        remember {
            Brush.linearGradient(
                listOf(VaporPink.copy(alpha = 0.85f), VaporCyan.copy(alpha = 0.85f), VaporMint.copy(alpha = 0.85f)),
            )
        }

    Box(
        modifier =
            modifier
                .artworkGlow(isLandscape || isLightSurface, isLightSurface, glowAmbientColor, glowSpotColor) {
                    glowPulse.value * playingEnvelope.value
                }.clip(RoundedCornerShape(24.dp))
                // Fades out while lyrics or the queue cover the art: otherwise this gradient shows
                // through the antialiased rounded corners as a thin tinted rim, and the panel looks
                // like it doesn't quite reach them.
                .drawBehind { drawRect(brush = artworkBrush, alpha = 1f - panelCoverProgress.value) }
                // Tapping toggles synced lyrics over the artwork -- a no-op when this track
                // has none, per the feature's own spec, rather than showing an empty view.
                .clickable(enabled = lyrics != null && !showQueue) { onToggleLyrics() },
        contentAlignment = Alignment.Center,
    ) {
        ArtworkLyricsPanel(track, lyrics, showLyrics, positionProvider, onSeekTo)

        if (lyrics != null && !showLyrics && !showQueue) {
            Text(
                text = if (lyrics is LyricsResult.Synced) "Synced Lyrics" else "Lyrics",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier =
                    Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp)
                        .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                        .padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }

        // The queue replaces the artwork (and lyrics) while it's open, in the same square.
        // Same crossfade the lyrics view uses.
        Crossfade(targetState = showQueue, label = "artwork_queue") { queueOpen ->
            if (queueOpen) {
                QueuePanel(
                    entries = queue,
                    onEntryClick = onQueueEntryClick,
                    onMove = onQueueMove,
                    isShuffle = isShuffle,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }

        ArtworkQueueButton(showQueue, onToggleQueue)
    }
}
