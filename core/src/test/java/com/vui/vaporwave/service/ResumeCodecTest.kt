package com.vui.vaporwave.service

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ResumeCodecTest {
    private fun item(
        id: Int,
        uri: String = "content://media/audio/$id",
        queued: Boolean = false,
    ) = SavedItem(id.toString(), uri, "Title $id", "Artist", "Album", "content://art/$id", queued)

    private fun snapshot(
        count: Int = 3,
        index: Int = 1,
        positionMs: Long = 4_200L,
    ) = ResumeSnapshot(
        (1..count).map {
            item(it)
        },
        index,
        positionMs,
    )

    @Test
    fun aSnapshotSurvivesEncodingAndDecoding() {
        val original = ResumeSnapshot(listOf(item(1), item(2, queued = true)), index = 1, positionMs = 91_000L)

        val decoded = ResumeCodec.decode(ResumeCodec.encode(original))

        assertNotNull(decoded)
        assertEquals(original.items, decoded!!.items)
        assertEquals(1, decoded.index)
        assertEquals(91_000L, decoded.positionMs)
    }

    @Test
    fun missingOptionalTextComesBackAsNull() {
        val bare = ResumeSnapshot(listOf(SavedItem("1", "content://x", null, null, null, null, false)), 0, 0)

        assertEquals(bare.items, ResumeCodec.decode(ResumeCodec.encode(bare))!!.items)
    }

    @Test
    fun damagedOrForeignDataMeansNothingToResume() {
        assertNull(ResumeCodec.decode(""))
        assertNull(ResumeCodec.decode("not json"))
        assertNull(ResumeCodec.decode("""{"v":1,"index":0,"pos":0}"""))
        assertNull(ResumeCodec.decode("""{"v":2,"index":0,"pos":0,"items":[{"id":"1","uri":"content://x"}]}"""))
    }

    @Test
    fun anIndexOrPositionOutOfRangeIsRejected() {
        fun withChange(
            key: String,
            value: Any,
        ): String = JSONObject(ResumeCodec.encode(snapshot())).put(key, value).toString()

        assertNull(ResumeCodec.decode(withChange("index", 3)))
        assertNull(ResumeCodec.decode(withChange("index", -1)))
        assertNull(ResumeCodec.decode(withChange("pos", -5)))
    }

    @Test
    fun anItemThatCouldNotBePlayedIsRejected() {
        assertNull(
            ResumeCodec.decode(
                ResumeCodec.encode(ResumeSnapshot(listOf(item(1, uri = "http://example.com/a.mp3")), 0, 0)),
            ),
        )
        assertNull(ResumeCodec.decode(ResumeCodec.encode(ResumeSnapshot(listOf(item(1, uri = "")), 0, 0))))
        assertNull(ResumeCodec.decode(ResumeCodec.encode(ResumeSnapshot(listOf(item(1).copy(mediaId = "")), 0, 0))))
    }

    @Test
    fun fileAndContentAddressesAreAccepted() {
        val files = ResumeSnapshot(listOf(item(1, uri = "file:///sdcard/a.mp3")), 0, 0)

        assertNotNull(ResumeCodec.decode(ResumeCodec.encode(files)))
    }

    @Test
    fun tooManyItemsOrAnAbsurdlyLongFieldIsRejected() {
        assertNull(ResumeCodec.decode(ResumeCodec.encode(snapshot(count = ResumeCodec.MAX_ITEMS + 1, index = 0))))
        assertNull(
            ResumeCodec.decode(
                ResumeCodec.encode(
                    ResumeSnapshot(
                        listOf(
                            item(
                                1,
                                uri =
                                    "content://" + "x".repeat(3_000),
                            ),
                        ),
                        0,
                        0,
                    ),
                ),
            ),
        )
    }

    @Test
    fun oversizedOptionalMetadataRejectsTheWholeSnapshot() {
        val damaged = ResumeSnapshot(listOf(item(1).copy(title = "x".repeat(2_049))), 0, 0)
        assertNull(ResumeCodec.decode(ResumeCodec.encode(damaged)))
    }

    @Test
    fun malformedLocalAddressesAndRemoteArtworkAreRejected() {
        listOf("content:", "content:relative", "content:///missing-authority", "file:relative").forEach { uri ->
            val damaged = ResumeSnapshot(listOf(item(1, uri)), 0, 0)
            assertNull(uri, ResumeCodec.decode(ResumeCodec.encode(damaged)))
        }
        val remoteArt = ResumeSnapshot(listOf(item(1).copy(artworkUri = "https://example.com/art")), 0, 0)
        assertNull(ResumeCodec.decode(ResumeCodec.encode(remoteArt)))
    }

    @Test
    fun aNonNumericMediaIdCannotBeRestoredAsAnUnresolvableTrack() {
        val damaged = ResumeSnapshot(listOf(item(1).copy(mediaId = "not-a-track")), 0, 0)
        assertNull(ResumeCodec.decode(ResumeCodec.encode(damaged)))
    }

    @Test
    fun anOversizedPayloadIsRejectedBeforeJsonParsing() {
        assertNull(ResumeCodec.decode(" ".repeat(4 * 1024 * 1024 + 1)))
    }

    @Test
    fun theWindowKeepsAFewBeforeAndTheRestAfterUpToTheLimit() {
        val order = (0 until 1_000).toList()

        val window = ResumeCodec.window(order, currentIndex = 500)

        assertEquals(ResumeCodec.MAX_ITEMS, window.indices.size)
        assertEquals(ResumeCodec.ITEMS_BEFORE_CURRENT, window.currentPosition)
        assertEquals(500, window.indices[window.currentPosition])
    }

    @Test
    fun theWindowNearTheStartAndEndOfAShortQueueKeepsEverything() {
        val order = listOf(2, 0, 1)

        val window = ResumeCodec.window(order, currentIndex = 0)

        assertEquals(order, window.indices)
        assertEquals(1, window.currentPosition)
    }

    @Test
    fun aCurrentItemNotInTheOrderFallsBackToTheFirst() {
        val window = ResumeCodec.window(listOf(0, 1, 2), currentIndex = 9)

        assertEquals(0, window.currentPosition)
        assertTrue(window.indices.isNotEmpty())
    }
}
