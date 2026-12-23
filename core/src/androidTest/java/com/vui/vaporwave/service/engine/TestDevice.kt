package com.vui.vaporwave.service.engine

import android.os.ParcelFileDescriptor
import android.os.SystemClock
import androidx.test.platform.app.InstrumentationRegistry

private const val AWAIT_TIMEOUT_MS = 20_000L
private const val AWAIT_POLL_MS = 50L

internal fun shell(command: String): String {
    val output = InstrumentationRegistry.getInstrumentation().uiAutomation.executeShellCommand(command)
    return ParcelFileDescriptor.AutoCloseInputStream(output).use { it.readBytes().decodeToString() }
}

internal fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

/** Waits for a condition that has to be read on the main thread, such as controller state. */
internal fun await(condition: () -> Boolean) =
    poll {
        var done = false
        onMain { done = condition() }
        done
    }

/** Waits for a condition that is checked on the test thread. */
internal fun poll(condition: () -> Boolean) {
    val deadline = SystemClock.elapsedRealtime() + AWAIT_TIMEOUT_MS
    while (!condition()) {
        check(SystemClock.elapsedRealtime() < deadline) { "Service/controller state timed out" }
        SystemClock.sleep(AWAIT_POLL_MS)
    }
}
