package io.github.andrianleah.xtratv.core.player

import kotlin.math.roundToInt

/** A video rendition the viewer can pick. */
data class Quality(val height: Int, val frameRate: Float)

/** "1080p60", "720p30", "480p": the frame rate shows when it is 50 or more, or when another quality shares the height. */
fun qualityLabels(qualities: List<Quality>): List<String> = qualities.map { q ->
    val shared = qualities.count { it.height == q.height } > 1
    "${q.height}p" + if (q.frameRate >= 50f || shared) q.frameRate.roundToInt().toString() else ""
}
