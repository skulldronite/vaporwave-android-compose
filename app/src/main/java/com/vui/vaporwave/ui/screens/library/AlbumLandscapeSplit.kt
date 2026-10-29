package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material.icons.filled.Edit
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size

/**
 * Landscape album detail: artwork, album name and song count on the left, the sort/shuffle bar over
 * the track list on the right -- the same half-and-half split the other landscape screens use.
 */
@Composable
internal fun AlbumLandscapeSplit(
    title: String,
    subtitle: String,
    heroArtwork: HeroArtwork,
    onBack: () -> Unit,
    onEditMetadata: (() -> Unit)?,
    /** Playlist detail: the small draw button on the artwork's corner, to choose which track's art it uses. */
    onEditPlaylistArtwork: (() -> Unit)?,
    showToolbar: Boolean,
    sortOption: LibrarySortOption,
    onSortOptionSelected: (LibrarySortOption) -> Unit,
    availableSortOptions: List<LibrarySortOption>,
    onShuffleClick: () -> Unit,
    bottomContentPadding: Dp,
    listState: LazyListState,
    /** Non-null shows the A-Z scrollbar over the track list, built from these (one per track, in list order). */
    alphabetLabels: List<String>?,
    onAlphabetJump: (Int) -> Unit,
    trackRows: LazyListScope.() -> Unit
) {
    // Both halves stop above the mini player the overlay draws as a sibling (see LibraryDetailOverlay).
    Row(modifier = Modifier.fillMaxSize().padding(bottom = bottomContentPadding)) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
        ) {
            // What's left of the half's height once the back row, the gaps and two text lines
            // are accounted for, so the artwork is as large as fits without scrolling.
            val artSize = (maxHeight - 148.dp).coerceIn(96.dp, minOf(maxWidth - 24.dp, 220.dp))
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 4.dp, end = 4.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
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
                Box(
                    modifier = Modifier
                        .size(artSize)
                        .clip(RoundedCornerShape(16.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = heroArtwork.placeholderIcon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(56.dp)
                    )
                    if (heroArtwork.uri != null) {
                        val context = LocalContext.current
                        AsyncImage(
                            model = remember(heroArtwork.uri) {
                                ImageRequest.Builder(context)
                                    .data(heroArtwork.uri)
                                    .size(Size(360, 360))
                                    .build()
                            },
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop
                        )
                    }
                    if (onEditPlaylistArtwork != null) {
                        Surface(
                            onClick = onEditPlaylistArtwork,
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .padding(6.dp)
                                .size(32.dp),
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 3.dp
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Default.Draw,
                                    contentDescription = "Choose playlist artwork",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = 12.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
        ) {
            if (showToolbar) {
                LibraryToolbar(
                    sortOption = sortOption,
                    onSortOptionSelected = onSortOptionSelected,
                    onShuffleClick = onShuffleClick,
                    availableSortOptions = availableSortOptions,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Box(modifier = Modifier.fillMaxSize()) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        bottom = 16.dp,
                        top = 4.dp,
                        end = if (alphabetLabels != null) alphabetScrollbarReserve() else 8.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    content = trackRows
                )
                if (alphabetLabels != null) {
                    AlphabetScrollbar(
                        labels = alphabetLabels,
                        onJump = onAlphabetJump,
                        modifier = Modifier
                            .align(Alignment.CenterEnd)
                            .fillMaxHeight()
                    )
                }
            }
        }
    }
}
