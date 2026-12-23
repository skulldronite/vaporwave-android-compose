package com.vui.vaporwave.ui.playback

import android.app.Application
import androidx.media3.common.MediaItem
import androidx.media3.session.MediaController
import com.vui.vaporwave.model.track
import com.vui.vaporwave.service.PlaybackHost
import com.vui.vaporwave.ui.state.LibraryState
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class QueueControllerConnectionTest {
    @Test
    fun anOldQueueBuildCannotMutateTheControllerAfterAReconnect() =
        runTest {
            val application = mockk<Application>(moreInterfaces = arrayOf(PlaybackHost::class))
            every { (application as PlaybackHost).notificationBitmapLoader } returns mockk(relaxed = true)
            val oldController = mockk<MediaController>(relaxed = true)
            every { oldController.isConnected } returns true
            var currentController = oldController
            val connection = mockk<PlayerConnection>()
            every { connection.controller } answers { currentController }
            val queue =
                QueueController(
                    application,
                    this,
                    connection,
                    mockk<LibraryState>(),
                    PlaybackState(),
                    StandardTestDispatcher(testScheduler),
                )

            val song = track(1L)
            queue.playTrack(song, listOf(song))
            currentController = mockk(relaxed = true)
            advanceUntilIdle()

            verify(exactly = 0) { oldController.setMediaItems(any<List<MediaItem>>(), any(), any()) }
            verify(exactly = 0) { oldController.prepare() }
            verify(exactly = 0) { oldController.play() }
        }
}
