package io.github.andrianleah.xtratv.core.watch

/** Where a channel's poll stands. */
enum class PollStatus { Active, Completed, Terminated, Archived }

data class PollChoice(val id: String, val title: String, val votes: Long)

/** A channel's poll, read-only. [endsAtMs]: when voting closes, if Twitch says. */
data class Poll(val id: String, val channelId: String?, val title: String, val choices: List<PollChoice>, val status: PollStatus, val endsAtMs: Long?)
