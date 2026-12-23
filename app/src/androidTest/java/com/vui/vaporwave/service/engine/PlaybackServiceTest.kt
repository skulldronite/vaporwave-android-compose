package com.vui.vaporwave.service.engine

import android.Manifest
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import androidx.media3.session.SessionToken
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.util.concurrent.ListenableFuture
import com.vui.vaporwave.MainActivity
import com.vui.vaporwave.service.PlaybackCommands
import com.vui.vaporwave.service.ResumeStore
import com.vui.vaporwave.service.VaporwavePlaybackService
import com.vui.vaporwave.ui.app.audioPermissionFor
import com.vui.vaporwave.ui.app.needsNotificationPermission
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

/** Exercises the real native service through the same controller API used by the UI and notification. */
@androidx.annotation.OptIn(UnstableApi::class)
class PlaybackServiceTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val createdUris = mutableListOf<Uri>()

    @After
    fun removeCreatedMedia() {
        for (uri in createdUris) context.contentResolver.delete(uri, null, null)
        createdUris.clear()
    }

    @Test fun playbackQueueEffectsNotificationAndResume() {
        val automation = InstrumentationRegistry.getInstrumentation().uiAutomation
        val permissions =
            buildList {
                add(audioPermissionFor(Build.VERSION.SDK_INT))
                if (needsNotificationPermission(Build.VERSION.SDK_INT)) add(Manifest.permission.POST_NOTIFICATIONS)
            }
        permissions.forEach {
            automation.grantRuntimePermission(context.packageName, it)
        }
        val items = createTracks(context, createdUris)
        var activity = ActivityScenario.launch(MainActivity::class.java)
        var controller: MediaController? = null
        try {
            val connected = connect()
            controller = connected
            verifyTransport(connected, items)
            verifyQueueEffectsAndNotification(connected, items)
            onMain { connected.pause() }
            await { !connected.isPlaying }
            SystemClock.sleep(1400)
            val saved = checkNotNull(ResumeStore(context).load())
            assertTrue(saved.items.isNotEmpty())
            assertTrue(saved.positionMs > 0)
            onMain { connected.release() }
            controller = null
            activity.close()
            context.stopService(Intent(context, VaporwavePlaybackService::class.java))
            awaitServiceStopped()
            val resumed = connect()
            controller = resumed
            // A headset-style media key must resume with no activity in the foreground.
            val _ = shell("input keyevent 126")
            await { resumed.mediaItemCount > 0 && resumed.isPlaying }
            onMain {
                assertEquals(saved.items[saved.index].mediaId, resumed.currentMediaItem?.mediaId)
                assertTrue(resumed.currentPosition >= saved.positionMs - 250)
                resumed.pause()
            }
        } finally {
            controller?.let { onMain { it.release() } }
            activity.close()
            context.stopService(Intent(context, VaporwavePlaybackService::class.java))
        }
    }

    private fun verifyTransport(
        connected: MediaController,
        items: List<MediaItem>,
    ) {
        onMain {
            connected.setMediaItems(items, 0, 0)
            connected.prepare()
            connected.play()
        }
        await { connected.isPlaying && connected.currentPosition > 300 }
        checkTransientFocus(connected)
        onMain { connected.seekTo(2500) }
        await { connected.currentPosition >= 2500 }
        onMain { connected.seekToNextMediaItem() }
        await { connected.currentMediaItem?.mediaId == items[1].mediaId && connected.isPlaying }
        onMain {
            connected.seekToPreviousMediaItem()
            connected.shuffleModeEnabled = true
            connected.repeatMode = Player.REPEAT_MODE_ALL
            connected.playbackParameters = PlaybackParameters(0.85f, 0.85f)
        }
        await { connected.currentMediaItem?.mediaId == items[0].mediaId && connected.isPlaying }
        onMain {
            assertTrue(connected.shuffleModeEnabled)
            assertEquals(Player.REPEAT_MODE_ALL, connected.repeatMode)
            assertEquals(0.85f, connected.playbackParameters.pitch)
        }
    }

    private fun verifyQueueEffectsAndNotification(
        connected: MediaController,
        items: List<MediaItem>,
    ) {
        send(
            connected,
            PlaybackCommands.COMMAND_QUEUE_ADD,
            Bundle().apply {
                putString(PlaybackCommands.EXTRA_QUEUE_MEDIA_ID, items[0].mediaId)
                putString(PlaybackCommands.EXTRA_QUEUE_URI, items[0].localConfiguration?.uri.toString())
                putString(PlaybackCommands.EXTRA_QUEUE_TITLE, "Queued tone")
            },
        )
        await { connected.mediaItemCount == 4 }
        send(
            connected,
            PlaybackCommands.COMMAND_QUEUE_MOVE,
            Bundle().apply {
                putInt(PlaybackCommands.EXTRA_QUEUE_FROM, 1)
                putInt(PlaybackCommands.EXTRA_QUEUE_TO, 2)
            },
        )
        send(
            connected,
            PlaybackCommands.COMMAND_EQ_APPLY,
            Bundle().apply {
                putBoolean(PlaybackCommands.EXTRA_EQ_ENABLED, true)
                putFloatArray(PlaybackCommands.EXTRA_EQ_GAINS, floatArrayOf(0f, 3f, -3f, 3f, 0f))
            },
        )
        onMain { connected.removeMediaItem(connected.mediaItemCount - 1) }
        await { connected.mediaItemCount == 3 && connected.isPlaying }
        val notifications = context.getSystemService(NotificationManager::class.java)
        await { notifications.activeNotifications.any { it.notification.actions?.isNotEmpty() == true } }
        notificationAction("Pause")
        await { !connected.playWhenReady }
        notificationAction("Play")
        await { connected.isPlaying }
        // A media-key pause/play exercises the system's active MediaSession routing.
        val _ = shell("input keyevent 127")
        await { !connected.playWhenReady }
        val _ = shell("input keyevent 126")
        await { connected.isPlaying }
    }

    private fun connect(): MediaController {
        lateinit var future: ListenableFuture<MediaController>
        onMain {
            future =
                MediaController
                    .Builder(
                        context,
                        SessionToken(context, ComponentName(context, VaporwavePlaybackService::class.java)),
                    ).buildAsync()
        }
        return future.get(20, TimeUnit.SECONDS)
    }

    private fun checkTransientFocus(controller: MediaController) {
        val transientLoss = Player.PLAYBACK_SUPPRESSION_REASON_TRANSIENT_AUDIO_FOCUS_LOSS
        val audio = context.getSystemService(AudioManager::class.java)
        val request =
            AudioFocusRequest
                .Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
                .setAudioAttributes(
                    AudioAttributes
                        .Builder()
                        .setUsage(AudioAttributes.USAGE_MEDIA)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build(),
                ).setOnAudioFocusChangeListener { }
                .build()
        assertEquals(AudioManager.AUDIOFOCUS_REQUEST_GRANTED, audio.requestAudioFocus(request))
        try {
            await {
                controller.playWhenReady && !controller.isPlaying &&
                    controller.playbackSuppressionReason == transientLoss
            }
        } finally {
            audio.abandonAudioFocusRequest(request)
        }
        await { controller.isPlaying }
    }

    private fun notificationAction(title: String) {
        val notifications = context.getSystemService(NotificationManager::class.java)
        var action: android.app.Notification.Action? = null
        await {
            action =
                notifications.activeNotifications
                    .asSequence()
                    .flatMap {
                        it.notification.actions
                            .orEmpty()
                            .asSequence()
                    }.firstOrNull { it.title.toString().equals(title, ignoreCase = true) }
            action != null
        }
        checkNotNull(action).actionIntent.send()
    }

    private fun awaitServiceStopped() {
        val component = ComponentName(context, VaporwavePlaybackService::class.java).flattenToShortString()
        poll { "ServiceRecord{" !in shell("dumpsys activity services $component") }
    }

    private fun send(
        controller: MediaController,
        action: String,
        args: Bundle,
    ) {
        lateinit var future: ListenableFuture<SessionResult>
        onMain { future = controller.sendCustomCommand(SessionCommand(action, Bundle.EMPTY), args) }
        assertEquals(SessionResult.RESULT_SUCCESS, future.get(10, TimeUnit.SECONDS).resultCode)
    }
}
