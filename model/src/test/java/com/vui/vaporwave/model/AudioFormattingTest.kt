package com.vui.vaporwave.model

import org.junit.Assert.assertEquals
import org.junit.Test

class AudioFormattingTest {
    @Test
    fun theBadgeComesFromTheMimeTypeFirst() {
        assertEquals("FLAC", formatBadgeFor("audio/flac", null))
        assertEquals("MP3", formatBadgeFor("audio/mpeg", "content://media/external/audio/media/1"))
        assertEquals("M4A", formatBadgeFor("audio/mp4", null))
        assertEquals("WAV", formatBadgeFor("audio/vnd.wave", null))
    }

    @Test
    fun mpeg4AudioIsAacNotMp3() {
        assertEquals("AAC", formatBadgeFor("audio/mpeg4-generic", null))
    }

    @Test
    fun theExtensionIsUsedWhenTheMimeTypeSaysNothing() {
        assertEquals("OPUS", formatBadgeFor(null, "content://documents/primary%3AMusic%2Fsong.OPUS"))
        assertEquals("FLAC", formatBadgeFor("audio/*", "file:///music/a.flac"))
    }

    @Test
    fun anythingElseIsJustAudio() {
        assertEquals("AUDIO", formatBadgeFor(null, null))
        assertEquals("AUDIO", formatBadgeFor("audio/x-ms-wma", "content://media/external/audio/media/2"))
    }

    @Test
    fun sampleRatesDropTrailingZerosAndKeepTheirDecimals() {
        assertEquals("48 kHz", formatSampleRate(48000))
        assertEquals("44.1 kHz", formatSampleRate(44100))
        assertEquals("22.05 kHz", formatSampleRate(22050))
        assertEquals("11.025 kHz", formatSampleRate(11025))
        assertEquals("96 kHz", formatSampleRate(96000))
    }

    @Test
    fun durationsShowHoursOnlyWhenThereAreSome() {
        assertEquals("01:15", formatDuration(75_000L))
        assertEquals("1:01:05", formatDuration(3_665_000L))
        assertEquals("00:00", formatDuration(0L))
    }

    @Test
    fun aNegativeDurationReadsAsZero() {
        assertEquals("00:00", formatDuration(-5_000))
    }

    @Test
    fun aRecognizedMimeTypeTakesPriorityOverAConflictingExtension() {
        assertEquals("MP3", formatBadgeFor("audio/mpeg", "file:///music/song.flac"))
        assertEquals("M4A", formatBadgeFor("audio/mp4", "file:///music/song.mp3"))
    }

    @Test
    fun uriQueryAndFragmentDoNotHideTheExtension() {
        assertEquals("FLAC", formatBadgeFor(null, "content://files/song.flac?download=1#audio"))
    }
}
