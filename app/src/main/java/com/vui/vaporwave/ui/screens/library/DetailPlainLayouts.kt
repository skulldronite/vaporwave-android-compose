package com.vui.vaporwave.ui.screens.library

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.TrackItem

/** Hero detail page with no tracks: nothing to scroll, so the header is shown plainly. */
@Composable
internal fun ColumnScope.DetailEmptyWithHero(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork,
    onBack: () -> Unit
) {
    // Nothing to scroll, so the header is shown plainly (no collapse behaviour needed).
    IconButton(
        onClick = onBack,
        modifier = Modifier.padding(start = 4.dp, top = 4.dp)
    ) {
        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 32.dp, vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        DetailHeroArtwork(heroArtwork)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
            maxLines = 2
        )
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
    }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = "No songs here yet",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Compact detail page (no hero artwork): a title row over a plain list. */
@Composable
internal fun ColumnScope.DetailPlainList(
    title: String,
    subtitle: String,
    tracks: List<AudioTrack>,
    sortedTracks: List<AudioTrack>,
    currentTrack: AudioTrack?,
    showToolbar: Boolean,
    isAtTop: Boolean,
    sortOption: LibrarySortOption,
    availableSortOptions: List<LibrarySortOption>,
    listState: LazyListState,
    bottomContentPadding: Dp,
    showTrackArtwork: Boolean,
    context: Context,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onSortOptionSelected: (LibrarySortOption) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onOpenTrackDetails: (AudioTrack) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 4.dp, end = 16.dp, top = 8.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Column {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                maxLines = 1
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (tracks.isEmpty()) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "No songs here yet",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    } else {
        if (showToolbar) {
            AnimatedVisibility(visible = isAtTop) {
                LibraryToolbar(
                    sortOption = sortOption,
                    onSortOptionSelected = onSortOptionSelected,
                    onShuffleClick = { onShufflePlay(sortedTracks) },
                    availableSortOptions = availableSortOptions
                )
            }
        }

        LazyColumn(
            state = listState,
            // See the header-variant LazyColumn above for why this is a real padding
            // rather than just contentPadding.
            modifier = Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentPadding),
            contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            items(items = sortedTracks, key = { it.id }) { track ->
                val isPlayingThis = currentTrack?.id == track.id
                TrackItem(
                    track = track,
                    isPlayingThisTrack = isPlayingThis,
                    onClick = { onTrackClick(track) },
                    modifier = Modifier.padding(horizontal = 8.dp),
                    showArtwork = showTrackArtwork,
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onShare = { shareTrack(context, track) },
                    onTrackDetails = { onOpenTrackDetails(track) }
                )
            }
        }
    }
}
