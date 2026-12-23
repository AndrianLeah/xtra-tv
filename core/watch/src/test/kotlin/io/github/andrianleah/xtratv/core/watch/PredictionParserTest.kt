package io.github.andrianleah.xtratv.core.watch

import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Instant

/** Messages in the shapes Twitch sends on `predictions-channel-v1.<channel>` and in ChannelPointsPredictionContext. */
class PredictionParserTest {
    private val created = Instant.parse("2026-12-14T18:00:00Z").toEpochMilli()

    private fun hermes(type: String, status: String, lockedAt: String? = null, winner: String? = null) = """
        {"type":"$type","data":{"timestamp":"2026-12-14T18:00:01.5Z","event":{"id":"pred-1","channel_id":"233741947",
        "created_at":"2026-12-14T18:00:00Z","ended_at":null,"locked_at":${lockedAt?.let { "\"$it\"" }},
        "outcomes":[{"id":"o-blue","color":"BLUE","title":"Vitality","total_points":1000,"total_users":3,"top_predictors":[],"badge":{"version":"blue-1","set_id":"predictions"}},
        {"id":"o-pink","color":"PINK","title":"G2","total_points":500,"total_users":2,"top_predictors":[],"badge":{"version":"pink-2","set_id":"predictions"}}],
        "prediction_window_seconds":120,"status":"$status","title":"Who wins the map?","winning_outcome_id":${winner?.let { "\"$it\"" }}}}}
    """.trimIndent()

    @Test
    fun anActivePredictionFromHermes() {
        assertEquals(
            Prediction(
                id = "pred-1", channelId = "233741947", title = "Who wins the map?",
                outcomes = listOf(PredictionOutcome("o-blue", "Vitality", 1000, 3, "BLUE"), PredictionOutcome("o-pink", "G2", 500, 2, "PINK")),
                status = PredictionStatus.Active, locksAtMs = created + 120_000, winningOutcomeId = null,
            ),
            PredictionParser.fromHermes(hermes("event-created", "ACTIVE")),
        )
    }

    @Test
    fun aLockedOne() {
        val prediction = PredictionParser.fromHermes(hermes("event-updated", "LOCKED", lockedAt = "2026-12-14T18:02:00Z"))!!
        assertEquals(PredictionStatus.Locked, prediction.status)
        assertEquals(PredictionStatus.Locked, PredictionParser.fromHermes(hermes("event-updated", "RESOLVE_PENDING"))!!.status)
    }

    @Test
    fun aResolvedOneHasItsWinner() {
        val prediction = PredictionParser.fromHermes(hermes("event-updated", "RESOLVED", winner = "o-pink"))!!
        assertEquals(PredictionStatus.Resolved, prediction.status)
        assertEquals("o-pink", prediction.winningOutcomeId)
        assertEquals(PredictionStatus.Canceled, PredictionParser.fromHermes(hermes("event-updated", "CANCELED"))!!.status)
    }

    @Test
    fun fromTheGqlSnapshot() {
        val event = """{"id":"pred-1","title":"Who wins the map?","status":"LOCKED","createdAt":"2026-12-14T18:00:00Z",
            "lockedAt":"2026-12-14T18:02:00Z","endedAt":null,"predictionWindowSeconds":120,"winningOutcome":null,
            "outcomes":[{"id":"o-blue","title":"Vitality","color":"BLUE","totalPoints":250000,"totalUsers":310,"badge":{"setID":"predictions","version":"blue-1"}},
            {"id":"o-pink","title":"G2","color":"PINK","totalPoints":125000,"totalUsers":190,"badge":{"setID":"predictions","version":"pink-2"}}]}"""
        assertEquals(
            Prediction(
                id = "pred-1", channelId = null, title = "Who wins the map?",
                outcomes = listOf(PredictionOutcome("o-blue", "Vitality", 250_000, 310, "BLUE"), PredictionOutcome("o-pink", "G2", 125_000, 190, "PINK")),
                status = PredictionStatus.Locked, locksAtMs = created + 120_000, winningOutcomeId = null,
            ),
            fromGql(event),
        )
        assertEquals("o-pink", fromGql(event.replace("\"status\":\"LOCKED\"", "\"status\":\"RESOLVED\"").replace("\"winningOutcome\":null", "\"winningOutcome\":{\"id\":\"o-pink\"}"))?.winningOutcomeId)
    }

    @Test
    fun garbageIsNull() {
        assertNull(PredictionParser.fromHermes("not json"))
        assertNull(PredictionParser.fromHermes("""{"type":"event-created","data":{}}"""))
        assertNull(fromGql("{}"))
    }

    private fun fromGql(event: String) = PredictionParser.fromGql(Json.parseToJsonElement(event).jsonObject)

    /** None running is an answer; one that cannot be read is not "none", or the card on the screen would go. */
    @Test
    fun noneIsNotTheSameAsOneThatCannotBeRead() = runTest {
        assertNull(TwitchPredictions { null }.current("luna"))
        val failure = runCatching { TwitchPredictions { JsonObject(emptyMap()) }.current("luna") }.exceptionOrNull()
        assertTrue("$failure", failure is IOException)
    }
}
