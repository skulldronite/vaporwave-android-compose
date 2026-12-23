package com.vui.vaporwave.service.engine

import android.content.Context
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

@androidx.annotation.OptIn(UnstableApi::class)
class EnginePlayerTest {
    @Test fun customTimelineHandlesPlaylistEditsAndParameters() =
        withPlayer { player, backend ->
            onMain {
                player.setMediaItems(listOf(item("A"), item("B"), item("C")), 1, 1500)
                player.prepare()
                player.play()
                assertEquals("B", player.currentMediaItem?.mediaId)
                assertEquals(Player.STATE_READY, player.playbackState)
                player.shuffleModeEnabled = true
                player.setPlayOrder(listOf(1, 2, 0))
                assertEquals(2, player.nextMediaItemIndex)
                player.addMediaItem(0, item("X"))
                assertEquals("B", player.currentMediaItem?.mediaId)
                player.moveMediaItem(0, 3)
                player.removeMediaItem(3)
                assertEquals(listOf("A", "B", "C"), player.queue.items.map { it.mediaId })
                player.playbackParameters = PlaybackParameters(4f, 0.25f)
                assertEquals(2.5f, backend.speedValue)
                assertEquals(0.5f, backend.pitchValue)
                var oldSeekPosition = -1L
                player.addListener(
                    object : Player.Listener {
                        override fun onPositionDiscontinuity(
                            oldPosition: Player.PositionInfo,
                            newPosition: Player.PositionInfo,
                            reason: Int,
                        ) {
                            oldSeekPosition = oldPosition.positionMs
                        }
                    },
                )
                player.seekTo(3500)
                assertTrue(player.currentPosition >= 3500)
                assertTrue(oldSeekPosition in 0L until 3500L)
                player.clearMediaItems()
                assertEquals(0, player.mediaItemCount)
                assertEquals(0, player.currentPosition)
            }
        }

    @Test fun endEventAdvancesAndRepeatOneReloadsSameEntry() =
        withPlayer { player, backend ->
            onMain {
                player.setMediaItems(listOf(item("A"), item("B")))
                player.prepare()
                player.play()
                backend.value = backend.value.copy(trackEnded = true, playing = false)
            }
            await { player.currentMediaItem?.mediaId == "B" }
            onMain {
                player.repeatMode = Player.REPEAT_MODE_ONE
                backend.value = backend.value.copy(trackEnded = true, playing = false)
            }
            SystemClock.sleep(600)
            onMain {
                assertEquals("B", player.currentMediaItem?.mediaId)
                assertEquals(3, backend.loads)
                player.repeatMode = Player.REPEAT_MODE_OFF
                backend.value = backend.value.copy(trackEnded = true, playing = false)
            }
            await { player.playbackState == Player.STATE_ENDED }
            onMain {
                assertTrue(player.playWhenReady)
                player.seekTo(1000)
                assertTrue(backend.value.playing)
                assertTrue(player.isPlaying)
                assertEquals(Player.STATE_READY, player.playbackState)
            }
        }

    private fun item(id: String) =
        MediaItem
            .Builder()
            .setMediaId(id)
            .setUri("content://test/$id")
            .build()

    private fun withPlayer(block: (EnginePlayer, FakeBackend) -> Unit) {
        val backend = FakeBackend()
        lateinit var player: EnginePlayer
        onMain {
            player =
                EnginePlayer(
                    ApplicationProvider.getApplicationContext<Context>(),
                    backend,
                    object : SourceLoader {
                        override fun open(
                            item: MediaItem,
                            complete: (Result<EngineSource>) -> Unit,
                        ) {
                            complete(Result.success(EngineSource(-1)))
                        }

                        override fun release() = Unit
                    },
                    {
                        object : PlaybackFocus {
                            override fun request() = true

                            override fun abandon() = Unit

                            override fun setPlaying(playing: Boolean) = Unit

                            override fun release() = Unit
                        }
                    },
                )
        }
        try {
            block(player, backend)
        } finally {
            onMain { player.release() }
        }
    }

    private fun onMain(block: () -> Unit) = InstrumentationRegistry.getInstrumentation().runOnMainSync(block)

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 5000
        while (true) {
            var done = false
            onMain { done = condition() }
            if (done) return
            check(SystemClock.elapsedRealtime() < deadline) { "Player event timed out" }
            SystemClock.sleep(30)
        }
    }
}

internal class FakeBackend : EngineBackend {
    var value = EngineSnapshot()
    var speedValue = 1f
    var pitchValue = 1f
    var loads = 0

    override fun load(
        source: EngineSource,
        hintSec: Double,
        startSec: Double,
        autoplay: Boolean,
    ) {
        loads++
        value = EngineSnapshot(positionSec = startSec, durationSec = 12.0, hasTrack = true, playing = autoplay)
    }

    override fun clear() {
        value = EngineSnapshot()
    }

    override fun play() {
        value = value.copy(playing = true)
    }

    override fun pause() {
        value = value.copy(playing = false)
    }

    override fun seek(seconds: Double) {
        value = value.copy(positionSec = seconds)
    }

    override fun setSpeed(speed: Float) {
        speedValue = speed
    }

    override fun setPitch(pitch: Float) {
        pitchValue = pitch
    }

    override fun positionSec() = value.positionSec

    override fun setDucked(ducked: Boolean) = Unit

    override fun snapshot(): EngineSnapshot =
        value.also {
            value = value.copy(trackEnded = false, loadFailed = false)
        }

    override fun release() = Unit
}
