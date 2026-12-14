package io.github.andrianleah.xtratv.core.watch

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

/** Messages in the shapes Twitch sends on `polls.<channel>`. */
class PollParserTest {
    private val started = Instant.parse("2026-12-14T18:00:00Z").toEpochMilli()

    private fun poll(type: String, status: String) = """
        {"type":"$type","data":{"poll":{"poll_id":"poll-1","owned_by":"233741947","created_by":"233741947","title":"Next game?",
        "started_at":"2026-12-14T18:00:00Z","ended_at":null,"ended_by":null,"duration_seconds":60,
        "settings":{"multi_choice":{"is_enabled":true},"channel_points_votes":{"is_enabled":false,"cost":0}},"status":"$status",
        "choices":[{"choice_id":"c1","title":"Chess","votes":{"total":12,"bits":0,"channel_points":0,"base":12},"total_voters":12},
        {"choice_id":"c2","title":"Tetris","votes":{"total":5,"bits":0,"channel_points":0,"base":5},"total_voters":5}],
        "votes":{"total":17,"bits":0,"channel_points":0,"base":17},"total_voters":17,"remaining_duration_milliseconds":45000}}}
    """.trimIndent()

    @Test
    fun anActivePoll() {
        assertEquals(
            Poll("poll-1", "233741947", "Next game?", listOf(PollChoice("c1", "Chess", 12), PollChoice("c2", "Tetris", 5)), PollStatus.Active, started + 60_000),
            PollParser.fromHermes(poll("POLL_CREATE", "ACTIVE")),
        )
    }

    @Test
    fun votesFromAnObjectOfChoices() {
        val message = """{"type":"POLL_UPDATE","data":{"poll":{"poll_id":"poll-1","title":"Next game?","status":"ACTIVE",
            "started_at":"2026-12-14T18:00:00Z","duration_seconds":60,
            "choices":{"c1":{"title":"Chess","votes":3},"c2":{"title":"Tetris","total_votes":4}}}}}"""
        assertEquals(listOf(PollChoice("c1", "Chess", 3), PollChoice("c2", "Tetris", 4)), PollParser.fromHermes(message)?.choices)
    }

    @Test
    fun aCompletedPoll() {
        assertEquals(PollStatus.Completed, PollParser.fromHermes(poll("POLL_COMPLETE", "COMPLETED"))?.status)
        assertEquals(PollStatus.Terminated, PollParser.fromHermes(poll("POLL_TERMINATE", "TERMINATED"))?.status)
        assertEquals(PollStatus.Archived, PollParser.fromHermes(poll("POLL_ARCHIVE", "ARCHIVED"))?.status)
    }

    @Test
    fun garbageIsNull() {
        assertNull(PollParser.fromHermes("not json"))
        assertNull(PollParser.fromHermes("{}"))
        assertNull(PollParser.fromHermes("""{"type":"POLL_CREATE","data":{}}"""))
    }
}
