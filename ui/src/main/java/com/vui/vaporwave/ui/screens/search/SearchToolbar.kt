package com.vui.vaporwave.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.sortedByName
import com.vui.vaporwave.ui.components.OptionMenuButton
import com.vui.vaporwave.ui.screens.library.ShuffleDiceButton
import com.vui.vaporwave.ui.screens.library.discThenTrackOrder
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

enum class SearchSortOption(
    val label: String,
    val icon: ImageVector,
) {
    TRACK_NAME("Track Name", Icons.Default.MusicNote),
    ARTIST("Artist", Icons.Default.Person),
    ALBUM("Album", Icons.Default.Album),
}

enum class SearchSortDirection(
    val label: String,
    val icon: ImageVector,
) {
    ASCENDING("Ascending", Icons.Default.ArrowUpward),
    DESCENDING("Descending", Icons.Default.ArrowDownward),
}

internal fun sortSearchResults(
    tracks: List<AudioTrack>,
    sortOption: SearchSortOption,
    sortDirection: SearchSortDirection,
): List<AudioTrack> {
    val sorted =
        when (sortOption) {
            SearchSortOption.TRACK_NAME -> tracks.sortedByName { it.title }

            // Ties keep a useful order (the sorts are stable): an artist's songs by title,
            // an album's by disc and track.
            SearchSortOption.ARTIST -> tracks.sortedByName { it.title }.sortedByName { it.artist }

            SearchSortOption.ALBUM -> tracks.sortedWith(discThenTrackOrder).sortedByName { it.album }
        }
    return if (sortDirection == SearchSortDirection.DESCENDING) sorted.asReversed() else sorted
}

/** Sort field + Ascending/Descending filter + shuffle dice, shown above search results. */
@Composable
internal fun SearchToolbar(
    sortOption: SearchSortOption,
    onSortOptionSelect: (SearchSortOption) -> Unit,
    sortDirection: SearchSortDirection,
    onSortDirectionSelect: (SearchSortDirection) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OptionMenuButton(
                selected = sortOption,
                options = remember(SearchSortOption.entries) { (SearchSortOption.entries).toImmutableList() },
                label = { it.label },
                icon = { it.icon },
                onSelect = onSortOptionSelect,
            )

            OptionMenuButton(
                selected = sortDirection,
                options = remember(SearchSortDirection.entries) { (SearchSortDirection.entries).toImmutableList() },
                label = { it.label },
                icon = { it.icon },
                onSelect = onSortDirectionSelect,
            )
        }

        ShuffleDiceButton(onShuffleClick = onShuffleClick)
    }
}
