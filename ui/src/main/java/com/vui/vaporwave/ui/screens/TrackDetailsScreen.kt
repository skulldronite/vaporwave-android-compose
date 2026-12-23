package com.vui.vaporwave.ui.screens

import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.ExtendedTrackMetadata
import com.vui.vaporwave.model.formatSampleRate
import com.vui.vaporwave.ui.components.ArtworkSquare
import com.vui.vaporwave.ui.formatFileSize
import com.vui.vaporwave.ui.rememberIsLandscape

private const val LANDSCAPE_HERO_WEIGHT = 0.38f
private const val LANDSCAPE_ROWS_WEIGHT = 0.62f
private const val CD_BIT_DEPTH = 16

/**
 * Read-only details for a single track: hero art (same treatment as album/artist detail), then
 * every field worth surfacing beyond what's already shown while browsing -- genre, recording
 * date, and file path in particular are fetched on demand by the caller (see
 * TrackResolver.fetchExtendedMetadata) rather than being part of AudioTrack itself.
 */
@Composable
fun TrackDetailsScreen(
    track: AudioTrack,
    extended: ExtendedTrackMetadata?,
    onBack: () -> Unit,
    onEditClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier =
            modifier
                .fillMaxSize()
                .statusBarsPadding(),
    ) {
        TrackDetailsToolbar(onBack, onEditClick)

        val isLandscape = rememberIsLandscape()
        val rows = remember(track, extended) { detailRows(track, extended) }

        if (isLandscape) {
            LandscapeDetails(track, rows)
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(bottom = 32.dp),
            ) {
                item {
                    Column(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 32.dp, vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        TrackHero(track = track, artSize = 200.dp)
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                items(rows) { (label, value) ->
                    DetailRow(label = label, value = value)
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
                }
            }
        }
    }
}

/** Artwork, title and artist on the left, the detail rows on the right. */
@Composable
private fun LandscapeDetails(
    track: AudioTrack,
    rows: List<Pair<String, String>>,
) {
    Row(modifier = Modifier.fillMaxSize()) {
        Column(
            modifier =
                Modifier
                    .weight(LANDSCAPE_HERO_WEIGHT)
                    .fillMaxHeight()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            TrackHero(track = track, artSize = 170.dp)
        }
        LazyColumn(
            modifier =
                Modifier
                    .weight(LANDSCAPE_ROWS_WEIGHT)
                    .fillMaxHeight(),
            contentPadding = PaddingValues(bottom = 16.dp),
        ) {
            items(rows) { (label, value) ->
                DetailRow(label = label, value = value)
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))
            }
        }
    }
}

/** Artwork + title + artist, shared by the portrait list header and the landscape left pane. */
@Composable
private fun ColumnScope.TrackHero(
    track: AudioTrack,
    artSize: Dp,
) {
    ArtworkSquare(track.artworkUri, Icons.Default.MusicNote, artSize, placeholderSize = 64.dp)
    Spacer(modifier = Modifier.height(16.dp))
    Text(
        text = track.title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
    )
    Text(
        text = track.artist,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
    )
}

@Composable
private fun DetailRow(
    label: String,
    value: String,
) {
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 12.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(modifier = Modifier.height(2.dp))
        SelectionContainer {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
            )
        }
    }
}

/**
 * Format badge + bit depth only -- sample rate and bitrate live in their own "Bitrate" row, so
 * unlike track.technicalDetails (which folds all of that together), this leaves both out.
 */
private fun formatOnly(track: AudioTrack): String {
    val parts = mutableListOf(track.formatBadge)
    if (track.bitDepth > CD_BIT_DEPTH) {
        parts.add("${track.bitDepth}-bit")
    }
    return parts.joinToString(" · ")
}

/**
 * Bitrate then sample rate: the scanned bitrate and sample rate where there are any, otherwise the ones fetched
 * on demand for this screen.
 */
private fun formatBitrateRow(
    track: AudioTrack,
    extended: ExtendedTrackMetadata?,
): String {
    val bitrateKbps = track.bitrateKbps.takeIf { it > 0 } ?: extended?.bitrateKbps?.takeIf { it > 0 }
    val sampleRateHz = track.sampleRateHz.takeIf { it > 0 } ?: extended?.sampleRateHz?.takeIf { it > 0 }
    return listOfNotNull(
        bitrateKbps?.let { "$it kbps" },
        sampleRateHz?.let(::formatSampleRate),
    ).joinToString(" · ").ifBlank { "Unknown" }
}

/**
 * The label/value rows. The fields fetched on demand read "Loading..." until that fetch lands (it
 * arrives as [extended]), and only then "Unknown" for anything the file doesn't have.
 */
private fun detailRows(
    track: AudioTrack,
    extended: ExtendedTrackMetadata?,
): List<Pair<String, String>> {
    val missing = if (extended == null) "Loading..." else "Unknown"
    return listOf(
        "Album" to track.album,
        "Genre" to (extended?.genre?.takeIf { it.isNotBlank() } ?: missing),
        "Track Length" to track.formattedDuration,
        "Recording Date" to (extended?.recordingDate?.takeIf { it.isNotBlank() } ?: missing),
        "Track Number" to if (track.trackNumber > 0) track.trackNumber.toString() else "Unknown",
        "Format" to formatOnly(track),
        "Bitrate" to formatBitrateRow(track, extended),
        "Size of File" to formatFileSize(track.sizeBytes),
        "Path of Storage" to
            (extended?.filePath ?: if (extended == null) missing else track.contentUri?.toString() ?: "Unknown"),
    )
}

@Composable
private fun TrackDetailsToolbar(
    onBack: () -> Unit,
    onEditClick: () -> Unit,
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(imageVector = Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = "Track Details",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
        )
        IconButton(onClick = onEditClick) {
            Icon(imageVector = Icons.Default.Edit, contentDescription = "Edit track details")
        }
    }
}
