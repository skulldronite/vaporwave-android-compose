package com.vui.vaporwave.service.engine

import android.Manifest
import android.media.AudioManager
import android.media.audiofx.Equalizer
import android.media.audiofx.Visualizer
import android.os.SystemClock
import android.util.Log
import androidx.test.core.app.ApplicationProvider
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NativeEngineTest {
    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    @Test fun wavPlaysSeeksAndPauses() =
        withEngine { engine ->
            engine.load(TestAudio.source(TestAudio.wav(context.cacheDir)), 12.0, 0.0, true)
            await { engine.snapshot().hasTrack && engine.positionSec() > 0.3 }
            assertTrue(engine.snapshot().audioSessionId > 0)
            engine.seek(5.0)
            await { engine.positionSec() in 5.0..6.0 }
            engine.pause()
            SystemClock.sleep(3500)
            val position = engine.positionSec()
            SystemClock.sleep(300)
            assertEquals(position, engine.positionSec(), 0.1)
            engine.play()
            await { engine.positionSec() > position + 0.2 }
        }

    @Test fun mediaCodecM4aPlays() =
        withEngine { engine ->
            engine.load(TestAudio.source(TestAudio.m4a(context.cacheDir)), 12.0, 0.0, true)
            await { engine.snapshot().hasTrack && engine.positionSec() > 0.3 }
            assertTrue(engine.snapshot().audioSessionId > 0)
            engine.seek(4.0)
            await { engine.positionSec() in 4.0..5.5 }
        }

    @Test fun equalizerChangesOboeAudio() =
        withEngine { engine ->
            val instrumentation = InstrumentationRegistry.getInstrumentation()
            instrumentation.uiAutomation.grantRuntimePermission(context.packageName, Manifest.permission.RECORD_AUDIO)
            val audio = context.getSystemService(AudioManager::class.java)
            val oldVolume = audio.getStreamVolume(AudioManager.STREAM_MUSIC)
            audio.setStreamVolume(AudioManager.STREAM_MUSIC, audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC), 0)
            try {
                engine.load(TestAudio.source(TestAudio.wav(context.cacheDir)), 12.0, 0.0, true)
                var session = 0
                await {
                    session = engine.snapshot().audioSessionId
                    session > 0 && engine.positionSec() > 0.3
                }
                val eq = Equalizer(0, session)
                val visualizer = Visualizer(session)
                try {
                    visualizer.scalingMode = Visualizer.SCALING_MODE_AS_PLAYED
                    visualizer.measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS
                    visualizer.enabled = true
                    eq.enabled = true
                    val band = eq.getBand(1_000_000)
                    eq.setBandLevel(band, eq.bandLevelRange[0])
                    SystemClock.sleep(700)
                    val cut = measure(visualizer)
                    eq.setBandLevel(band, eq.bandLevelRange[1])
                    SystemClock.sleep(700)
                    val boost = measure(visualizer)
                    Log.i("NativeEngineTest", "EQ session=$session cut=$cut mB boost=$boost mB")
                    assertTrue("EQ must change measured RMS: cut=$cut boost=$boost", boost - cut > 600)
                    eq.enabled = false
                    SystemClock.sleep(400)
                    val normal = measure(visualizer)
                    engine.setDucked(true)
                    SystemClock.sleep(400)
                    val ducked = measure(visualizer)
                    assertTrue("Focus duck must lower RMS: normal=$normal ducked=$ducked", normal - ducked > 600)
                    engine.setDucked(false)
                    SystemClock.sleep(400)
                    assertTrue("Focus gain must restore RMS", measure(visualizer) - ducked > 600)
                } finally {
                    visualizer.release()
                    eq.release()
                }
            } finally {
                audio.setStreamVolume(AudioManager.STREAM_MUSIC, oldVolume, 0)
            }
        }

    private fun measure(visualizer: Visualizer): Int {
        val result = Visualizer.MeasurementPeakRms()
        var total = 0
        repeat(5) {
            assertEquals(Visualizer.SUCCESS, visualizer.getMeasurementPeakRms(result))
            total += result.mRms
            SystemClock.sleep(100)
        }
        return total / 5
    }

    private fun withEngine(block: (NativeEngine) -> Unit) {
        val engine = checkNotNull(NativeEngine.create())
        try {
            block(engine)
        } finally {
            engine.release()
        }
    }

    private fun await(condition: () -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 10000
        while (!condition()) {
            check(SystemClock.elapsedRealtime() < deadline) { "Native engine timed out" }
            SystemClock.sleep(20)
        }
    }
}
