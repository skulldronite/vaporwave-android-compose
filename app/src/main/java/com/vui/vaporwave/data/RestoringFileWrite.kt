package com.vui.vaporwave.data

import java.io.IOException

/** Keeps a failed replacement distinct from a failed restoration, including a revoked write grant. */
internal fun writeRestoringOnFailure(
    original: ByteArray,
    rewritten: ByteArray,
    write: (ByteArray) -> Boolean,
): Boolean {
    try {
        return write(rewritten)
    } catch (writeError: IOException) {
        val restoreError =
            try {
                if (write(original)) null else IOException("Could not reopen the original file")
            } catch (error: IOException) {
                error
            } catch (error: SecurityException) {
                error
            }
        if (restoreError != null) {
            throw IOException("Save failed and the original file could not be restored", writeError).apply {
                addSuppressed(restoreError)
            }
        }
        throw writeError
    }
}
