package com.vui.vaporwave.model

import androidx.compose.runtime.Immutable

/** Progress of writing edited tags back to the audio files. */
@Immutable
sealed class MetadataSaveState {
    object Idle : MetadataSaveState()

    /** [done] of [total] files written so far. */
    data class Saving(
        val done: Int = 0,
        val total: Int = 0,
    ) : MetadataSaveState()

    data class Done(
        val successCount: Int,
        val totalCount: Int,
    ) : MetadataSaveState()

    data class Error(
        val message: String,
    ) : MetadataSaveState()
}

/**
 * How a save that tried [totalCount] files, [successCount] of which worked and the rest failed
 * with [errors], is reported: the first error, and how many more there were.
 */
fun metadataSaveOutcome(
    successCount: Int,
    totalCount: Int,
    errors: List<String>,
): MetadataSaveState {
    if (errors.isEmpty()) return MetadataSaveState.Done(successCount, totalCount)
    val summary = errors.first() + if (errors.size > 1) " (and ${errors.size - 1} more)" else ""
    return MetadataSaveState.Error(if (successCount > 0) "Saved $successCount of $totalCount -- $summary" else summary)
}
