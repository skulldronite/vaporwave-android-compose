package com.vui.vaporwave.ui.screens.search

import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.material.icons.filled.Search
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.platform.PlatformTextInputInterceptor
import androidx.compose.ui.platform.PlatformTextInputMethodRequest
import com.vui.vaporwave.model.AudioTrack

/** Turns off the IME's fullscreen/extract mode for the text field it wraps. */
@OptIn(ExperimentalComposeUiApi::class)
internal val NoExtractUiInterceptor = PlatformTextInputInterceptor { request, nextHandler ->
    nextHandler.startInputMethod(
        object : PlatformTextInputMethodRequest by request {
            override fun createInputConnection(outAttributes: EditorInfo): InputConnection {
                val connection = request.createInputConnection(outAttributes)
                outAttributes.imeOptions = outAttributes.imeOptions or
                    EditorInfo.IME_FLAG_NO_EXTRACT_UI or EditorInfo.IME_FLAG_NO_FULLSCREEN
                return connection
            }
        }
    )
}

// Lives outside composition (rather than in a remember block) so it survives the search card
// being closed and reopened -- see the comment where it's read, above.
private var lastPlaceholderJoke: String? = null

// Every entry must stay at or under 23 characters (including spaces) so it never wraps or
// truncates in the search field's placeholder slot. Kept impersonal -- about the music/library,
// not jokes directed at the person searching.
private val searchPlaceholderJokes = listOf(
    "Search here!",
    "Whatever you got!",
    "Type something...",
    "Hunting for a track?",
    "Got a tune in mind?",
    "Your library awaits...",
    "Discover something new",
    "Find that earworm",
    "Ready when you are...",
    "Browse the library"
)

/**
 * The single best match for [query] among [tracks], so it can be highlighted -- an exact title
 * match beats a title that merely starts with it, which beats one that just contains it, which
 * beats a match found only in artist/album/format. Ties keep whichever came first.
 */
internal fun findClosestMatch(tracks: List<AudioTrack>, query: String): AudioTrack? {
    if (query.isBlank()) return null
    fun score(track: AudioTrack): Int {
        val title = track.title
        return when {
            title.equals(query, ignoreCase = true) -> 5
            title.startsWith(query, ignoreCase = true) -> 4
            title.contains(query, ignoreCase = true) -> 3
            track.artist.contains(query, ignoreCase = true) || track.album.contains(query, ignoreCase = true) -> 2
            else -> 1
        }
    }
    return tracks.maxByOrNull { score(it) }
}

/**
 * A fresh placeholder line for the search field. Picked once per time the card opens rather than
 * per keystroke -- a joke that changes out from under you while you're still typing would just be
 * distracting. Excludes whatever was shown last time (tracked outside composition so it survives
 * across opens) so consecutive genuine opens don't have a real chance of repeating the same line
 * back to back.
 */
internal fun pickPlaceholderJoke(): String = searchPlaceholderJokes
    .filterNot { it == lastPlaceholderJoke }
    .random()
    .also { lastPlaceholderJoke = it }
