package io.github.andrianleah.xtratv.feature.player

/** Where a live playback's picture is: at live, or behind it on the broadcast's recording (Plan 7). */
sealed interface LivePosition {
    data object Live : LivePosition
    data class Behind(val reason: BehindReason) : LivePosition
}

/** Why the picture is behind live. */
enum class BehindReason { AdBreak, Rewind, Pause }
