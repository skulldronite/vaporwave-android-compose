package com.vui.vaporwave.data.lyrics

import java.nio.ByteBuffer
import java.nio.channels.FileChannel

/**
 * Random access to an audio file's bytes, so a tag reader can jump to the part of the file it
 * needs instead of loading a long prefix (most of an MP3, say) just to look at its header.
 */
internal interface LyricsSource {
    val size: Long

    /** Up to [length] bytes starting at [position], or null if nothing can be read there. */
    fun read(
        position: Long,
        length: Int,
    ): ByteArray?
}

internal class ByteArraySource(
    private val bytes: ByteArray,
) : LyricsSource {
    override val size: Long get() = bytes.size.toLong()

    override fun read(
        position: Long,
        length: Int,
    ): ByteArray? {
        if (position < 0 || position >= bytes.size || length < 0) return null
        val end = minOf(bytes.size.toLong(), position + length).toInt()
        return bytes.copyOfRange(position.toInt(), end)
    }
}

internal class ChannelSource(
    private val channel: FileChannel,
) : LyricsSource {
    override val size: Long = channel.size()

    override fun read(
        position: Long,
        length: Int,
    ): ByteArray? {
        if (position < 0 || position >= size || length < 0) return null
        val buffer = ByteBuffer.allocate(minOf(length.toLong(), size - position).toInt())
        var offset = position
        while (buffer.hasRemaining()) {
            val read = channel.read(buffer, offset)
            if (read <= 0) break
            offset += read
        }
        return buffer.array().copyOf(buffer.position())
    }
}
