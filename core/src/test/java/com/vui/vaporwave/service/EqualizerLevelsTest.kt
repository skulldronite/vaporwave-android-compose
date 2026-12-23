package com.vui.vaporwave.service

import org.junit.Assert.assertEquals
import org.junit.Test

class EqualizerLevelsTest {
    @Test
    fun decibelsBecomeMillibels() {
        assertEquals(
            listOf(300, -450, 0),
            equalizerLevels(floatArrayOf(3f, -4.5f, 0f), bandCount = 5, minLevel = -1500, maxLevel = 1500),
        )
    }

    @Test
    fun levelsStayInsideTheRangeTheDeviceReports() {
        assertEquals(
            listOf(1500, -1500),
            equalizerLevels(floatArrayOf(20f, -20f), bandCount = 5, minLevel = -1500, maxLevel = 1500),
        )
    }

    @Test
    fun nonFiniteGainsAreAppliedAsFlat() {
        assertEquals(
            listOf(0, 0, 0),
            equalizerLevels(floatArrayOf(Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY), 3, -1500, 1500),
        )
    }

    @Test
    fun onlyBandsTheDeviceHasAreReturned() {
        assertEquals(
            2,
            equalizerLevels(floatArrayOf(1f, 2f, 3f, 4f), bandCount = 2, minLevel = -1500, maxLevel = 1500).size,
        )
    }

    @Test
    fun onlyBandsTheUiSentAGainForAreReturned() {
        assertEquals(1, equalizerLevels(floatArrayOf(1f), bandCount = 5, minLevel = -1500, maxLevel = 1500).size)
    }
}
