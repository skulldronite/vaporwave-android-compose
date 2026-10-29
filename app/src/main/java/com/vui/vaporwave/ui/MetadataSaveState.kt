package com.vui.vaporwave.ui

/** Progress of writing edited tags back to the audio files. */
sealed class MetadataSaveState {
    object Idle : MetadataSaveState()
    object Saving : MetadataSaveState()
    data class Done(val successCount: Int, val totalCount: Int) : MetadataSaveState()
    data class Error(val message: String) : MetadataSaveState()
}
