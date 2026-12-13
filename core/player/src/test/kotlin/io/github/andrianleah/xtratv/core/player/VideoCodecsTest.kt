package io.github.andrianleah.xtratv.core.player

import org.junit.Assert.assertEquals
import org.junit.Test

class VideoCodecsTest {
    @Test
    fun hardwareHevcAddsH265() {
        assertEquals("h265,h264", supportedCodecs(listOf(Decoder("video/hevc", true), Decoder("video/avc", true))))
    }

    /** The emulator's HEVC decoder is software: at 1440p it would stutter, so it does not count. */
    @Test
    fun softwareOnlyDecodersDoNotCount() {
        assertEquals("h264", supportedCodecs(listOf(Decoder("video/hevc", false))))
    }

    @Test
    fun av1ComesFirst() {
        assertEquals("av1,h265,h264", supportedCodecs(listOf(Decoder("video/hevc", true), Decoder("video/av01", true))))
    }
}
