package com.vui.vaporwave.ui

import java.util.Locale

/** A file size as "12.3 MB", or whole kilobytes below a megabyte; "Unknown" when not positive. */
fun formatFileSize(sizeBytes: Long): String {
    if (sizeBytes <= 0L) return "Unknown"
    val kb = sizeBytes / 1024.0
    val mb = kb / 1024.0
    return if (mb >= 1.0) {
        String.format(Locale.US, "%.1f MB", mb)
    } else {
        String.format(Locale.US, "%.0f KB", kb)
    }
}

/** "1 song" or "12 songs". */
fun songCountLabel(count: Int): String = if (count == 1) "1 song" else "$count songs"
