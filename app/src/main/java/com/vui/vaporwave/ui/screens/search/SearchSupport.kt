package com.vui.vaporwave.ui.screens.search

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Stable
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.searchKey

private const val EXACT_TITLE_SCORE = 5
private const val TITLE_PREFIX_SCORE = 4
private const val TITLE_CONTAINS_SCORE = 3
private const val ARTIST_OR_ALBUM_SCORE = 2

/** Turns off the IME's fullscreen/extract mode for the text field it wraps. */
@OptIn(ExperimentalComposeUiApi::class)
internal val NoExtractUiInterceptor =
    PlatformTextInputInterceptor { request, nextHandler ->
        nextHandler.startInputMethod(
            object : PlatformTextInputMethodRequest by request {
                override fun createInputConnection(outAttributes: EditorInfo): InputConnection {
                    val connection = request.createInputConnection(outAttributes)
                    outAttributes.imeOptions = outAttributes.imeOptions or
                        EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
                    return connection
                }
            },
        )
    }

// Lives outside composition (rather than in a remember block) so it survives the search card
// being closed and reopened -- see the comment where it's read, above.
private var lastPlaceholderHint: String? = null

// Every entry must stay at or under MAX_HINT_LENGTH characters (including spaces) so it never
// wraps or truncates in the search field's placeholder slot. Kept impersonal -- about the
// music/library, not directed at the person searching.
internal const val MAX_HINT_LENGTH = 23

internal val searchPlaceholderHints =
    listOf(
        "Search here!",
        "Whatever you got!",
        "Type something...",
        "Hunting for a track?",
        "Got a tune in mind?",
        "Your library awaits...",
        "Discover something new",
        "Find that earworm",
        "Ready when you are...",
        "Browse the library",
    )

/**
 * The single best match for [query] among [tracks], so it can be highlighted -- an exact title
 * match beats a title that merely starts with it, which beats one that just contains it, which
 * beats a match found only in artist/album. Ties keep whichever came first. Null when nothing
 * matches by name (a match on the format alone is not a "closest" track). Case and accents are
 * ignored.
 */
internal fun findClosestMatch(
    tracks: List<AudioTrack>,
    query: String,
): AudioTrack? = if (query.isBlank()) null else bestMatch(tracks, searchKey(query))

private fun bestMatch(
    tracks: List<AudioTrack>,
    key: String,
): AudioTrack? =
    tracks
        .map { it to matchScore(it, key) }
        .maxByOrNull { it.second }
        ?.takeIf { it.second > 0 }
        ?.first

private fun matchScore(
    track: AudioTrack,
    key: String,
): Int {
    // The track's ready-made keys, so typing does not normalise every title again: title, artist, album, format.
    val fields = track.searchText.split('\n')
    val title = fields.first()
    return when {
        title == key -> EXACT_TITLE_SCORE
        title.startsWith(key) -> TITLE_PREFIX_SCORE
        title.contains(key) -> TITLE_CONTAINS_SCORE
        fields.subList(1, fields.lastIndex).any { it.contains(key) } -> ARTIST_OR_ALBUM_SCORE
        else -> 0
    }
}

/**
 * A fresh placeholder line for the search field. Picked once per time the card opens rather than
 * per keystroke -- a line that changes out from under you while you're still typing would just be
 * distracting. Excludes whatever was shown last time (tracked outside composition so it survives
 * across opens) so consecutive genuine opens don't have a real chance of repeating the same line
 * back to back.
 */
internal fun pickPlaceholderHint(): String =
    searchPlaceholderHints
        .filterNot { it == lastPlaceholderHint }
        .random()
        .also { lastPlaceholderHint = it }

/**
 * Which result rows have already played their entrance animation during this search session, so a row
 * scrolled away and back (which recreates its state) appears at once instead of replaying it.
 */
@Stable
internal class RowEntranceTracker {
    private val played = HashSet<Long>()

    fun hasPlayed(trackId: Long): Boolean = trackId in played

    fun markPlayed(trackId: Long) {
        played += trackId
    }

    fun clear() = played.clear()
}
