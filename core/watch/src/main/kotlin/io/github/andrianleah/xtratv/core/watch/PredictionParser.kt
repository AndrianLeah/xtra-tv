package io.github.andrianleah.xtratv.core.watch

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

/**
 * Predictions from Hermes (`predictions-channel-v1.<channel>`, snake_case) and from ChannelPointsPredictionContext
 * (camelCase), with the field paths the original Xtra reads (`PubSubUtils.onPredictionUpdate`, `GqlPredictionParser`).
 */
object PredictionParser {
    fun fromHermes(message: String): Prediction? {
        val root = parseObject(message) ?: return null
        val data = root.obj("data")
        val event = data?.obj("event", "prediction") ?: root.obj("event", "prediction") ?: return null
        val fallback = if (root.text("type").equals("event-created", ignoreCase = true)) PredictionStatus.Active else null
        return event.toPrediction(fallback)
    }

    fun fromGql(event: String): Prediction? = parseObject(event)?.toPrediction(fallback = null)

    private fun JsonObject.toPrediction(fallback: PredictionStatus?): Prediction? {
        val id = text("id") ?: return null
        val status = status(text("status")) ?: fallback ?: return null
        val created = time("created_at", "createdAt", "started_at", "startedAt")
        val window = long("prediction_window_seconds", "predictionWindowSeconds")
        val outcomes = (this["outcomes"] as? JsonArray).orEmpty().mapNotNull { (it as? JsonObject)?.toOutcome() }
        return Prediction(
            id = id,
            channelId = text("channel_id", "channelId") ?: obj("channel")?.text("id"),
            title = text("title").orEmpty(),
            outcomes = outcomes,
            status = status,
            locksAtMs = time("locks_at", "locksAt") ?: if (created != null && window != null) created + window * 1_000 else null,
            winningOutcomeId = text("winning_outcome_id") ?: obj("winningOutcome")?.text("id"),
        )
    }

    private fun JsonObject.toOutcome(): PredictionOutcome? {
        val id = text("id") ?: return null
        return PredictionOutcome(
            id = id,
            title = text("title").orEmpty(),
            points = long("total_points", "totalPoints", "channel_points") ?: 0,
            users = (long("total_users", "totalUsers", "users") ?: 0).toInt(),
            color = text("color"),
        )
    }

    private fun status(text: String?): PredictionStatus? = when (text?.uppercase()) {
        "ACTIVE" -> PredictionStatus.Active
        "LOCKED", "RESOLVE_PENDING" -> PredictionStatus.Locked
        "RESOLVED" -> PredictionStatus.Resolved
        "CANCELED", "CANCELLED", "CANCEL_PENDING" -> PredictionStatus.Canceled
        else -> null
    }
}
