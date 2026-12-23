package com.vui.vaporwave.data.lyrics

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.io.StringReader

class BoundedLyricsTextTest {
    @Test
    fun textExactlyAtTheLimitIsKept() {
        assertEquals("verse", StringReader("verse").readLyricsText(5))
    }

    @Test
    fun theLargestLimitDoesNotOverflowTheReadSize() {
        assertEquals("verse", StringReader("verse").readLyricsText(Int.MAX_VALUE))
    }

    @Test
    fun textBeyondTheLimitIsRejected() {
        assertNull(StringReader("verses").readLyricsText(5))
    }

    @Test
    fun anEmptyReaderIsAllowedWithAZeroLimit() {
        assertEquals("", StringReader("").readLyricsText(0))
        assertNull(StringReader("a").readLyricsText(0))
    }
}
