package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.ArtistSummary
import com.vui.vaporwave.model.GenreSummary
import com.vui.vaporwave.model.LibrarySummary
import com.vui.vaporwave.ui.components.rememberArtworkRequest
import com.vui.vaporwave.ui.songCountLabel
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.toImmutableList

/**
 * The Albums, Genres and Artists tabs share one layout: a sortable list of named rows with a
 * thumbnail, a subtitle, an A-Z scrollbar and a shuffle button in a toolbar that scrolls away with
 * the list. The toolbar is a real item (index 0) rather than a Modifier.weight(1f) sibling --
 * see TracksList's identical comment for why: weight() re-measures the list on every frame of the
 * toolbar's collapse animation, right as scrolling starts.
 */
@Composable
private fun <T : LibrarySummary> SummaryList(
    items: ImmutableList<T>,
    emptyIcon: ImageVector,
    emptyMessage: String,
    itemKey: (T) -> String,
    subtitle: (T) -> String,
    onItemClick: (T) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailShape: Shape = RoundedCornerShape(10.dp),
    listTopPadding: Dp = 8.dp,
    rowVerticalPadding: Dp = 8.dp,
) {
    if (items.isEmpty()) {
        EmptyLibrarySection(icon = emptyIcon, message = emptyMessage, modifier = modifier)
        return
    }

    var sortOption by remember { mutableStateOf(LibrarySortOption.NAME) }
    val sortedItems =
        remember(items, sortOption) {
            sortSummaries(items, sortOption, { it.name }, { it.trackCount })
        }

    val listState = rememberLazyListState()
    val canScroll by remember {
        derivedStateOf { listState.layoutInfo.totalItemsCount > listState.layoutInfo.visibleItemsInfo.size }
    }
    val names = remember(sortedItems) { sortedItems.map { it.name }.toImmutableList() }
    val (highlightedName, onAlphabetJump) =
        rememberNameHighlight(names, listState, indexOffset = 1)
    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding =
                PaddingValues(
                    bottom = rememberListBottomPadding(),
                    top = listTopPadding,
                    start = 8.dp,
                    end = if (canScroll) alphabetScrollbarReserve() else 8.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            item(key = "toolbar", contentType = "toolbar") {
                LibraryToolbar(
                    sortOption = sortOption,
                    onSortOptionSelect = { sortOption = it },
                    onShuffleClick = onShuffleClick,
                    availableSortOptions = remember(SUMMARY_SORT_OPTIONS) { (SUMMARY_SORT_OPTIONS).toImmutableList() },
                )
            }

            items(sortedItems, key = itemKey) { item ->
                SummaryRow(
                    item = item,
                    subtitle = subtitle(item),
                    isHighlighted = item.name == highlightedName,
                    placeholderIcon = emptyIcon,
                    thumbnailShape = thumbnailShape,
                    verticalPadding = rowVerticalPadding,
                    onClick = { onItemClick(item) },
                )
            }
        }

        if (canScroll) {
            SummaryAlphabetScrollbar(names, onAlphabetJump)
        }
    }
}

@Composable
internal fun AlbumsList(
    albums: ImmutableList<AlbumSummary>,
    onAlbumClick: (AlbumSummary) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String = "No albums found",
) {
    SummaryList(
        items = albums,
        emptyIcon = Icons.Default.Album,
        emptyMessage = emptyMessage,
        itemKey = { it.key },
        subtitle = { "${it.artist} • ${songCountLabel(it.trackCount)}" },
        onItemClick = onAlbumClick,
        onShuffleClick = onShuffleClick,
        modifier = modifier,
    )
}

@Composable
internal fun GenresList(
    genres: ImmutableList<GenreSummary>,
    onGenreClick: (String) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String = "No genres found",
) {
    SummaryList(
        items = genres,
        emptyIcon = Icons.Default.Category,
        emptyMessage = emptyMessage,
        itemKey = { it.name },
        subtitle = { songCountLabel(it.trackCount) },
        onItemClick = { onGenreClick(it.name) },
        onShuffleClick = onShuffleClick,
        modifier = modifier,
    )
}

@Composable
internal fun ArtistsList(
    artists: ImmutableList<ArtistSummary>,
    onArtistClick: (String) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
    emptyMessage: String = "No artists found",
) {
    SummaryList(
        items = artists,
        emptyIcon = Icons.Default.Person,
        emptyMessage = emptyMessage,
        itemKey = { it.name },
        subtitle = { songCountLabel(it.trackCount) },
        onItemClick = { onArtistClick(it.name) },
        onShuffleClick = onShuffleClick,
        modifier = modifier,
        thumbnailShape = CircleShape,
        listTopPadding = 4.dp,
        rowVerticalPadding = 10.dp,
    )
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.SummaryAlphabetScrollbar(
    labels: ImmutableList<String>,
    onJump: (Int) -> Unit,
) {
    AlphabetScrollbar(
        labels = labels,
        onJump = onJump,
        modifier = Modifier.align(Alignment.CenterEnd).fillMaxHeight(),
    )
}
