package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackItem
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/** Hero detail page with no tracks: nothing to scroll, so the header is shown plainly. */
@Composable
internal fun ColumnScope.DetailEmptyWithHero(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork,
    onBack: () -> Unit,
) {
    // Nothing to scroll, so the header is shown plainly (no collapse behaviour needed).
    IconButton(
        onClick = onBack,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp),
    ) {
        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
    }
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 32.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        DetailHeroArtwork(heroArtwork)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2,
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
    EmptyTracksMessage()
}

/** Compact detail page (no hero artwork): a title row over a plain list. */
@Composable
internal fun ColumnScope.DetailPlainList(
    title: String,
    subtitle: String,
    sortedTracks: ImmutableList<AudioTrack>,
    currentTrack: AudioTrack?,
    listState: LazyListState,
    bottomContentPadding: Dp,
    showTrackArtwork: Boolean,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    actions: TrackRowActions,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    if (sortedTracks.isEmpty()) {
        EmptyTracksMessage()
    } else {
        LazyColumn(
            state = listState,
            // Real (layout-shrinking) padding rather than contentPadding, which would leave rows
            // visible through the mini player's transparent margins.
            modifier =
                Modifier
                    .fillMaxSize()
                    .padding(bottom = bottomContentPadding),
            contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            items(items = sortedTracks, key = { it.id }) { track ->
                TrackItem(
                    track = track,
                    isPlayingThisTrack = currentTrack?.id == track.id,
                    onClick = { onTrackClick(track) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                    showArtwork = showTrackArtwork,
                    onAddToQueue = { actions.onAddToQueue(track) },
                    onAddToPlaylist = { actions.onAddToPlaylist(track) },
                    onShare = { actions.onShare(track) },
                    onTrackDetails = { actions.onOpenTrackDetails(track) },
                )
            }
        }
    }
}

/** Centered placeholder for a detail page with no tracks. */
@Composable
private fun EmptyTracksMessage() {
    Box(
        modifier =
            Modifier
                .fillMaxSize()
                .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = "No songs here yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
