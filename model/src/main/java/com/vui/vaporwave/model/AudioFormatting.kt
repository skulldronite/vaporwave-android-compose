package com.vui.vaporwave.model

import java.util.Locale

// The badges the tag readers and writers dispatch on.
const val BADGE_MP3 = "MP3"
const val BADGE_FLAC = "FLAC"
const val BADGE_WAV = "WAV"
const val BADGE_M4A = "M4A"

/**
 * The format badge ("FLAC", "MP3", ...) for a file, from its MIME type and, failing that, the
 * extension its [uri] ends with. "AUDIO" when neither says.
 */
fun formatBadgeFor(
    mimeType: String?,
    uri: String?,
): String {
    val mimeBadge = mimeType?.let { badgeForMime(it.substringBefore(';').trim()) }
    if (mimeBadge != null) return mimeBadge
    val path = uri?.substringBefore('?')?.substringBefore('#').orEmpty()
    return when (path.substringAfterLast('.', "").lowercase(Locale.ROOT)) {
        "flac" -> BADGE_FLAC
        "wav" -> BADGE_WAV
        "mp3" -> BADGE_MP3
        "m4a", "mp4" -> BADGE_M4A
        "opus" -> "OPUS"
        "ogg" -> "OGG"
        "aac" -> "AAC"
        "alac" -> "ALAC"
        "aiff", "aif" -> "AIFF"
        "webm" -> "WEBM"
        else -> "AUDIO"
    }
}

private val MIME_BADGES =
    listOf(
        "flac" to BADGE_FLAC,
        "wav" to BADGE_WAV,
        "opus" to "OPUS",
        "ogg" to "OGG",
        "aac" to "AAC",
        "mpeg4" to "AAC",
        "mp3" to BADGE_MP3,
        "mpeg" to BADGE_MP3,
        "mp4" to BADGE_M4A,
        "m4a" to BADGE_M4A,
        "alac" to "ALAC",
        "aiff" to "AIFF",
        "webm" to "WEBM",
    )
private const val HERTZ_PER_KILOHERTZ = 1_000
private const val MILLIS_PER_SECOND = 1_000
private const val SECONDS_PER_MINUTE = 60
private const val SECONDS_PER_HOUR = 3_600

private fun badgeForMime(mimeType: String): String? =
    MIME_BADGES.firstOrNull { (part, _) -> mimeType.contains(part, ignoreCase = true) }?.second

/** A sample rate in kilohertz without trailing zeros: "48 kHz", "44.1 kHz", "22.05 kHz". */
fun formatSampleRate(hz: Int): String {
    if (hz % HERTZ_PER_KILOHERTZ == 0) return "${hz / HERTZ_PER_KILOHERTZ} kHz"
    return String.format(Locale.US, "%.3f", hz.toDouble() / HERTZ_PER_KILOHERTZ).trimEnd('0') + " kHz"
}

/** A playing time as mm:ss, or h:mm:ss once it reaches an hour; a negative time reads as zero. */
fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / MILLIS_PER_SECOND).coerceAtLeast(0)
    val hours = totalSeconds / SECONDS_PER_HOUR
    val minutes = (totalSeconds % SECONDS_PER_HOUR) / SECONDS_PER_MINUTE
    val seconds = totalSeconds % SECONDS_PER_MINUTE
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, minutes, seconds)
    } else {
        String.format(Locale.US, "%02d:%02d", minutes, seconds)
    }
}
