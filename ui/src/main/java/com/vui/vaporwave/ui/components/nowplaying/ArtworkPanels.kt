package com.vui.vaporwave.ui.components.nowplaying

import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.LyricsResult
import com.vui.vaporwave.ui.components.rememberArtworkRequest
import kotlinx.collections.immutable.toImmutableList

private const val ARTWORK_DECODE_EDGE = 1024

/**
 * The pitch-dark backdrop for the lyrics view in dark themes. A fixed colour rather than tracking
 * the theme, so it reads the same whichever palette (Neon, Material You, OLED, etc.) is active.
 */
private val LyricsDarkBackground = Color(0xFF2A2A2A)

@Composable
internal fun ArtworkLyricsPanel(
    track: AudioTrack,
    lyrics: LyricsResult?,
    showLyrics: Boolean,
    positionProvider: () -> Long,
    onSeekTo: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    Crossfade(
        modifier = modifier,
        targetState = showLyrics && lyrics != null,
        label = "artwork_lyrics",
    ) { showingLyrics ->
        val currentLyrics = lyrics
        if (showingLyrics && currentLyrics != null) {
            ArtworkLyrics(currentLyrics, positionProvider, onSeekTo)
        } else {
            ArtworkCover(track)
        }
    }
}

@Composable
private fun ArtworkLyrics(
    currentLyrics: LyricsResult,
    positionProvider: () -> Long,
    onSeekTo: (Long) -> Unit,
) {
    // Luminance-based rather than keyed off ThemeMode/useOledBlack/etc
    // directly -- this reads correctly no matter which of Neon, Material You,
    // standard Material 3, or OLED black actually resolved the current
    // background, rather than needing to special-case each one here too.
    val isDarkSurface = MaterialTheme.colorScheme.background.luminance() < 0.5f
    val lyricsBackground = if (isDarkSurface) LyricsDarkBackground else Color.White
    val lyricsTextColor = if (isDarkSurface) Color.White else Color.Black

    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .background(lyricsBackground),
    ) {
        when (currentLyrics) {
            is LyricsResult.Synced -> {
                LyricsView(
                    lines = remember(currentLyrics.lines) { (currentLyrics.lines).toImmutableList() },
                    positionProvider = positionProvider,
                    onSeekTo = onSeekTo,
                    textColor = lyricsTextColor,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                )
            }

            is LyricsResult.Plain -> {
                PlainLyricsView(
                    text = currentLyrics.text,
                    textColor = lyricsTextColor,
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .padding(20.dp),
                )
            }
        }
    }
}

@Composable
private fun ArtworkCover(track: AudioTrack) {
    Box(contentAlignment = Alignment.Center) {
        ArtworkPlaceholder()
        val artworkUri = track.artworkUri
        if (artworkUri != null) {
            AsyncImage(
                model = rememberArtworkRequest(artworkUri, ARTWORK_DECODE_EDGE),
                contentDescription = "Album Artwork",
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun ArtworkPlaceholder() {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(96.dp),
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "V A P O R W A V E",
            style =
                MaterialTheme.typography.titleMedium.copy(
                    letterSpacing = 4.sp,
                    fontWeight = FontWeight.Bold,
                ),
            color = MaterialTheme.colorScheme.onPrimary,
        )
    }
}

@Composable
internal fun BoxScope.ArtworkQueueButton(
    showQueue: Boolean,
    onToggleQueue: () -> Unit,
) {
    // Bottom-right of the artwork: toggles the queue panel. The visible button is 34dp, inside
    // a 48dp touch target.
    Box(
        modifier =
            Modifier
                .align(Alignment.BottomEnd)
                .padding(3.dp)
                .size(48.dp)
                .clip(CircleShape)
                .clickable(onClick = onToggleQueue, role = Role.Button),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = if (showQueue) MaterialTheme.colorScheme.primary else Color.Black,
            contentColor = if (showQueue) MaterialTheme.colorScheme.onPrimary else Color.White,
            modifier = Modifier.size(34.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.QueueMusic,
                    contentDescription = if (showQueue) "Hide queue" else "Show queue",
                    modifier = Modifier.size(20.dp),
                )
            }
        }
    }
}
