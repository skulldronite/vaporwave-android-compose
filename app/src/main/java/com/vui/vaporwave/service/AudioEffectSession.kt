package com.vui.vaporwave.service

import android.content.Context
import android.content.Intent
import android.media.audiofx.AudioEffect
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi

/**
 * Tells the system (and any app listening for it -- Dolby/Dirac/Samsung sound panels, Wavelet,
 * Poweramp EQ, MusicFX) that this player has an audio session they may attach effects to. The
 * framework doesn't send this on a player's behalf: every media app has to broadcast it itself,
 * which is what lets those DSPs process this app's audio the way they do for other players.
 */
@OptIn(UnstableApi::class)
internal class AudioEffectSession(
    private val context: Context,
) {
    // The session id last announced via ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION, so it can be
    // matched with a CLOSE broadcast when the session goes away or changes.
    private var announcedSessionId = C.AUDIO_SESSION_ID_UNSET

    fun open(audioSessionId: Int) {
        if (audioSessionId <= 0 || audioSessionId == announcedSessionId) return
        close()
        announcedSessionId = audioSessionId
        send(AudioEffect.ACTION_OPEN_AUDIO_EFFECT_CONTROL_SESSION, audioSessionId)
    }

    fun close() {
        val sessionId = announcedSessionId
        if (sessionId == C.AUDIO_SESSION_ID_UNSET) return
        announcedSessionId = C.AUDIO_SESSION_ID_UNSET
        send(AudioEffect.ACTION_CLOSE_AUDIO_EFFECT_CONTROL_SESSION, sessionId)
    }

    private fun send(
        action: String,
        audioSessionId: Int,
    ) {
        context.sendBroadcast(
            Intent(action)
                .putExtra(AudioEffect.EXTRA_AUDIO_SESSION, audioSessionId)
                .putExtra(AudioEffect.EXTRA_PACKAGE_NAME, context.packageName)
                .putExtra(AudioEffect.EXTRA_CONTENT_TYPE, AudioEffect.CONTENT_TYPE_MUSIC),
        )
    }
}
