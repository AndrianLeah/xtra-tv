package io.github.andrianleah.xtratv.core.player

import kotlin.math.roundToInt

/** A video rendition the viewer can pick. */
data class Quality(val height: Int, val frameRate: Float)

/**
 * "1080p60", "720p30", "480p": the frame rate shows when it is 50 or more, or when another of [among] shares the height.
 * [quality] need not be one of [among]: a chosen one stays chosen while a new source has no tracks yet, or has not got it.
 */
fun qualityLabel(quality: Quality, among: List<Quality>): String {
    val shared = among.any { it.height == quality.height && it != quality }
    return "${quality.height}p" + if (quality.frameRate >= 50f || shared) quality.frameRate.roundToInt().toString() else ""
}
