package io.github.andrianleah.xtratv.core.player

/** What the viewer is watching, as far as ads are concerned. */
sealed interface AdState {
    /** The normal stream, no ad. */
    data object Clean : AdState

    /** Every source still shows an ad: the player waits rather than show it. */
    data object Waiting : AdState

    /** An ad is being skipped by playing the same stream from another Twitch player type. */
    data class AlternateSource(val playerType: String, val height: Int?, val frameRate: Float? = null) : AdState
}
