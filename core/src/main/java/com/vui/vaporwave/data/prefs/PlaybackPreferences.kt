package com.vui.vaporwave.data.prefs

import android.content.Context
import androidx.core.content.edit
import androidx.media3.common.Player
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException

/** The playback settings restored when the player connects. Every value is already checked to be usable. */
data class PlaybackSettings(
    val speed: Float,
    val pitch: Float,
    val shuffle: Boolean,
    val repeatMode: Int,
)

/** Playback settings restored on launch: speed and pitch, shuffle, repeat and the equalizer. */
class PlaybackPreferences(
    private val context: Context,
) {
    // Touching SharedPreferences for the first time reads and parses its XML off disk, so every
    // accessor below is suspending and hops to Dispatchers.IO -- including the writes, whose JSON
    // serialization would otherwise run on whichever thread called them (in practice, the main one).
    private val prefs by lazy {
        context.getSharedPreferences("vaporwave_prefs", Context.MODE_PRIVATE)
    }

    /** Speed, pitch, shuffle and repeat as last saved; a stored value that makes no sense falls back to the default. */
    suspend fun loadSettings(): PlaybackSettings =
        withContext(Dispatchers.IO) {
            PlaybackSettings(
                speed = positiveOrOne(prefs.getFloat(KEY_PLAYBACK_SPEED, 1f)),
                pitch = positiveOrOne(prefs.getFloat(KEY_PLAYBACK_PITCH, 1f)),
                shuffle = prefs.getBoolean(KEY_SHUFFLE_ENABLED, false),
                repeatMode =
                    prefs.getInt(KEY_REPEAT_MODE, Player.REPEAT_MODE_OFF).takeIf { it in REPEAT_MODES }
                        ?: Player.REPEAT_MODE_OFF,
            )
        }

    suspend fun saveSpeedPitch(
        speed: Float,
        pitch: Float,
    ) = withContext(Dispatchers.IO) {
        prefs.edit { putFloat(KEY_PLAYBACK_SPEED, speed).putFloat(KEY_PLAYBACK_PITCH, pitch) }
    }

    suspend fun saveShuffleEnabled(enabled: Boolean) =
        withContext(Dispatchers.IO) {
            prefs.edit { putBoolean(KEY_SHUFFLE_ENABLED, enabled) }
        }

    suspend fun saveRepeatMode(mode: Int) =
        withContext(Dispatchers.IO) {
            prefs.edit { putInt(KEY_REPEAT_MODE, mode) }
        }

    suspend fun loadEqEnabled(): Boolean =
        withContext(Dispatchers.IO) {
            prefs.getBoolean(KEY_EQ_ENABLED, false)
        }

    /** Null when nothing has been saved yet -- the caller falls back to a flat (all-zero) curve. */
    suspend fun loadEqBandGains(): List<Float>? =
        withContext(Dispatchers.IO) {
            val raw = prefs.getString(KEY_EQ_BAND_GAINS, null) ?: return@withContext null
            try {
                val array = JSONArray(raw)
                (0 until array.length()).map { array.getDouble(it).toFloat().takeIf(Float::isFinite) ?: 0f }
            } catch (_: JSONException) {
                null
            }
        }

    /** Saves the on/off flag and the band gains in one edit, so a stop part-way cannot leave one without the other. */
    suspend fun saveEq(
        enabled: Boolean,
        gains: List<Float>,
    ) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        // JSON cannot hold NaN or infinity (put would throw); a gain like that is stored as flat.
        gains.forEach { array.put(it.toDouble().takeIf(Double::isFinite) ?: 0.0) }
        prefs.edit {
            putBoolean(KEY_EQ_ENABLED, enabled)
            putString(KEY_EQ_BAND_GAINS, array.toString())
        }
    }

    private fun positiveOrOne(value: Float): Float = value.takeIf { it.isFinite() && it > 0f } ?: 1f

    private companion object {
        const val KEY_EQ_ENABLED = "eq_enabled"
        const val KEY_PLAYBACK_SPEED = "playback_speed"
        const val KEY_PLAYBACK_PITCH = "playback_pitch"
        const val KEY_SHUFFLE_ENABLED = "shuffle_enabled"
        const val KEY_REPEAT_MODE = "repeat_mode"
        const val KEY_EQ_BAND_GAINS = "eq_band_gains_json"
        val REPEAT_MODES = setOf(Player.REPEAT_MODE_OFF, Player.REPEAT_MODE_ONE, Player.REPEAT_MODE_ALL)
    }
}
