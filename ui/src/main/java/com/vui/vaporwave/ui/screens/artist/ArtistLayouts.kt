package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Album
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.components.ArtworkSquare
import com.vui.vaporwave.ui.screens.library.rememberHeroCollapseFraction

private const val HERO_COLUMN_WEIGHT = 0.42f
private const val TRACKS_COLUMN_WEIGHT = 0.58f

/** The artist's artwork square, name and song count, stacked in the parent column. */
@Composable
private fun ColumnScope.ArtistHero(
    heroArtworkUri: Uri?,
    title: String,
    subtitle: String,
    artSize: Dp,
    textPadding: Dp,
    spacing: Dp,
) {
    ArtworkSquare(heroArtworkUri, Icons.Default.Album, artSize)
    Spacer(modifier = Modifier.height(spacing))
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = textPadding),
    )
    Text(
        text = subtitle,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.padding(horizontal = textPadding),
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
    modeContent: LazyListScope.() -> Unit,
) {
    Row(modifier = Modifier.fillMaxSize().padding(bottom = bottomContentPadding)) {
        BoxWithConstraints(
            modifier =
                Modifier
                    .weight(HERO_COLUMN_WEIGHT)
                    .fillMaxHeight(),
        ) {
            val maxArtworkSize = (maxWidth - 24.dp).coerceIn(1.dp, 220.dp)
            val artSize =
                (maxHeight - 148.dp).coerceIn(
                    minOf(96.dp, maxArtworkSize),
                    maxArtworkSize,
                )
            Column(
                modifier =
                    Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState()),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(start = 4.dp, top = 4.dp),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    IconButton(onClick = onBack) {
                        Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                ArtistHero(heroArtworkUri, title, subtitle, artSize = artSize, textPadding = 12.dp, spacing = 10.dp)
            }
        }

        Column(
            modifier =
                Modifier
                    .weight(TRACKS_COLUMN_WEIGHT)
                    .fillMaxHeight(),
        ) {
            ArtistModeToolbar(
                viewMode = viewMode,
                onViewModeChange = onViewModeChange,
                albumSort = albumSort,
                onAlbumSortChange = onAlbumSortChange,
                onShuffleClick = onShuffleClick,
                animatePill = animatePill,
                modifier = Modifier.fillMaxWidth(),
            )
            LazyColumn(
                state = listState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp, end = 8.dp),
            ) {
                modeContent()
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
    modeContent: LazyListScope.() -> Unit,
) {
    var headerHeightPx by remember { mutableIntStateOf(0) }
    val heroCollapseFraction by rememberHeroCollapseFraction(listState) { headerHeightPx }

    LazyColumn(
        state = listState,
        // Real (layout-shrinking) padding rather than contentPadding, which only adds blank scroll
        // space and leaves the list's clip bounds alone: the mini player is a rounded pill with
        // transparent margins, and rows must never be placed behind them.
        modifier =
            Modifier
                .fillMaxSize()
                .padding(bottom = bottomContentPadding),
        contentPadding = PaddingValues(bottom = 16.dp, top = 4.dp),
    ) {
        item {
            Column(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .onSizeChanged { headerHeightPx = it.height }
                        .graphicsLayer { alpha = 1f - heroCollapseFraction },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                // Back button is part of the header, so it scrolls away with the title.
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .padding(horizontal = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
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
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        item(key = "mode-gap") { Spacer(modifier = Modifier.height(4.dp)) }
        modeContent()
    }
}
