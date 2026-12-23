package com.vui.vaporwave.ui.components.nowplaying

import org.junit.Assert.assertEquals
import org.junit.Test

class VolumeLevelTest {
    @Test
    fun theIconLevelFollowsThePercent() {
        assertEquals(0, volumeLevel(0))
        assertEquals(1, volumeLevel(1))
        assertEquals(1, volumeLevel(30))
        assertEquals(2, volumeLevel(31))
        assertEquals(2, volumeLevel(70))
        assertEquals(3, volumeLevel(71))
        assertEquals(3, volumeLevel(100))
    }
}
