package com.vui.vaporwave.ui.screens.artist

import android.net.Uri
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.Dp

@Composable
internal fun ArtistDetailBody(
    title: String,
    subtitle: String,
    heroArtworkUri: Uri?,
    viewMode: ArtistViewMode,
    albumSort: ArtistAlbumSortOption,
    animateSwitch: Boolean,
    listState: LazyListState,
    bottomContentPadding: Dp,
    isLandscape: Boolean,
    onBack: () -> Unit,
    onViewModeChange: (ArtistViewMode) -> Unit,
    onAlbumSortChange: (ArtistAlbumSortOption) -> Unit,
    onShuffleClick: () -> Unit,
    modeContent: LazyListScope.() -> Unit,
) {
    if (isLandscape) {
        ArtistLandscapeLayout(
            title = title,
            subtitle = subtitle,
            heroArtworkUri = heroArtworkUri,
            viewMode = viewMode,
            albumSort = albumSort,
            animatePill = animateSwitch,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            onBack = onBack,
            onViewModeChange = onViewModeChange,
            onAlbumSortChange = onAlbumSortChange,
            onShuffleClick = onShuffleClick,
            modeContent = modeContent,
        )
    } else {
        ArtistPortraitList(
            title = title,
            subtitle = subtitle,
            heroArtworkUri = heroArtworkUri,
            viewMode = viewMode,
            albumSort = albumSort,
            animatePill = animateSwitch,
            listState = listState,
            bottomContentPadding = bottomContentPadding,
            onBack = onBack,
            onViewModeChange = onViewModeChange,
            onAlbumSortChange = onAlbumSortChange,
            onShuffleClick = onShuffleClick,
            modeContent = modeContent,
        )
    }
}
