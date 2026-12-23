package com.vui.vaporwave

import android.util.Log
import kotlinx.coroutines.CancellationException
import java.io.IOException

/**
 * Runs a call into Android's media providers or codecs, turning the failures they document into a [Result] that
 * keeps the cause. Anything else is a programming error and is left to surface.
 */
internal inline fun <T> mediaAccess(
    operation: String,
    block: () -> T,
): Result<T> =
    try {
        Result.success(block())
    } catch (error: CancellationException) {
        // A CancellationException is an IllegalStateException, so it has to be let through first.
        throw error
    } catch (error: IOException) {
        mediaFailure(operation, error)
    } catch (error: IllegalArgumentException) {
        mediaFailure(operation, error)
    } catch (error: IllegalStateException) {
        mediaFailure(operation, error)
    } catch (error: SecurityException) {
        mediaFailure(operation, error)
    } catch (error: UnsupportedOperationException) {
        mediaFailure(operation, error)
    }

internal fun <T> mediaFailure(
    operation: String,
    error: Exception,
): Result<T> {
    Log.d("VaporwaveMedia", operation, error)
    return Result.failure(error)
}
