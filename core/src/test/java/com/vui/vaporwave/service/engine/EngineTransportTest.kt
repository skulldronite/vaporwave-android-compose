package com.vui.vaporwave.service.engine

import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.annotation.OptIn(UnstableApi::class)
class EngineTransportTest {
    private val backend = mockk<EngineBackend>(relaxed = true)
    private val focus = mockk<PlaybackFocus>(relaxed = true)
    private val host =
        mockk<EngineTransportHost>(relaxed = true) {
            every { backend } returns this@EngineTransportTest.backend
            every { focus } returns this@EngineTransportTest.focus
            every { hasLoadedItem } returns true
        }
    private val transport = EngineTransport(host)

    @Test
    fun deniedFocusRetainsPlayIntentWithoutStartingTheBackend() {
        every { focus.request() } returns false
        transport.prepare()

        transport.setPlaying(true)

        assertTrue(transport.wantsPlay)
        assertTrue(transport.suppressed)
        verify(exactly = 0) { backend.play() }
    }

    @Test
    fun preparingAgainWhilePlayingTakesTheFocusBack() {
        every { focus.request() } returns true
        transport.prepare()
        transport.setPlaying(true)
        transport.fail(IllegalStateException("broken file"))
        transport.prepare()
        verify(exactly = 2) { focus.request() }
    }

    @Test
    fun focusRegainWaitsForAnOpeningDescriptor() {
        every { focus.request() } returns false
        every { host.isOpening } returns true
        transport.prepare()
        transport.setPlaying(true)

        transport.suppress(false)

        assertFalse(transport.suppressed)
        verify(exactly = 0) { backend.play() }
        verify { host.changed() }
    }

    @Test
    fun stopPreservesPositionAndClearsPreparationAndPlayIntent() {
        every { host.positionMs() } returns 1234L
        every { focus.request() } returns true
        transport.prepare()
        transport.setPlaying(true)

        transport.stop()

        verify { host.reset(1234L) }
        verify { backend.pause() }
        verify { focus.abandon() }
        assertFalse(transport.prepared)
        assertFalse(transport.wantsPlay)
    }

    @Test
    fun permanentFocusLossUsesTheMedia3FocusChangeReason() {
        transport.pauseForFocus()

        assertEquals(Player.PLAY_WHEN_READY_CHANGE_REASON_AUDIO_FOCUS_LOSS, transport.reason)
        assertFalse(transport.wantsPlay)
        verify { host.changed() }
    }
}
