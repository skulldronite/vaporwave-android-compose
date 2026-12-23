package com.vui.vaporwave.ui

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.LruCache
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import coil3.SingletonImageLoader
import coil3.request.ImageRequest
import coil3.request.SuccessResult
import coil3.request.allowHardware
import coil3.size.Size
import coil3.toBitmap
import com.vui.vaporwave.ArtworkCache
import com.vui.vaporwave.mediaAccess
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import android.graphics.Color as AndroidColor

// ARGB per artwork URI; NO_ACCENT marks art with no usable colour (e.g. greyscale), so it isn't
// re-decoded every time that track comes round again. A failed load is not remembered at all.
private const val NO_ACCENT = 0
private const val SAMPLE_EDGE_PIXELS = 64
private const val HUE_BUCKET_COUNT = 24
private const val MIN_PIXEL_ALPHA = 128
private const val MIN_PIXEL_SATURATION = 0.25f
private const val MIN_PIXEL_VALUE = 0.2f
private const val MAX_PIXEL_VALUE = 0.97f
private const val HUE_CIRCLE_DEGREES = 360f
private const val MIN_COLOR_WEIGHT = 4f
private const val RGB_CHANNEL_MAX = 255
private const val ACCENT_VALUE_GAIN = 1.08f
private const val ACCENT_VALUE_OFFSET = 0.02f
private const val MIN_ACCENT_VALUE = 0.72f
private const val MIN_ACCENT_SATURATION = 0.5f
private const val MAX_ACCENT_VALUE = 0.98f
private val accentCache = LruCache<String, Int>(64)

/**
 * The dominant vivid colour of [artworkUri]'s cover, or null while it's loading, when there's no
 * artwork, or when the artwork has no usable colour. Holds the previous track's colour until the
 * new one is ready, so changing track fades between two colours instead of flashing the fallback.
 * Looked at again when cover art is saved, in case it was this track's.
 */
@Composable
fun rememberArtworkAccent(artworkUri: Uri?): Color? {
    val context = LocalContext.current
    val artworkVersion by ArtworkCache.version.collectAsState()
    var accent by remember { mutableStateOf<Color?>(null) }
    LaunchedEffect(artworkUri, artworkVersion) {
        accent = if (artworkUri == null) null else loadArtworkAccent(context, artworkUri)
    }
    return accent
}

private suspend fun loadArtworkAccent(
    context: Context,
    uri: Uri,
): Color? {
    val key = uri.toString() + ArtworkCache.keySuffix
    val argb = accentCache.get(key) ?: extractAccent(context, uri)?.also { accentCache.put(key, it) }
    return argb?.takeIf { it != NO_ACCENT }?.let { Color(it) }
}

/** The colour as ARGB, NO_ACCENT for a cover without one, or null if the cover could not be loaded. */
private suspend fun extractAccent(
    context: Context,
    uri: Uri,
): Int? =
    withContext(Dispatchers.Default) {
        mediaAccess("Extract artwork accent") {
            val request =
                ImageRequest
                    .Builder(context)
                    .data(uri)
                    .size(Size(SAMPLE_EDGE_PIXELS, SAMPLE_EDGE_PIXELS))
                    .allowHardware(false)
                    .build()
            val result = SingletonImageLoader.get(context).execute(request)
            val bitmap = (result as? SuccessResult)?.image?.toBitmap()
            bitmap?.let { dominantVividColor(it)?.toArgb() ?: NO_ACCENT }
        }.getOrNull()
    }

/**
 * Buckets every reasonably colourful pixel by hue, weighting each by how saturated and bright it
 * is, and takes the average colour of the heaviest bucket -- then nudges it into a range that
 * still reads clearly on both light and dark backgrounds. Washed-out, near-black and near-white
 * pixels are ignored; null when nothing colourful is left.
 */
private fun dominantVividColor(bitmap: Bitmap): Color? {
    val width = bitmap.width
    val height = bitmap.height
    val pixels = IntArray(width * height)
    bitmap.getPixels(pixels, 0, width, 0, 0, width, height)

    val buckets = HueBuckets()
    pixels.forEach(buckets::add)
    return buckets.dominant()
}

private class HueBuckets {
    private val weight = FloatArray(HUE_BUCKET_COUNT)
    private val sumR = FloatArray(HUE_BUCKET_COUNT)
    private val sumG = FloatArray(HUE_BUCKET_COUNT)
    private val sumB = FloatArray(HUE_BUCKET_COUNT)
    private val hsv = FloatArray(3)

    fun add(pixel: Int) {
        if (AndroidColor.alpha(pixel) < MIN_PIXEL_ALPHA) return
        AndroidColor.colorToHSV(pixel, hsv)
        val saturation = hsv[1]
        val value = hsv[2]
        if (saturation < MIN_PIXEL_SATURATION || value < MIN_PIXEL_VALUE || value > MAX_PIXEL_VALUE) return
        val contribution = saturation * value
        val bucket = (hsv[0] / (HUE_CIRCLE_DEGREES / HUE_BUCKET_COUNT)).toInt().coerceIn(0, HUE_BUCKET_COUNT - 1)
        weight[bucket] += contribution
        sumR[bucket] += AndroidColor.red(pixel) * contribution
        sumG[bucket] += AndroidColor.green(pixel) * contribution
        sumB[bucket] += AndroidColor.blue(pixel) * contribution
    }

    fun dominant(): Color? {
        var best = 0
        for (i in 1 until HUE_BUCKET_COUNT) if (weight[i] > weight[best]) best = i
        if (weight[best] < MIN_COLOR_WEIGHT) return null
        val r = (sumR[best] / weight[best]).toInt().coerceIn(0, RGB_CHANNEL_MAX)
        val g = (sumG[best] / weight[best]).toInt().coerceIn(0, RGB_CHANNEL_MAX)
        val b = (sumB[best] / weight[best]).toInt().coerceIn(0, RGB_CHANNEL_MAX)
        AndroidColor.RGBToHSV(r, g, b, hsv)
        hsv[1] = hsv[1].coerceAtLeast(MIN_ACCENT_SATURATION)
        hsv[2] = (hsv[2] * ACCENT_VALUE_GAIN + ACCENT_VALUE_OFFSET).coerceIn(MIN_ACCENT_VALUE, MAX_ACCENT_VALUE)
        return Color(AndroidColor.HSVToColor(hsv))
    }
}
