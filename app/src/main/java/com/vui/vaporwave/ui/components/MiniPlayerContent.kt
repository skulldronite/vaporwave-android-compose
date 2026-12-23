package com.vui.vaporwave.ui.components

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.basicMarquee
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.theme.VaporCyan
import com.vui.vaporwave.theme.VaporPink

private val TOUCH_TARGET = 48.dp

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun MiniPlayerContent(
    track: AudioTrack,
    isPlaying: Boolean,
    isLandscape: Boolean,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
) {
    val artSize = if (isLandscape) 40.dp else 44.dp
    val buttonSize = if (isLandscape) 36.dp else 38.dp
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = if (isLandscape) 7.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        MiniPlayerArtwork(track, artSize)
        Spacer(modifier = Modifier.width(12.dp))

        // Song Info with Marquee
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
            Text(
                text = track.artist,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                modifier = Modifier.basicMarquee(),
            )
        }

        Spacer(modifier = Modifier.width(4.dp))

        MiniPlayerButtons(isPlaying, buttonSize, onPlayPauseClick, onSkipNextClick, onSkipPreviousClick)
    }
}

@Composable
private fun MiniPlayerArtwork(
    track: AudioTrack,
    artSize: Dp,
) {
    val artworkBrush = remember { Brush.linearGradient(listOf(VaporPink, VaporCyan)) }
    // Album Art
    Box(
        modifier =
            Modifier
                .size(artSize)
                .clip(RoundedCornerShape(8.dp))
                .background(artworkBrush),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = Icons.Default.MusicNote,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(22.dp),
        )

        val artworkUri = track.artworkUri
        if (artworkUri != null) {
            AsyncImage(
                model = rememberArtworkRequest(artworkUri, artSize),
                contentDescription = null,
                modifier = Modifier.size(artSize),
                contentScale = ContentScale.Crop,
            )
        }
    }
}

@Composable
private fun RowScope.MiniPlayerButtons(
    isPlaying: Boolean,
    buttonSize: Dp,
    onPlayPauseClick: () -> Unit,
    onSkipNextClick: () -> Unit,
    onSkipPreviousClick: () -> Unit,
) {
    IconButton(onClick = onSkipPreviousClick, modifier = Modifier.size(TOUCH_TARGET)) {
        Icon(
            imageVector = Icons.Default.SkipPrevious,
            contentDescription = "Skip Previous",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }

    // The filled circle is buttonSize across, inside a full-size touch target.
    IconButton(onClick = onPlayPauseClick, modifier = Modifier.size(TOUCH_TARGET)) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.size(buttonSize),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play",
                    modifier = Modifier.size(22.dp),
                )
            }
        }
    }

    IconButton(onClick = onSkipNextClick, modifier = Modifier.size(TOUCH_TARGET)) {
        Icon(
            imageVector = Icons.Default.SkipNext,
            contentDescription = "Skip Next",
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp),
        )
    }
}
