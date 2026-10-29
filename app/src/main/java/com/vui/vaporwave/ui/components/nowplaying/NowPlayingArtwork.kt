package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.model.QueueEntry
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporMint
import com.vui.vaporwave.theme.VaporPink
import com.vui.vaporwave.ui.components.QueuePanel
import coil3.size.Size as CoilSize

/**
 * The pitch-dark backdrop for the lyrics view in dark themes. A fixed colour rather than tracking
 * the theme, so it reads the same whichever palette (Neon, Material You, OLED, etc.) is active.
 */
private val LyricsDarkBackground = Color(0xFF2A2A2A)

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
    queue: List<QueueEntry>,
    showLyrics: Boolean,
    showQueue: Boolean,
    positionProvider: () -> Long,
    onToggleLyrics: () -> Unit,
    onToggleQueue: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onQueueEntryClick: (position: Int) -> Unit,
    onQueueMove: (from: Int, to: Int) -> Unit,
    modifier: Modifier = Modifier
) {
    // Large Album Artwork with Vaporwave Ambient Glow -- a halo that pulses while playing
    // (a slow breathing loop layered on top of an eased on/off envelope, so starting or
    // stopping playback isn't an abrupt cut) and settles to a small static glow otherwise.
    // The pulse only runs while playing: a loop that animates forever would keep this screen
    // redrawing every frame even when paused. Both values are read in the draw / layer phase
    // (see [artworkGlow]), so neither recomposes the artwork.
    val glowPulse = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        if (isPlaying) {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(1400, easing = FastOutSlowInEasing),
                    repeatMode = RepeatMode.Reverse
                )
            ) { value, _ -> glowPulse.floatValue = value }
        }
    }
    val playingEnvelope = animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0f,
        animationSpec = tween(500),
        label = "art_glow_envelope"
    )
    val panelCoverProgress = animateFloatAsState(
        targetValue = if (showQueue || (showLyrics && lyrics != null)) 1f else 0f,
        animationSpec = tween(300),
        label = "art_panel_cover"
    )

    Box(
        modifier = modifier
            .artworkGlow(isLandscape || isLightSurface, isLightSurface, glowAmbientColor, glowSpotColor) {
                glowPulse.floatValue * playingEnvelope.value
            }
            .clip(RoundedCornerShape(24.dp))
            // Fades out while lyrics or the queue cover the art: otherwise this gradient shows
            // through the antialiased rounded corners as a thin tinted rim, and the panel looks
            // like it doesn't quite reach them.
            .drawBehind {
                drawRect(
                    brush = Brush.linearGradient(
                        listOf(
                            VaporPink.copy(alpha = 0.85f),
                            VaporCyan.copy(alpha = 0.85f),
                            VaporMint.copy(alpha = 0.85f)
                        )
                    ),
                    alpha = 1f - panelCoverProgress.value
                )
            }
            // Tapping toggles synced lyrics over the artwork -- a no-op when this track
            // has none, per the feature's own spec, rather than showing an empty view.
            .clickable(enabled = lyrics != null && !showQueue) { onToggleLyrics() },
        contentAlignment = Alignment.Center
    ) {
        val artworkPlaceholder: @Composable () -> Unit = {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center
            ) {
                Icon(
                    imageVector = Icons.Default.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(96.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "V A P O R W A V E",
                    style = MaterialTheme.typography.titleMedium.copy(
                        letterSpacing = 4.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    color = MaterialTheme.colorScheme.onPrimary
                )
            }
        }

        Crossfade(targetState = showLyrics && lyrics != null, label = "artwork_lyrics") { showingLyrics ->
            val currentLyrics = lyrics
            if (showingLyrics && currentLyrics != null) {
                // Luminance-based rather than keyed off ThemeMode/useOledBlack/etc
                // directly -- this reads correctly no matter which of Neon, Material You,
                // standard Material 3, or OLED black actually resolved the current
                // background, rather than needing to special-case each one here too.
                val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
                val lyricsBackground = if (isDarkSurface) LyricsDarkBackground else Color.White
                val lyricsTextColor = if (isDarkSurface) Color.White else Color.Black

                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(lyricsBackground)
                ) {
                    when (currentLyrics) {
                        is LyricsResult.Synced -> LyricsView(
                            lines = currentLyrics.lines,
                            positionProvider = positionProvider,
                            onSeekTo = onSeekTo,
                            textColor = lyricsTextColor,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp)
                        )

                        is LyricsResult.Plain -> PlainLyricsView(
                            text = currentLyrics.text,
                            textColor = lyricsTextColor,
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp)
                        )
                    }
                }
            } else {
                Box(contentAlignment = Alignment.Center) {
                    artworkPlaceholder()
                    if (track.artworkUri != null) {
                        // A real, explicitly-sized ImageRequest for full-resolution
                        // display (unlike the 128x128 list-row thumbnails) -- combined
                        // with the size-aware Keyer registered in VaporwaveApplication,
                        // this no longer gets served back whatever smaller bitmap a list
                        // row already cached for the same URI.
                        val hiResContext = LocalContext.current
                        AsyncImage(
                            model = remember(track.artworkUri) {
                                ImageRequest.Builder(hiResContext)
                                    .data(track.artworkUri)
                                    .size(CoilSize(1024, 1024))
                                    .build()
                            },
                            contentDescription = "Album Artwork",
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                }
            }
        }

        if (lyrics != null && !showLyrics && !showQueue) {
            Text(
                text = if (lyrics is LyricsResult.Synced) "Synced Lyrics" else "Lyrics",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(10.dp)
                    .background(Color.Black.copy(alpha = 0.5f), RoundedCornerShape(6.dp))
                    .padding(horizontal = 8.dp, vertical = 3.dp)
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
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Bottom-right of the artwork: toggles the queue panel.
        Surface(
            onClick = onToggleQueue,
            shape = CircleShape,
            color = if (showQueue) MaterialTheme.colorScheme.primary else Color.Black,
            contentColor = if (showQueue) MaterialTheme.colorScheme.onPrimary else Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(10.dp)
                .size(34.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = if (showQueue) "Hide queue" else "Show queue",
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
