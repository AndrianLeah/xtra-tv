package io.github.andrianleah.xtratv.core.watch

/** What the player listens to on Hermes. [Points] is the person's own topic: it needs their sign-in. */
enum class HermesTopic { Polls, Predictions, Points, Raid }

/** What Hermes tells the player. */
sealed interface HermesEvent {
    /** A channel points bonus is waiting to be claimed. */
    data class ClaimAvailable(val claimId: String, val channelId: String?, val userId: String?) : HermesEvent

    /** Points earned (watching, a claimed bonus, a streak). */
    data class PointsEarned(val points: Int, val channelId: String?) : HermesEvent

    data class PollUpdate(val poll: Poll) : HermesEvent

    data class PredictionUpdate(val prediction: Prediction) : HermesEvent

    /** The channel is raiding [raid]'s target: its countdown started or changed. */
    data class RaidUpdate(val raid: Raid) : HermesEvent

    /** The raid goes now: follow it. */
    data class RaidGo(val raid: Raid) : HermesEvent

    /** The raid [raidId] was called off. */
    data class RaidCancel(val raidId: String) : HermesEvent

    /** The socket was opened again: anything said meanwhile was missed. */
    data object Reconnected : HermesEvent
}
