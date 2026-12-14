package io.github.andrianleah.xtratv.core.watch

/** Where a channel's prediction stands: open to bets, locked, decided, or called off. */
enum class PredictionStatus { Active, Locked, Resolved, Canceled }

/** One side of a prediction: the channel points bet on it and by how many people. [color] is Twitch's name, as `BLUE`. */
data class PredictionOutcome(val id: String, val title: String, val points: Long, val users: Int, val color: String?)

/** A channel's prediction, read-only. [channelId] is null when it came from the snapshot asked for by channel name. */
data class Prediction(
    val id: String,
    val channelId: String?,
    val title: String,
    val outcomes: List<PredictionOutcome>,
    val status: PredictionStatus,
    val locksAtMs: Long?,
    val winningOutcomeId: String?,
)
