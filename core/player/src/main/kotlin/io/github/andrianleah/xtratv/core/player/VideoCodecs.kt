package io.github.andrianleah.xtratv.core.player

import android.media.MediaCodecInfo
import android.media.MediaCodecList
import android.os.Build

/** A video decoder on this device: its MIME type, and whether it is hardware (software ones stutter above 1080p). */
data class Decoder(val mime: String, val hardware: Boolean)

/**
 * What to tell usher this TV can play, best first: AV1 and HEVC (which carry 1440p and 4K) only when decoded in
 * hardware, H.264 always. The Shield 2019 decodes HEVC, not AV1.
 */
fun supportedCodecs(decoders: List<Decoder>): String {
    val hardware = decoders.filter { it.hardware }.mapTo(HashSet()) { it.mime }
    return buildList {
        if ("video/av01" in hardware) add("av1")
        if ("video/hevc" in hardware) add("h265")
        add("h264")
    }.joinToString(",")
}

/** The video decoders this device has. */
fun deviceDecoders(): List<Decoder> = MediaCodecList(MediaCodecList.REGULAR_CODECS).codecInfos
    .filter { !it.isEncoder }
    .flatMap { info -> info.supportedTypes.map { Decoder(it.lowercase(), isHardware(info)) } }

private fun isHardware(info: MediaCodecInfo): Boolean =
    if (Build.VERSION.SDK_INT >= 29) info.isHardwareAccelerated else !info.name.startsWith("OMX.google.") && !info.name.startsWith("c2.android.")
