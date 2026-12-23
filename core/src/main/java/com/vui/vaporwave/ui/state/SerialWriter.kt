package com.vui.vaporwave.ui.state

import android.util.Log
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.supervisorScope
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/**
 * Runs persistence writes one after another, in the order they were requested. Each write hops to a
 * background thread on its own, so two quick changes could otherwise finish out of order and leave
 * the older value saved.
 */
internal class SerialWriter(
    private val scope: CoroutineScope,
    private val onFailure: (Exception) -> Unit = { Log.e("VaporwavePersistence", "Persistence write failed", it) },
) {
    private val lock = Mutex()

    // Persistence can fail with provider-specific exceptions. Each block runs as its own supervised child, so every
    // failure reaches the handler and is reported without cancelling the scope or the writes queued behind it.
    private val failureHandler =
        CoroutineExceptionHandler { _, error ->
            if (error !is Exception) throw error
            onFailure(error)
        }

    fun write(block: suspend () -> Unit) {
        scope.launch {
            lock.withLock {
                supervisorScope { launch(failureHandler) { block() } }
            }
        }
    }
}
