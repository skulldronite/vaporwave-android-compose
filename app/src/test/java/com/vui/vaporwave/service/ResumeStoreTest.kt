package com.vui.vaporwave.service

import android.content.Context
import com.vui.vaporwave.data.prefs.FakePrefs
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertEquals
import org.junit.Test

class ResumeStoreTest {
    private val preferences = FakePrefs()
    private val context = mockk<Context> { every { getSharedPreferences(any(), any()) } returns preferences }
    private val store = ResumeStore(context)

    private fun snapshot(position: Long) =
        ResumeSnapshot(
            listOf(SavedItem("1", "content://media/audio/1", null, null, null, null, false)),
            0,
            position,
        )

    @Test
    fun anOlderBackgroundSaveCannotReplaceTheFinalPosition() {
        val older = store.nextRevision()
        val latest = store.nextRevision()
        store.save(snapshot(9_000L), latest)
        store.save(snapshot(1_000L), older)
        assertEquals(9_000L, store.load()?.positionMs)
    }

    @Test
    fun ordinarySavesStillReplaceEarlierPositions() {
        store.save(snapshot(1_000L))
        store.save(snapshot(9_000L))
        assertEquals(9_000L, store.load()?.positionMs)
    }
}
