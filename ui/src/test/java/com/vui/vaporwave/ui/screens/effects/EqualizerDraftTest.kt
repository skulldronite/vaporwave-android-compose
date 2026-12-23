package com.vui.vaporwave.ui.screens.effects

import org.junit.Assert.assertEquals
import org.junit.Test

class EqualizerDraftTest {
    @Test
    fun savedGainsSeedUntouchedSlidersAfterLoading() {
        val draft = EqualizerDraft(2, emptyList())
        draft.adoptSaved(listOf(2f, -2f))
        assertEquals(listOf(2f, -2f), draft.values.toList())
    }

    @Test
    fun latePreferencesCannotUndoAnExplicitResetToZero() {
        val draft = EqualizerDraft(2, listOf(2f, 0f))
        draft.set(0, 0f)
        draft.adoptSaved(listOf(2f, 0f))
        assertEquals(listOf(0f, 0f), draft.values.toList())
    }

    @Test
    fun mismatchedSavedBandsDoNotChangeTheDeviceLayout() {
        val draft = EqualizerDraft(2, emptyList())
        draft.adoptSaved(listOf(2f))
        assertEquals(listOf(0f, 0f), draft.values.toList())
    }
}
