package com.vui.vaporwave.service.engine

import android.os.Handler
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Test
import java.io.IOException

@androidx.annotation.OptIn(UnstableApi::class)
class EnginePlaybackTest {
    @Test
    fun preparingAfterAnOpenFailureRetriesTheCurrentTrack() {
        val backend = mockk<EngineBackend>(relaxed = true)
        every { backend.snapshot() } returns EngineSnapshot()
        val loader = mockk<SourceLoader>(relaxed = true)
        every { loader.open(any(), any()) } answers {
            secondArg<(Result<EngineSource>) -> Unit>().invoke(Result.failure(IOException("Unavailable")))
        }
        val playback = EnginePlayback(backend, loader, mockk<Handler>(relaxed = true)) {}
        playback.focus = mockk(relaxed = true)
        playback.setItems(listOf(mockk<MediaItem>()), 0, 0)

        playback.transport.prepare()
        playback.transport.prepare()

        verify(exactly = 2) { loader.open(any(), any()) }
    }
}
