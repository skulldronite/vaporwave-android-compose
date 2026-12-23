package com.vui.vaporwave.data.lyrics

/** Where a track's sibling `.lrc` file lives, as a file path and as a Storage Access Framework document. */
object LrcLocations {
    /** `/music/a/song.mp3` -> `/music/a/song.lrc`. Only a dot in the file name counts, not one in a folder name. */
    fun lrcPathFor(audioPath: String): String {
        val dot = audioPath.lastIndexOf('.')
        val base = if (dot > audioPath.lastIndexOf('/')) audioPath.substring(0, dot) else audioPath
        return "$base.lrc"
    }

    /**
     * The document id of [lrcPath] within a folder the user granted, or null if the file isn't
     * inside it. ExternalStorageProvider (the provider behind every on-device folder grant) ids a
     * document as `volume:path/from/volume/root`, so the file can be addressed directly instead
     * of searching the granted tree for it -- which is slow (a query per entry) and can't tell two
     * same-named files in different folders apart.
     *
     * @param treeDocumentId the granted folder's id, e.g. `primary:Music` or `1234-5678:`
     * @param primaryRoot where the primary volume is mounted, e.g. `/storage/emulated/0`
     */
    fun safDocumentId(
        treeDocumentId: String,
        primaryRoot: String,
        lrcPath: String,
    ): String? {
        val volume = treeDocumentId.substringBefore(':')
        val grantedFolder = treeDocumentId.substringAfter(':', "")
        val volumeRoot = if (volume == "primary") primaryRoot else "/storage/$volume"
        if (!lrcPath.startsWith("$volumeRoot/")) return null
        val relative = lrcPath.removePrefix("$volumeRoot/")
        val insideGrant = grantedFolder.isEmpty() || relative.startsWith("$grantedFolder/")
        return if (insideGrant) "$volume:$relative" else null
    }
}
