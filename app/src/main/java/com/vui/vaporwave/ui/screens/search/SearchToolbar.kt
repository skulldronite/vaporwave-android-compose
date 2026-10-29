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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.ui.components.OptionMenuButton
import com.vui.vaporwave.ui.screens.library.ShuffleDiceButton

enum class SearchSortOption(val label: String, val icon: ImageVector) {
    TRACK_NAME("Track Name", Icons.Default.MusicNote),
    ARTIST("Artist", Icons.Default.Person),
    ALBUM("Album", Icons.Default.Album)
}

enum class SearchSortDirection(val label: String, val icon: ImageVector) {
    ASCENDING("Ascending", Icons.Default.ArrowUpward),
    DESCENDING("Descending", Icons.Default.ArrowDownward)
}

internal fun sortSearchResults(
    tracks: List<AudioTrack>,
    sortOption: SearchSortOption,
    sortDirection: SearchSortDirection
): List<AudioTrack> {
    val sorted = when (sortOption) {
        SearchSortOption.TRACK_NAME -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.title })
        SearchSortOption.ARTIST -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.artist })
        SearchSortOption.ALBUM -> tracks.sortedWith(compareBy(String.CASE_INSENSITIVE_ORDER) { it.album })
    }
    return if (sortDirection == SearchSortDirection.DESCENDING) sorted.asReversed() else sorted
}

/** Sort field + Ascending/Descending filter + shuffle dice, shown above search results. */
@Composable
internal fun SearchToolbar(
    sortOption: SearchSortOption,
    onSortOptionSelected: (SearchSortOption) -> Unit,
    sortDirection: SearchSortDirection,
    onSortDirectionSelected: (SearchSortDirection) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            OptionMenuButton(
                selected = sortOption,
                options = SearchSortOption.entries,
                label = { it.label },
                icon = { it.icon },
                onSelected = onSortOptionSelected
            )

            OptionMenuButton(
                selected = sortDirection,
                options = SearchSortDirection.entries,
                label = { it.label },
                icon = { it.icon },
                onSelected = onSortDirectionSelected
            )
        }

        ShuffleDiceButton(onShuffleClick = onShuffleClick)
    }
}
