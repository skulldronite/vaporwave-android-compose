package com.vui.vaporwave.service.engine

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Handler
import android.os.PowerManager
import android.os.SystemClock
import androidx.core.content.ContextCompat

// The lock expires on its own if playback stops being polled, and is renewed well before that while it is.
private const val WAKE_TIMEOUT_MS = 10 * 60 * 1000L
private const val WAKE_RENEW_MS = WAKE_TIMEOUT_MS / 2

internal interface PlaybackFocus {
    fun request(): Boolean

    fun abandon()

    fun setPlaying(playing: Boolean)

    fun release()
}

/** Duck requests lower the output; transient losses pause until focus returns. */
internal class FocusController(
    private val context: Context,
    handler: Handler,
    private val onSuppressed: (Boolean) -> Unit,
    private val onPause: () -> Unit,
    private val onDucked: (Boolean) -> Unit,
) : PlaybackFocus {
    private val audio = context.getSystemService(AudioManager::class.java)
    private var held = false
    private var released = false
    private var wakeAcquiredAtMs = 0L
    private val wake =
        context
            .getSystemService(PowerManager::class.java)
            .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "Vaporwave:Playback")
            .apply { setReferenceCounted(false) }
    private val request =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC)
                    .build(),
            )
            // The native stream handles ducking without changing system music volume.
            .setWillPauseWhenDucked(false)
            .setOnAudioFocusChangeListener({ change ->
                if (released) return@setOnAudioFocusChangeListener
                when (change) {
                    AudioManager.AUDIOFOCUS_GAIN -> {
                        held = true
                        onDucked(false)
                        onSuppressed(false)
                    }

                    AudioManager.AUDIOFOCUS_LOSS -> {
                        held = false
                        onDucked(false)
                        onPause()
                    }

                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT -> {
                        held = false
                        onDucked(false)
                        onSuppressed(true)
                    }

                    AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                        onDucked(true)
                    }
                }
            }, handler)
            .build()
    private val noisy =
        object : BroadcastReceiver() {
            override fun onReceive(
                context: Context,
                intent: Intent,
            ) {
                if (intent.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY) onPause()
            }
        }

    init {
        ContextCompat.registerReceiver(
            context,
            noisy,
            IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
            ContextCompat.RECEIVER_EXPORTED,
        )
    }

    override fun request(): Boolean {
        if (released) return false
        if (!held) held = audio.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
        return held
    }

    override fun abandon() {
        audio.abandonAudioFocusRequest(request)
        held = false
        onDucked(false)
        setPlaying(false)
    }

    // Called on every engine poll, so a session of any length keeps renewing the lock. Pause, focus loss, end,
    // failure and release drop it.
    override fun setPlaying(playing: Boolean) {
        if (playing) {
            keepAwake()
        } else if (wake.isHeld) {
            wake.release()
        }
    }

    private fun keepAwake() {
        val now = SystemClock.elapsedRealtime()
        if (wake.isHeld && now - wakeAcquiredAtMs < WAKE_RENEW_MS) return
        wake.acquire(WAKE_TIMEOUT_MS)
        wakeAcquiredAtMs = now
    }

    override fun release() {
        released = true
        abandon()
        context.unregisterReceiver(noisy)
    }
}
