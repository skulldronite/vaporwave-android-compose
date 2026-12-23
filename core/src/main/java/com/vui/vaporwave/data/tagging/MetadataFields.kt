package com.vui.vaporwave.data.tagging

/**
 * Editable tag fields from the Metadata Editor. Every text field is the literal value to write --
 * blank means "clear this tag", never "leave it alone" -- so callers must prefill fields with the
 * track's current values before handing this to a writer, or an untouched field will wipe the tag.
 * The two numbers are the exception: 0 leaves the file's number alone, because the library can read
 * 0 for a number the file does have; removing one takes the explicit clear flag.
 */
data class MetadataFields(
    val title: String,
    val artist: String,
    val album: String,
    val albumArtist: String,
    val genre: String,
    val recordingDate: String,
    /** 0 means "no number to write": the file's own track number is kept unless [clearTrackNumber] is set. */
    val trackNumber: Int,
    /** 0 means "no number to write": the file's own disc number is kept unless [clearDiscNumber] is set. */
    val discNumber: Int,
    /** New cover art to embed, or null to leave existing artwork untouched. */
    val artworkJpeg: ByteArray? = null,
    /** The person emptied a track number that had a value, so the file's one is removed. */
    val clearTrackNumber: Boolean = false,
    val clearDiscNumber: Boolean = false,
) {
    /** These fields for a single-track edit, with a number that went from a value to empty marked for removal. */
    fun forTrackEdit(baseline: MetadataFields): MetadataFields =
        copy(
            clearTrackNumber = baseline.trackNumber > 0 && trackNumber == 0,
            clearDiscNumber = baseline.discNumber > 0 && discNumber == 0,
        )
}
