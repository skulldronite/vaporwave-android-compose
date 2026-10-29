package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size

/** The artist's artwork square, name and song count, stacked in the parent column. */
@Composable
private fun ArtistHero(
    heroArtworkUri: Uri?,
    title: String,
    subtitle: String,
    artSize: Dp,
    textPadding: Dp,
    spacing: Dp
) {
    val context = LocalContext.current
    Box(
        modifier = Modifier
            .size(artSize)
            .clip(RoundedCornerShape(16.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Default.Album,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(56.dp)
        )
        if (heroArtworkUri != null) {
            AsyncImage(
                model = remember(heroArtworkUri) {
                    ImageRequest.Builder(context)
                        .data(heroArtworkUri)
                        .size(Size(360, 360))
                        .build()
                },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
    Spacer(modifier = Modifier.height(spacing))
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = textPadding)
    )
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = textPadding)
    )
}

/**
 * Landscape: artwork, artist name and song count on the left; the Tracks/Albums bar over the list
 * on the right. Swiping anywhere still switches tabs (see ArtistDetailScreen).
 */
@Composable
internal fun ArtistLandscapeLayout(
    title: String,
    subtitle: String,
    heroArtworkUri: Uri?,
    viewMode: ArtistViewMode,
    albumSort: ArtistAlbumSortOption,
    animatePill: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onViewModeChange: (ArtistViewMode) -> Unit,
    onAlbumSortChange: (ArtistAlbumSortOption) -> Unit,
    onShuffleClick: () -> Unit,
    modeContent: @Composable () -> Unit
) {
    Row(modifier = Modifier.fillMaxSize().padding(bottom = bottomContentPadding)) {
        BoxWithConstraints(
            modifier = Modifier
                .weight(0.42f)
                .fillMaxHeight()
        ) {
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
                        .padding(start = 4.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.Start
                ) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                ArtistHero(heroArtworkUri, title, subtitle, artSize = artSize, textPadding = 12.dp, spacing = 10.dp)
            }
        }

        Column(
            modifier = Modifier
                .weight(0.58f)
                .fillMaxHeight()
        ) {
            ArtistModeToolbar(
                viewMode = viewMode,
                onViewModeChange = onViewModeChange,
                albumSort = albumSort,
                onAlbumSortChange = onAlbumSortChange,
                onShuffleClick = onShuffleClick,
                animatePill = animatePill,
                modifier = Modifier.fillMaxWidth()
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                item { modeContent() }
            }
        }
    }
}

/** Portrait: one list whose first item is the collapsing header, followed by the mode content. */
@Composable
internal fun ArtistPortraitList(
    title: String,
    subtitle: String,
    heroArtworkUri: Uri?,
    viewMode: ArtistViewMode,
    albumSort: ArtistAlbumSortOption,
    animatePill: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    onBack: () -> Unit,
    onViewModeChange: (ArtistViewMode) -> Unit,
    onAlbumSortChange: (ArtistAlbumSortOption) -> Unit,
    onShuffleClick: () -> Unit,
    modeContent: @Composable () -> Unit
) {
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val heroCollapseFraction by remember {
        derivedStateOf {
            if (headerHeightPx <= 0) {
                0f
            } else if (listState.firstVisibleItemIndex > 0) {
                1f
            } else {
                (listState.firstVisibleItemScrollOffset / headerHeightPx.toFloat()).coerceIn(0f, 1f)
            }
        }
    }

    LazyColumn(
        state = listState,
        // A real (layout-shrinking) padding, not just contentPadding -- contentPadding only adds
        // blank scroll space before the first/after the last item, it doesn't shrink this
        // LazyColumn's own clip bounds. Since the mini player floats as a rounded pill with
        // transparent margins around it (see MiniPlayer.kt), rows laid out at the very bottom of a
        // fillMaxSize list showed through those margins at any scroll position, not just once
        // scrolled to the true end -- shrinking the list's own box means rows can never be placed
        // there at all.
        modifier = Modifier
            .fillMaxSize()
            .padding(bottom = bottomContentPadding),
        contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .onSizeChanged { headerHeightPx = it.height }
                    .graphicsLayer { alpha = 1f - heroCollapseFraction },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Back button is part of the header, so it scrolls away with the title.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                ArtistHero(heroArtworkUri, title, subtitle, artSize = 180.dp, textPadding = 32.dp, spacing = 12.dp)
                Spacer(modifier = Modifier.height(8.dp))
                ArtistModeToolbar(
                    viewMode = viewMode,
                    onViewModeChange = onViewModeChange,
                    albumSort = albumSort,
                    onAlbumSortChange = onAlbumSortChange,
                    onShuffleClick = onShuffleClick,
                    animatePill = animatePill,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // A single lazy item rather than the individual items/groups this used to be laid out as:
        // AnimatedContent needs one bounded region it owns to crossfade between, it can't animate
        // a transition across a variable range of a LazyColumn's own items. The tradeoff is that
        // everything below the header is now composed eagerly instead of only the rows currently
        // on screen -- acceptable for a per-artist track/album count, but this is why it isn't
        // done for a whole-library list.
        item { modeContent() }
    }
}
