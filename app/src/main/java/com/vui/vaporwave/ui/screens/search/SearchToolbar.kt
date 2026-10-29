package com.vui.vaporwave.ui.screens.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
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
    var isSortMenuExpanded by remember { mutableStateOf(false) }
    var isDirectionMenuExpanded by remember { mutableStateOf(false) }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box {
                TextButton(onClick = { isSortMenuExpanded = true }) {
                    Icon(
                        imageVector = sortOption.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(sortOption.label, style = MaterialTheme.typography.labelMedium)
                }
                DropdownMenu(
                    expanded = isSortMenuExpanded,
                    onDismissRequest = { isSortMenuExpanded = false }
                ) {
                    SearchSortOption.entries.forEach { option ->
                        DropdownMenuItem(
                            text = { Text(option.label) },
                            leadingIcon = { Icon(option.icon, contentDescription = null) },
                            trailingIcon = {
                                if (option == sortOption) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onSortOptionSelected(option)
                                isSortMenuExpanded = false
                            }
                        )
                    }
                }
            }

            Box {
                TextButton(onClick = { isDirectionMenuExpanded = true }) {
                    Icon(
                        imageVector = sortDirection.icon,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(sortDirection.label, style = MaterialTheme.typography.labelMedium)
                }
                DropdownMenu(
                    expanded = isDirectionMenuExpanded,
                    onDismissRequest = { isDirectionMenuExpanded = false }
                ) {
                    SearchSortDirection.entries.forEach { direction ->
                        DropdownMenuItem(
                            text = { Text(direction.label) },
                            leadingIcon = { Icon(direction.icon, contentDescription = null) },
                            trailingIcon = {
                                if (direction == sortDirection) {
                                    Icon(Icons.Default.Check, contentDescription = null)
                                }
                            },
                            onClick = {
                                onSortDirectionSelected(direction)
                                isDirectionMenuExpanded = false
                            }
                        )
                    }
                }
            }
        }

        ShuffleDiceButton(onShuffleClick = onShuffleClick)
    }
}
