package com.vui.vaporwave.service

import org.junit.Assert.assertEquals
import org.junit.Test

class BitmapSamplingTest {
    @Test
    fun aBigCoverIsShrunkByPowersOfTwoWithoutGoingBelowTheTarget() {
        assertEquals(4, sampleSizeFor(3000, 2000, 512))
        assertEquals(2, sampleSizeFor(1024, 768, 512))
        assertEquals(8, sampleSizeFor(4096, 100, 512))
    }

    @Test
    fun aSmallCoverIsLeftAlone() {
        assertEquals(1, sampleSizeFor(512, 512, 512))
        assertEquals(1, sampleSizeFor(100, 100, 512))
        assertEquals(1, sampleSizeFor(0, 0, 512))
    }

    @Test
    fun corruptMaximumDimensionsDoNotOverflowTheDivisor() {
        assertEquals(1 shl 30, sampleSizeFor(Int.MAX_VALUE, 1, 1))
    }

    @Test(expected = IllegalArgumentException::class)
    fun aZeroTargetIsRejected() {
        sampleSizeFor(100, 100, 0)
    }
}
