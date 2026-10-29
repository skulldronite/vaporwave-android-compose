package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.size.Size

/**
 * The framed hero square on album / artist / playlist / genre detail pages. [onEditPlaylistArtwork]
 * (playlist detail only) adds a small pencil button on its bottom-right corner.
 */
@Composable
internal fun DetailHeroArtwork(
    heroArtwork: HeroArtwork,
    modifier: Modifier = Modifier,
    onEditPlaylistArtwork: (() -> Unit)? = null
) {
    Box(
        modifier = modifier
            .size(180.dp)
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
}
