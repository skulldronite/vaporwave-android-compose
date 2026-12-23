package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

private const val DETAIL_TOOLBAR_WIDTH_FRACTION = 0.9f

/**
 * The header's contents, shared by the real header item (which scrolls with the list) and the
 * pinned copy shown while the A-Z strip is being used.
 */
@Composable
internal fun ColumnScope.DetailHeaderContent(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork?,
    topTracks: ImmutableList<AudioTrack>?,
    currentTrackId: Long?,
    showToolbar: Boolean,
    sortOption: LibrarySortOption,
    availableSortOptions: ImmutableList<LibrarySortOption>,
    onBack: () -> Unit,
    onTrackClick: (AudioTrack) -> Unit,
    onSortOptionSelect: (LibrarySortOption) -> Unit,
    onShuffleClick: () -> Unit,
    onEditMetadata: (() -> Unit)?,
    onEditPlaylistArtwork: (() -> Unit)?,
) {
    // The back button (and the album's edit button) are the first row of the header itself, so they
    // scroll and fade away together with the title and artwork below them instead of floating over
    // the track rows. The row is a touch target tall (48dp) where the top-two tiles follow, and has a
    // little more clearance above the hero artwork layouts.
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .height(if (topTracks != null) 48.dp else 52.dp)
                .padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        if (onEditMetadata != null) {
            IconButton(onClick = onEditMetadata) {
                Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit album details")
            }
        }
    }
    if (topTracks != null) {
        MostPlayedPair(
            tracks = remember(topTracks) { (topTracks).toImmutableList() },
            currentlyPlayingTrackId = currentTrackId,
            onTrackClick = onTrackClick,
        )
    } else if (heroArtwork != null) {
        DetailHeroArtwork(heroArtwork, onEditPlaylistArtwork = onEditPlaylistArtwork)
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 32.dp),
    )
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = 32.dp),
    )
    if (showToolbar) {
        Spacer(modifier = Modifier.height(8.dp))
        LibraryToolbar(
            sortOption = sortOption,
            onSortOptionSelect = onSortOptionSelect,
            onShuffleClick = onShuffleClick,
            availableSortOptions = availableSortOptions,
            modifier = Modifier.fillMaxWidth(DETAIL_TOOLBAR_WIDTH_FRACTION),
        )
    } else {
        Spacer(modifier = Modifier.height(2.dp))
    }
}
