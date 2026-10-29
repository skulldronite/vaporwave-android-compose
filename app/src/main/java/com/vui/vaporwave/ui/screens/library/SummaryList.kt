package com.vui.vaporwave.ui.screens.library

import android.net.Uri
import androidx.compose.animation.animateColorAsState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size
import com.vui.vaporwave.model.AlbumSummary
import com.vui.vaporwave.model.ArtistSummary
import com.vui.vaporwave.model.GenreSummary

/**
 * The Albums, Genres and Artists tabs share one layout: a sortable list of named rows with a
 * thumbnail, a subtitle, an A-Z scrollbar and a shuffle button in a toolbar that scrolls away with
 * the list. The toolbar is a real item (index 0) rather than a Modifier.weight(1f) sibling --
 * see TracksList's identical comment for why: weight() re-measures the list on every frame of the
 * toolbar's collapse animation, right as scrolling starts.
 */
@Composable
private fun <T> SummaryList(
    items: List<T>,
    emptyIcon: ImageVector,
    emptyMessage: String,
    name: (T) -> String,
    subtitle: (T) -> String,
    artworkUri: (T) -> Uri?,
    sort: (List<T>, LibrarySortOption) -> List<T>,
    onItemClick: (String) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier,
    thumbnailShape: Shape = RoundedCornerShape(10.dp),
    listTopPadding: Dp = 8.dp,
    rowVerticalPadding: Dp = 8.dp
) {
    if (items.isEmpty()) {
        EmptyLibrarySection(icon = emptyIcon, message = emptyMessage, modifier = modifier)
        return
    }

    var sortOption by remember { mutableStateOf(LibrarySortOption.NAME) }
    val sortedItems = remember(items, sortOption) { sort(items, sortOption) }

    val listState = rememberLazyListState()
    val canScroll by remember {
        derivedStateOf { listState.layoutInfo.totalItemsCount > listState.layoutInfo.visibleItemsInfo.size }
    }
    val names = remember(sortedItems) { sortedItems.map(name) }
    val (highlightedName, onAlphabetJump) = rememberNameHighlight(names, listState, indexOffset = 1)

    Box(modifier = modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                bottom = rememberListBottomPadding(),
                top = listTopPadding,
                start = 8.dp,
                end = if (canScroll) alphabetScrollbarReserve() else 8.dp
            ),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            item(key = "toolbar", contentType = "toolbar") {
                LibraryToolbar(
                    sortOption = sortOption,
                    onSortOptionSelected = { sortOption = it },
                    onShuffleClick = onShuffleClick,
                    availableSortOptions = SUMMARY_SORT_OPTIONS
                )
            }

            items(sortedItems, key = name) { item ->
                val itemName = name(item)
                val backgroundColor by animateColorAsState(
                    targetValue = if (itemName == highlightedName) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                    } else {
                        Color.Transparent
                    },
                    label = "summary_bg"
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(backgroundColor)
                        .clickable { onItemClick(itemName) }
                        .padding(start = 8.dp, top = rowVerticalPadding, bottom = rowVerticalPadding),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(52.dp)
                            .clip(thumbnailShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = emptyIcon,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.outline,
                            modifier = Modifier.size(24.dp)
                        )
                        val artwork = artworkUri(item)
                        if (artwork != null) {
                            val context = LocalContext.current
                            AsyncImage(
                                model = remember(artwork) {
                                    ImageRequest.Builder(context)
                                        .data(artwork)
                                        .size(Size(128, 128))
                                        .build()
                                },
                                contentDescription = null,
                                modifier = Modifier.fillMaxSize(),
                                contentScale = ContentScale.Crop
                            )
                        }
                    }
                    Spacer(modifier = Modifier.size(14.dp))
                    Column {
                        Text(
                            text = itemName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle(item),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        if (canScroll) {
            AlphabetScrollbar(
                labels = names,
                onJump = onAlphabetJump,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .fillMaxHeight()
            )
        }
    }
}

@Composable
internal fun AlbumsList(
    albums: List<AlbumSummary>,
    onAlbumClick: (String) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SummaryList(
        items = albums,
        emptyIcon = Icons.Default.Album,
        emptyMessage = "No albums found",
        name = { it.name },
        subtitle = { "${it.artist} • ${it.trackCount} songs" },
        artworkUri = { it.artworkUri },
        sort = { items, option -> sortSummaries(items, option, { it.name }, { it.trackCount }) },
        onItemClick = onAlbumClick,
        onShuffleClick = onShuffleClick,
        modifier = modifier
    )
}

@Composable
internal fun GenresList(
    genres: List<GenreSummary>,
    onGenreClick: (String) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SummaryList(
        items = genres,
        emptyIcon = Icons.Default.Category,
        emptyMessage = "No genres found",
        name = { it.name },
        subtitle = { "${it.trackCount} songs" },
        artworkUri = { it.artworkUri },
        sort = { items, option -> sortSummaries(items, option, { it.name }, { it.trackCount }) },
        onItemClick = onGenreClick,
        onShuffleClick = onShuffleClick,
        modifier = modifier
    )
}

@Composable
internal fun ArtistsList(
    artists: List<ArtistSummary>,
    onArtistClick: (String) -> Unit,
    onShuffleClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    SummaryList(
        items = artists,
        emptyIcon = Icons.Default.Person,
        emptyMessage = "No artists found",
        name = { it.name },
        subtitle = { "${it.trackCount} songs" },
        artworkUri = { it.artworkUri },
        sort = { items, option -> sortSummaries(items, option, { it.name }, { it.trackCount }) },
        onItemClick = onArtistClick,
        onShuffleClick = onShuffleClick,
        modifier = modifier,
        thumbnailShape = CircleShape,
        listTopPadding = 4.dp,
        rowVerticalPadding = 10.dp
    )
}
