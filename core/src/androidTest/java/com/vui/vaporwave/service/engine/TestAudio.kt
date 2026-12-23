package com.vui.vaporwave.service.engine

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.os.ParcelFileDescriptor
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.sin

internal object TestAudio {
    private const val RATE = 48000
    private const val SECONDS = 12

    fun wav(directory: File): File {
        val pcm = tone()
        val header =
            ByteBuffer.allocate(44).order(ByteOrder.LITTLE_ENDIAN).apply {
                put("RIFF".toByteArray()).putInt(pcm.size + 36).put("WAVEfmt ".toByteArray())
                putInt(16)
                    .putShort(1)
                    .putShort(2)
                    .putInt(RATE)
                    .putInt(RATE * 4)
                putShort(4).putShort(16).put("data".toByteArray()).putInt(pcm.size)
            }
        return File(directory, "native-tone.wav").apply {
            outputStream().use {
                it.write(header.array())
                it.write(pcm)
            }
        }
    }

    fun m4a(directory: File): File {
        val file = File(directory, "native-tone.m4a")
        val codec = MediaCodec.createEncoderByType("audio/mp4a-latm")
        var muxer: MediaMuxer? = null
        var codecStarted = false
        var muxerStarted = false
        try {
            val writer = MediaMuxer(file.path, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            muxer = writer
            val format =
                MediaFormat.createAudioFormat("audio/mp4a-latm", RATE, 2).apply {
                    setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                    setInteger(MediaFormat.KEY_BIT_RATE, 128000)
                }
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()
            codecStarted = true
            encode(codec, writer) { muxerStarted = true }
            return file
        } finally {
            try {
                releaseCodec(codec, codecStarted)
            } finally {
                muxer?.let { releaseMuxer(it, muxerStarted) }
            }
        }
    }

    private fun encode(
        codec: MediaCodec,
        writer: MediaMuxer,
        onMuxerStarted: () -> Unit,
    ) {
        val pcm = tone()
        var offset = 0
        var sentEnd = false
        var track = -1
        val info = MediaCodec.BufferInfo()
        val deadline = System.nanoTime() + 30_000_000_000L
        while (System.nanoTime() < deadline) {
            if (!sentEnd) {
                val input = codec.dequeueInputBuffer(10000)
                if (input >= 0) {
                    val buffer = checkNotNull(codec.getInputBuffer(input))
                    buffer.clear()
                    val count = minOf(buffer.remaining(), pcm.size - offset)
                    buffer.put(pcm, offset, count)
                    sentEnd = offset + count == pcm.size
                    codec.queueInputBuffer(
                        input,
                        0,
                        count,
                        offset.toLong() * 1_000_000 / (RATE * 4),
                        if (sentEnd) MediaCodec.BUFFER_FLAG_END_OF_STREAM else 0,
                    )
                    offset += count
                }
            }
            when (val output = codec.dequeueOutputBuffer(info, 10000)) {
                MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    track = writer.addTrack(codec.outputFormat)
                    writer.start()
                    onMuxerStarted()
                }

                in 0..Int.MAX_VALUE -> {
                    if (info.size > 0 && info.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG == 0) {
                        writer.writeSampleData(track, checkNotNull(codec.getOutputBuffer(output)), info)
                    }
                    codec.releaseOutputBuffer(output, false)
                    if (info.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM != 0) return
                }
            }
        }
        error("AAC encoder timed out")
    }

    private fun releaseCodec(
        codec: MediaCodec,
        started: Boolean,
    ) {
        try {
            if (started) codec.stop()
        } finally {
            codec.release()
        }
    }

    private fun releaseMuxer(
        muxer: MediaMuxer,
        started: Boolean,
    ) {
        try {
            if (started) muxer.stop()
        } finally {
            muxer.release()
        }
    }

    fun source(file: File) =
        EngineSource(
            fd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).detachFd(),
            length = file.length(),
            mime = if (file.extension == "wav") "audio/wav" else "audio/mp4",
            name = file.name,
        )

    private fun tone(): ByteArray {
        val buffer = ByteBuffer.allocate(RATE * SECONDS * 4).order(ByteOrder.LITTLE_ENDIAN)
        repeat(RATE * SECONDS) { frame ->
            val sample = (sin(2 * Math.PI * 1000 * frame / RATE) * 1600).toInt().toShort()
            buffer.putShort(sample).putShort(sample)
        }
        return buffer.array()
    }
}
