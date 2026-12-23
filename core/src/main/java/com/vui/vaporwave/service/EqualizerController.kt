package com.vui.vaporwave.service

import android.media.audiofx.Equalizer
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import com.vui.vaporwave.mediaAccess
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val EFFECT_REBUILD_DELAY_MS = 250L

/**
 * The platform Equalizer lives in the playback service (not in MusicViewModel) because it must
 * attach to the native output's audioSessionId, which lives in the playback service.
 * MediaController on the ViewModel side never sees a session id at all. UI requests
 * reach this through the COMMAND_EQ_APPLY custom session command.
 */
@OptIn(UnstableApi::class)
internal class EqualizerController(
    private val scope: CoroutineScope,
) {
    private var equalizer: Equalizer? = null
    private var desiredEnabled = false
    private var desiredGains: FloatArray? = null

    // The session id the currently-attached `equalizer` (if any) was built against, so a repeat
    // notification for the same id (or a burst of rapid pitch/speed changes that doesn't actually
    // change it) can skip rebuilding entirely. AudioEffect.release() only queues async teardown in
    // the mediaserver process rather than blocking on it -- rebuilding on every notification faster
    // than AudioFlinger can actually tear down the previous native effect instance can exceed the
    // device's per-mixer-thread effect cap and silently wedge the whole audio output.
    private var sessionId = C.AUDIO_SESSION_ID_UNSET
    private var rebuildJob: Job? = null

    /** A new desired state from the UI: attaches, detaches or reconfigures the effect to match. */
    fun request(
        enabled: Boolean,
        gains: FloatArray?,
    ) {
        desiredEnabled = enabled
        desiredGains = gains
        applyDesiredState()
    }

    // Coalesces session-id changes during output reconnection into one effects rebuild.
    fun scheduleRebuild(audioSessionId: Int) {
        rebuildJob?.cancel()
        rebuildJob =
            scope.launch {
                delay(EFFECT_REBUILD_DELAY_MS)
                attachTo(audioSessionId)
            }
    }

    /**
     * Attaches to [audioSessionId] now. Any rebuild still waiting from [scheduleRebuild] is dropped:
     * it may name a session that no longer exists (the player was just rebuilt).
     */
    fun recreate(audioSessionId: Int) {
        rebuildJob?.cancel()
        attachTo(audioSessionId)
    }

    private fun attachTo(audioSessionId: Int) {
        // Same session this equalizer is already attached to -- most "changed" notifications
        // settle back on the id they started from, so without this an idle player sitting on an
        // unchanged session would still pay a release+recreate for every notification.
        if (audioSessionId == sessionId && equalizer != null) {
            return
        }
        sessionId = audioSessionId
        equalizer?.release()
        equalizer = null
        // Not attached at all until the user actually turns EQ on (see applyDesiredState) --
        // attaching *any* effect, even one that's immediately set disabled, forces this session
        // off its offloaded/direct output path onto the regular mixer (observed on Vivo as
        // AudioTrack flags 0x8 -- direct/offload -- getting torn down and recreated every time an
        // effect attaches), which is what was producing both the "global output mix" warning
        // (offloaded sessions can't host a per-track effect at all, so the platform silently
        // attaches it globally instead) and an audible position hiccup each time it happened.
        // Most installs never touch EQ, so there's no reason to pay that cost on every session
        // change just to attach an effect that does nothing.
        if (!desiredEnabled || audioSessionId <= 0) {
            return
        }
        attach(audioSessionId)
        applyDesiredState()
    }

    fun release() {
        rebuildJob?.cancel()
        equalizer?.release()
        equalizer = null
    }

    private fun attach(audioSessionId: Int) {
        equalizer =
            mediaAccess("Attach session equalizer") {
                // Priority 0 (lowest): defers to any other effect -- including the device's own OEM
                // sound enhancements -- already attached to this session rather than fighting them
                // for control, which is the class of conflict the in-app warning dialog calls out.
                Equalizer(0, audioSessionId)
            }.getOrNull()
    }

    private fun applyDesiredState() {
        // EQ just turned on and nothing is attached for the current session yet (recreate skips
        // attaching while EQ is off -- see its comment) -- attach now, against whatever session is
        // currently active, rather than waiting for the next session-id notification that might
        // not come for a long time.
        if (desiredEnabled && equalizer == null && sessionId > 0) {
            attach(sessionId)
        } else if (!desiredEnabled && equalizer != null) {
            // EQ just turned off -- release it outright (not just disable it) so this session can
            // drop back onto its offloaded/direct output path instead of staying pinned off it
            // for the rest of playback.
            equalizer?.release()
            equalizer = null
        }
        val eq = equalizer ?: return
        mediaAccess("Apply session equalizer settings") {
            eq.enabled = desiredEnabled
            val gains = desiredGains ?: return
            val range = eq.bandLevelRange
            // Gains arrive from the UI in dB; the platform Equalizer works in millibels.
            equalizerLevels(gains, eq.numberOfBands.toInt(), range[0].toInt(), range[1].toInt())
                .forEachIndexed { band, level -> eq.setBandLevel(band.toShort(), level.toShort()) }
        }
    }
}
