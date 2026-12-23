package com.vui.vaporwave.ui.components

import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.request.ImageRequest
import coil3.size.Size
import com.vui.vaporwave.ArtworkCache

/**
 * A square artwork request sized for a slot of [size] on this screen. Embedded album art can be
 * 1400-3000px, so it is decoded at the slot's real pixel size (not full resolution), which is also
 * sharp at every screen density instead of a fixed pixel count that is soft on dense displays.
 */
@Composable
internal fun rememberArtworkRequest(
    uri: Uri,
    size: Dp,
): ImageRequest {
    val sizePx = with(LocalDensity.current) { size.roundToPx() }
    return rememberArtworkRequest(uri, sizePx)
}

/** Fixed-pixel artwork request, with the same invalidation keys as density-sized thumbnails. */
@Composable
internal fun rememberArtworkRequest(
    uri: Uri,
    sizePx: Int,
): ImageRequest {
    val context = LocalContext.current
    val version by ArtworkCache.version.collectAsStateWithLifecycle()
    return remember(uri, sizePx, context, version) {
        val cacheKey = "$uri@${sizePx}x$sizePx#v$version"
        ImageRequest
            .Builder(context)
            .data(uri)
            .memoryCacheKey(cacheKey)
            .diskCacheKey(cacheKey)
            .size(Size(sizePx, sizePx))
            .build()
    }
}
