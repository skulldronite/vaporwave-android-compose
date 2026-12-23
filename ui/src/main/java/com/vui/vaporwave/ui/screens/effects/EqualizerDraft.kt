package com.vui.vaporwave.ui.screens.effects

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import kotlinx.collections.immutable.ImmutableList

/** A late preference load may seed untouched sliders, but never overwrites a user's draft. */
@Stable
internal class EqualizerDraft(
    bandCount: Int,
    initial: List<Float>,
) {
    val values =
        mutableStateListOf<Float>().apply {
            addAll(if (initial.size == bandCount) initial else List(bandCount) { 0f })
        }
    private var edited = false

    fun set(
        band: Int,
        gain: Float,
    ) {
        edited = true
        values[band] = gain
    }

    fun adoptSaved(saved: List<Float>) {
        if (!edited && saved.size == values.size) {
            saved.forEachIndexed { band, gain -> values[band] = gain }
        }
    }
}

@Composable
internal fun rememberEqualizerDraft(
    info: EqualizerBandInfo?,
    gains: ImmutableList<Float>,
): EqualizerDraft {
    val draft = remember(info) { EqualizerDraft(info?.bandCount ?: 0, gains) }
    LaunchedEffect(gains, draft) { draft.adoptSaved(gains) }
    return draft
}
