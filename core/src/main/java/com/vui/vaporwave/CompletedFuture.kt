package com.vui.vaporwave

import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import java.util.concurrent.Future

/** Reads only completed futures. Failed results retain their cause, and interruption stays observable. */
internal fun <T> Future<T>.completedResult(): Result<T>? {
    if (!isDone) return null
    return try {
        Result.success(get())
    } catch (error: ExecutionException) {
        Result.failure(error.cause ?: error)
    } catch (error: CancellationException) {
        Result.failure(error)
    } catch (error: InterruptedException) {
        Thread.currentThread().interrupt()
        Result.failure(error)
    }
}
