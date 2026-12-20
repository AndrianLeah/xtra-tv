package io.github.andrianleah.xtratv.core.chat

/** FrankerFaceZ's `modifier_flags` (thiscallnet's bits): what a modifier emote does to the emote before it. */
object FfzEffects {
    const val HIDDEN = 1
    const val FLIP_X = 1 shl 1
    const val FLIP_Y = 1 shl 2
    const val WIDE = 1 shl 3
    const val CURSED = 1 shl 14

    /** The effects we draw; the others (motion, colours) are ignored. */
    const val DRAWN = FLIP_X or FLIP_Y or WIDE or CURSED
}
