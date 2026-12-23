package com.vui.vaporwave.ui.screens.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Draw
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.ui.components.ArtworkSquare

/**
 * The framed hero square on album / artist / playlist / genre detail pages. [onEditPlaylistArtwork]
 * (playlist detail only) adds a small pencil button on its bottom-right corner.
 */
@Composable
internal fun DetailHeroArtwork(
    heroArtwork: HeroArtwork,
    modifier: Modifier = Modifier,
    size: Dp = 180.dp,
    onEditPlaylistArtwork: (() -> Unit)? = null,
) {
    ArtworkSquare(heroArtwork.uri, heroArtwork.placeholderIcon, size, modifier) {
        if (onEditPlaylistArtwork != null) {
            // A 32dp button inside a 48dp touch target.
            Box(
                modifier =
                    Modifier
                        .align(Alignment.BottomEnd)
                        .minimumInteractiveComponentSize()
                        .clip(CircleShape)
                        .clickable(role = Role.Button, onClick = onEditPlaylistArtwork),
                contentAlignment = Alignment.Center,
            ) {
                Surface(
                    modifier = Modifier.size(32.dp),
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary,
                    shadowElevation = 3.dp,
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Draw,
                            contentDescription = "Choose playlist artwork",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            }
        }
    }
}
