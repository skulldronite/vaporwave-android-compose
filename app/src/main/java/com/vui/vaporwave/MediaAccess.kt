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
    runCatching(block).onFailure { error ->
        if (!isMediaFailure(error)) throw error
        Log.d("VaporwaveMedia", operation, error)
    }

/**
 * The media framework reports many native failures (a file it cannot parse, an effect engine that will not start)
 * as a plain [RuntimeException], so exactly that class counts too. Its other subclasses, such as a null pointer or
 * an index out of bounds, do not. Cancellation is an [IllegalStateException] and is never a media failure.
 */
internal fun isMediaFailure(error: Throwable): Boolean =
    error !is CancellationException &&
        (
            error is IOException ||
                error is IllegalArgumentException ||
                error is IllegalStateException ||
                error is SecurityException ||
                error is UnsupportedOperationException ||
                error.javaClass == RuntimeException::class.java
        )
