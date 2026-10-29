package com.vui.vaporwave.data.prefs

import android.content.Context
import androidx.core.content.edit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray

/** Playback settings restored on launch: speed and pitch, shuffle, repeat and the equalizer. */
class PlaybackPreferences(private val context: Context) {

    // Touching SharedPreferences for the first time reads and parses its XML off disk, so every
    // accessor below is suspending and hops to Dispatchers.IO -- including the writes, whose JSON
    // serialization would otherwise run on whichever thread called them (in practice, the main one).
    private val prefs by lazy {
        context.getSharedPreferences("vaporwave_prefs", Context.MODE_PRIVATE)
    }

    suspend fun loadEqEnabled(): Boolean = withContext(Dispatchers.IO) {
        prefs.getBoolean(KEY_EQ_ENABLED, false)
    }

    // Playback preferences that should survive closing the app. Plain synchronous reads/writes
    // (apply() is async on its own) since they're tiny and the view model reads them while
    // connecting to the playback service.
    fun savePlaybackSpeedPitch(speed: Float, pitch: Float) {
        prefs.edit { putFloat(KEY_PLAYBACK_SPEED, speed).putFloat(KEY_PLAYBACK_PITCH, pitch) }
    }

    fun loadPlaybackSpeedPitch(): Pair<Float, Float> = prefs.getFloat(KEY_PLAYBACK_SPEED, 1f) to prefs.getFloat(KEY_PLAYBACK_PITCH, 1f)

    fun saveShuffleEnabled(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SHUFFLE_ENABLED, enabled) }
    }

    fun loadShuffleEnabled(): Boolean = prefs.getBoolean(KEY_SHUFFLE_ENABLED, false)

    fun saveRepeatMode(mode: Int) {
        prefs.edit { putInt(KEY_REPEAT_MODE, mode) }
    }

    fun loadRepeatMode(): Int = prefs.getInt(KEY_REPEAT_MODE, 0)

    suspend fun saveEqEnabled(enabled: Boolean) = withContext(Dispatchers.IO) {
        prefs.edit { putBoolean(KEY_EQ_ENABLED, enabled) }
    }

    /** Null when nothing has been saved yet -- the caller falls back to a flat (all-zero) curve. */
    suspend fun loadEqBandGains(): List<Float>? = withContext(Dispatchers.IO) {
        val raw = prefs.getString(KEY_EQ_BAND_GAINS, null) ?: return@withContext null
        try {
            val array = JSONArray(raw)
            (0 until array.length()).map { array.getDouble(it).toFloat() }
        } catch (e: Exception) {
            null
        }
    }

    suspend fun saveEqBandGains(gains: List<Float>) = withContext(Dispatchers.IO) {
        val array = JSONArray()
        gains.forEach { array.put(it.toDouble()) }
        prefs.edit { putString(KEY_EQ_BAND_GAINS, array.toString()) }
    }

    private companion object {
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_PLAYBACK_SPEED = "playback_speed"
        private const val KEY_PLAYBACK_PITCH = "playback_pitch"
        private const val KEY_SHUFFLE_ENABLED = "shuffle_enabled"
        private const val KEY_REPEAT_MODE = "repeat_mode"
        private const val KEY_EQ_BAND_GAINS = "eq_band_gains_json"
    }
}
