package io.github.andrianleah.xtratv.core.watch

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/** Polls from Hermes (`polls.<channel>`), with the field paths the original Xtra reads (`PubSubUtils.onPollUpdate`). */
object PollParser {
    fun fromHermes(message: String): Poll? {
        val root = parseObject(message) ?: return null
        val poll = root.obj("data")?.obj("poll", "event") ?: root.obj("poll", "event") ?: return null
        val id = poll.text("poll_id", "id") ?: return null
        val status = status(poll.text("status")) ?: statusOfType(root.text("type")) ?: return null
        val started = poll.time("started_at", "startedAt")
        val duration = poll.long("duration_seconds", "duration")
        return Poll(
            id = id,
            channelId = poll.text("owned_by", "channel_id", "broadcaster_id"),
            title = poll.text("title").orEmpty(),
            choices = choices(poll),
            status = status,
            endsAtMs = poll.time("ends_at", "endsAt") ?: if (started != null && duration != null) started + duration * 1_000 else null,
        )
    }

    /** An array of choices, or an object keyed by choice id. */
    private fun choices(poll: JsonObject): List<PollChoice> = when (val list = poll["choices"]) {
        is JsonArray -> list.mapNotNull { (it as? JsonObject)?.let { choice -> choice.toChoice(choice.text("choice_id", "choiceId", "id")) } }
        is JsonObject -> list.mapNotNull { (key, value) -> (value as? JsonObject)?.toChoice(value.text("choice_id", "choiceId", "id") ?: key) }
        else -> emptyList()
    }

    private fun JsonObject.toChoice(id: String?): PollChoice? {
        id ?: return null
        val votes = this["votes"].asLong() ?: obj("votes")?.long("total") ?: long("total_votes") ?: 0
        return PollChoice(id, text("title").orEmpty(), votes)
    }

    private fun status(text: String?): PollStatus? = when (text?.uppercase()) {
        "ACTIVE" -> PollStatus.Active
        "COMPLETED" -> PollStatus.Completed
        "TERMINATED" -> PollStatus.Terminated
        "ARCHIVED", "MODERATED", "INVALID" -> PollStatus.Archived
        else -> null
    }

    private fun statusOfType(type: String?): PollStatus? = when (type?.uppercase()) {
        "POLL_CREATE", "POLL_UPDATE" -> PollStatus.Active
        "POLL_COMPLETE" -> PollStatus.Completed
        "POLL_TERMINATE" -> PollStatus.Terminated
        "POLL_ARCHIVE", "POLL_MODERATE" -> PollStatus.Archived
        else -> null
    }
}
