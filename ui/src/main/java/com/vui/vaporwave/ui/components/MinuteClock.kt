package com.vui.vaporwave.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.produceState
import kotlinx.coroutines.delay

private const val MINUTE_MS = 60_000L

/** The current time in milliseconds, refreshed every minute, for labels like "5 minutes ago" that must not go stale. */
@Composable
fun rememberMinuteClock(): State<Long> =
    produceState(System.currentTimeMillis()) {
        while (true) {
            delay(MINUTE_MS)
            value = System.currentTimeMillis()
        }
    }
