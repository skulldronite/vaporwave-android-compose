package com.vui.vaporwave.ui.screens.library

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.FormatListNumbered
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.SortByAlpha
import androidx.compose.ui.graphics.vector.ImageVector
import com.vui.vaporwave.model.AudioTrack
import com.vui.vaporwave.model.sortedByName

enum class LibrarySortOption(
    val label: String,
    val icon: ImageVector,
) {
    NAME("Name", Icons.Default.SortByAlpha),
    DATE_ADDED("Date Added", Icons.Default.Schedule),
    ARTIST("Artist", Icons.Default.Person),
    TRACK_NUMBER("Track Number", Icons.Default.FormatListNumbered),
    SHORTEST("Shortest First", Icons.Default.ArrowUpward),
    LONGEST("Longest First", Icons.Default.ArrowDownward),
    MOST_TRACKS("Most Tracks", Icons.Default.ArrowDownward),
    LEAST_TRACKS("Least Tracks", Icons.Default.ArrowUpward),
}
