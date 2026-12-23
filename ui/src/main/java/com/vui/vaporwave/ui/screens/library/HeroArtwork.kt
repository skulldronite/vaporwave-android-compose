package com.vui.vaporwave.ui.screens.library

import android.net.Uri
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.vector.ImageVector

/** A centered hero square shown above the title on an album or artist detail page. */
@Immutable
data class HeroArtwork(
    val uri: Uri?,
    val placeholderIcon: ImageVector,
)
