package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.accounts.Person
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.watch.HermesEvent
import io.github.andrianleah.xtratv.core.watch.HermesTopic
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollChoice
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.WatchClock
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class WatchSessionTest {
    private val hermes = FakeHermes()
    private val reporter = FakeReporter()
    private val points = FakePoints()
    private val predictions = FakePredictions()
    private var playing = true
    private var clockSetForward = 0L

    private fun TestScope.session(person: Person? = signedInPerson, token: String? = "tok", stream: LiveStream = watchedStream) = WatchSession(
        stream, WatchPeople(person), WatchTokens(token), hermes, reporter, points, predictions,
        WatchClock(nextOffset = { 10 }), playing = { playing }, scope = backgroundScope,
        now = { testScheduler.currentTime + clockSetForward }, elapsed = { testScheduler.currentTime },
    )

    private fun poll(channel: String?, status: PollStatus = PollStatus.Active) = Poll("p1", channel, "Next game?", listOf(PollChoice("c1", "Chess", 2)), status, null)
    private fun prediction(channel: String?, status: PredictionStatus = PredictionStatus.Active) = Prediction("e1", channel, "Win?", emptyList(), status, null, null)

    @Test
    fun aMinuteIsReportedEverySixtySecondsOfPlaying() = runTest {
        session().start(chatShown = false)
        advanceTimeBy(10_001)
        assertEquals(listOf(1), reporter.minutes.map { it.minutesLogged })
        advanceTimeBy(60_000)
        assertEquals(listOf(1, 2), reporter.minutes.map { it.minutesLogged })
        val minute = reporter.minutes.last()
        assertEquals(listOf("s1", "42", "luna", "Chess", "743", "7"), listOf(minute.broadcastId, minute.channelId, minute.login, minute.game, minute.gameId, minute.userId))
        assertEquals(10, minute.secondsOffset)
    }

    @Test
    fun aRestartedBroadcastGivesItsNewIdToTheMinutes() = runTest {
        val session = session().apply { start(chatShown = false) }
        advanceTimeBy(10_001)
        session.broadcastRestarted("s2")
        advanceTimeBy(60_000)
        assertEquals(listOf("s1", "s2"), reporter.minutes.map { it.broadcastId })
        assertEquals(listOf(1, 2), reporter.minutes.map { it.minutesLogged })
    }

    @Test
    fun aPausedStreamReportsNoMinutes() = runTest {
        playing = false
        session().start(chatShown = false)
        advanceTimeBy(600_000)
        assertTrue(reporter.minutes.isEmpty())
        playing = true
        advanceTimeBy(11_001)
        assertEquals(listOf(1), reporter.minutes.map { it.minutesLogged })
    }

    /** A TV that gets the time from the network while playing (seen: 22 hours at once) has not been watched that long. */
    @Test
    fun aClockSetForwardReportsNothingExtra() = runTest {
        session().start(chatShown = false)
        advanceTimeBy(10_001)
        clockSetForward = 22 * 3_600_000L
        advanceTimeBy(5_000)
        assertEquals(1, reporter.minutes.size)
    }

    @Test
    fun aStoppedScreenReportsNothing() = runTest {
        val session = session().apply { start(chatShown = true) }
        advanceTimeBy(10_001)
        assertEquals(1, hermes.listening)
        session.stop()
        advanceTimeBy(600_000)
        assertEquals(1, reporter.minutes.size)
        assertEquals(0, hermes.listening)
        assertTrue(reporter.forgot > 0)
    }

    @Test
    fun aClaimIsClaimedOnce() = runTest {
        session().start(chatShown = false)
        runCurrent()
        hermes.events.tryEmit(HermesEvent.ClaimAvailable("c1", "42", "7"))
        hermes.events.tryEmit(HermesEvent.ClaimAvailable("c1", "42", "7"))
        runCurrent()
        assertEquals(listOf("42" to "c1"), points.claims)
    }

    @Test
    fun aClaimForAnotherChannelIsIgnored() = runTest {
        session().start(chatShown = false)
        runCurrent()
        hermes.events.tryEmit(HermesEvent.ClaimAvailable("c2", "99", "7"))
        hermes.events.tryEmit(HermesEvent.ClaimAvailable("c3", "42", "8"))
        runCurrent()
        assertTrue(points.claims.isEmpty())
    }

    @Test
    fun theFallbackClaimsWhatTheSocketMissed() = runTest {
        session().start(chatShown = false)
        runCurrent()
        points.available = "c9"
        advanceTimeBy(60_001)
        assertEquals(listOf("42" to "c9"), points.claims)
    }

    @Test
    fun theChipShowsThePointsForFiveSeconds() = runTest {
        points.answer = 60
        val session = session().apply { start(chatShown = false) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.ClaimAvailable("c1", "42", "7"))
        runCurrent()
        assertEquals(60, session.claimed.value)
        advanceTimeBy(4_999)
        assertEquals(60, session.claimed.value)
        advanceTimeBy(2)
        assertNull(session.claimed.value)
    }

    @Test
    fun cardsBelongToThePlayingChannel() = runTest {
        val session = session().apply { start(chatShown = true) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.PollUpdate(poll("99")))
        hermes.events.tryEmit(HermesEvent.PredictionUpdate(prediction("99")))
        runCurrent()
        assertNull(session.poll.value)
        assertNull(session.prediction.value)
        hermes.events.tryEmit(HermesEvent.PollUpdate(poll("42")))
        hermes.events.tryEmit(HermesEvent.PredictionUpdate(prediction("42")))
        runCurrent()
        assertEquals("p1", session.poll.value?.id)
        assertEquals("e1", session.prediction.value?.id)
    }

    @Test
    fun hiddenChatShowsNoCards() = runTest {
        val session = session().apply { start(chatShown = false) }
        runCurrent()
        assertEquals(listOf(setOf(HermesTopic.Points, HermesTopic.Raid)), hermes.requests)
        session.chatShown(true)
        runCurrent()
        assertEquals(setOf(HermesTopic.Polls, HermesTopic.Predictions, HermesTopic.Points, HermesTopic.Raid), hermes.requests.last())
        hermes.events.tryEmit(HermesEvent.PollUpdate(poll("42")))
        runCurrent()
        assertEquals("p1", session.poll.value?.id)

        session.chatShown(false)
        runCurrent()
        assertNull(session.poll.value)
        assertEquals(setOf(HermesTopic.Points, HermesTopic.Raid), hermes.requests.last())
        assertEquals(1, hermes.listening)
    }

    @Test
    fun theRunningPredictionIsAskedForOnOpen() = runTest {
        predictions.running = prediction(null).copy(id = "e7")
        session().apply { start(chatShown = false) }
        runCurrent()
        assertEquals("not asked with the chat hidden", 0, predictions.asked)

        val shown = session().apply { start(chatShown = true) }
        runCurrent()
        assertEquals("e7", shown.prediction.value?.id)
        assertEquals("42", shown.prediction.value?.channelId)
    }

    @Test
    fun aFinishedCardGoesAfterTenSeconds() = runTest {
        val session = session().apply { start(chatShown = true) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.PollUpdate(poll("42")))
        hermes.events.tryEmit(HermesEvent.PollUpdate(poll("42", PollStatus.Completed)))
        hermes.events.tryEmit(HermesEvent.PredictionUpdate(prediction("42", PredictionStatus.Resolved)))
        runCurrent()
        assertEquals(PollStatus.Completed, session.poll.value?.status)
        assertEquals(PredictionStatus.Resolved, session.prediction.value?.status)
        advanceTimeBy(9_999)
        assertEquals("p1", session.poll.value?.id)
        advanceTimeBy(2)
        assertNull(session.poll.value)
        assertNull(session.prediction.value)
    }

    @Test
    fun withoutASignInNothingIsReported() = runTest {
        session(person = null).start(chatShown = false)
        advanceTimeBy(600_000)
        assertEquals(listOf(setOf(HermesTopic.Raid)), hermes.requests)
        assertTrue(reporter.minutes.isEmpty())
        assertEquals(0, points.asked)

        hermes.requests.clear()
        hermes.tokens.clear()
        session(person = signedInPerson.copy(needsSignIn = true)).start(chatShown = true)
        advanceTimeBy(600_000)
        assertEquals(listOf(setOf(HermesTopic.Polls, HermesTopic.Predictions, HermesTopic.Raid)), hermes.requests)
        assertEquals(listOf<String?>(null), hermes.tokens)
        assertTrue(reporter.minutes.isEmpty())
        assertEquals(0, points.asked)
    }

    private fun raid(id: String = "r1") = Raid(id, "99", "mars", "Mars", null, "Chess", 120, 1_000L, 90, 5)

    @Test
    fun listensToRaidsSignedOutWithTheChatHidden() = runTest {
        session(person = null).start(chatShown = false)
        runCurrent()
        assertEquals(listOf(setOf(HermesTopic.Raid)), hermes.requests)
    }

    @Test
    fun aRaidEventShowsItsCard() = runTest {
        val session = session().apply { start(chatShown = false) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.RaidUpdate(raid()))
        runCurrent()
        assertEquals("r1", session.raid.value?.raid?.id)
        assertEquals(false, session.raid.value?.going)
    }

    @Test
    fun theRaidCardSurvivesTheChatChangingTheTopics() = runTest {
        val session = session().apply { start(chatShown = false) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.RaidUpdate(raid()))
        runCurrent()
        session.chatShown(true)
        runCurrent()
        assertEquals(setOf(HermesTopic.Polls, HermesTopic.Predictions, HermesTopic.Points, HermesTopic.Raid), hermes.requests.last())
        assertEquals("r1", session.raid.value?.raid?.id)
    }

    @Test
    fun stopClearsTheRaid() = runTest {
        val session = session().apply { start(chatShown = false) }
        val followed = mutableListOf<Raid>()
        backgroundScope.launch { session.raidFollow.collect { followed += it } }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.RaidGo(raid()))
        runCurrent()
        assertEquals(true, session.raid.value?.going)
        session.stop()
        advanceTimeBy(600_000)
        assertNull(session.raid.value)
        assertTrue(followed.isEmpty())
    }

    @Test
    fun stayHereReachesTheRaidWatch() = runTest {
        val session = session().apply { start(chatShown = false) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.RaidUpdate(raid()))
        runCurrent()
        session.stayHere()
        assertNull(session.raid.value)
        assertEquals("r1", session.stayed.value?.id)
    }

    /** Twitch gives a stream that has just started no broadcast id yet: the minutes begin when it is known. */
    @Test
    fun aBroadcastKnownLaterStartsTheMinutes() = runTest {
        val session = session(stream = watchedStream.copy(streamId = null)).apply { start(chatShown = false) }
        advanceTimeBy(60_000)
        assertTrue(reporter.minutes.isEmpty())
        session.broadcastRestarted("s1")
        advanceTimeBy(10_001)
        assertEquals(listOf("s1"), reporter.minutes.map { it.broadcastId })
    }

    /** Hermes says when a poll ends; down at that moment, it never does. */
    @Test
    fun aPollWhoseEndWasMissedGoes() = runTest {
        val session = session().apply { start(chatShown = true) }
        runCurrent()
        val ends = testScheduler.currentTime + 60_000
        hermes.events.tryEmit(HermesEvent.PollUpdate(poll("42").copy(endsAtMs = ends)))
        advanceTimeBy(60_000)
        assertEquals("the end, a moment late, would still come", "p1", session.poll.value?.id)
        advanceTimeBy(30_001)
        assertNull(session.poll.value)
    }

    @Test
    fun aPredictionThatEndedDuringAReconnectGoes() = runTest {
        predictions.running = prediction(null)
        val session = session().apply { start(chatShown = true) }
        runCurrent()
        assertEquals("e1", session.prediction.value?.id)

        predictions.fails = true
        hermes.events.tryEmit(HermesEvent.Reconnected)
        runCurrent()
        assertEquals("a failure says nothing about it", "e1", session.prediction.value?.id)

        predictions.fails = false
        predictions.running = null
        hermes.events.tryEmit(HermesEvent.Reconnected)
        runCurrent()
        assertNull(session.prediction.value)
    }

    /** Decided: Twitch no longer lists it, and its result stays its ten seconds. */
    @Test
    fun aDecidedPredictionStaysThroughAReconnect() = runTest {
        val session = session().apply { start(chatShown = true) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.PredictionUpdate(prediction("42", PredictionStatus.Resolved)))
        hermes.events.tryEmit(HermesEvent.Reconnected)
        runCurrent()
        assertEquals("e1", session.prediction.value?.id)
        advanceTimeBy(10_001)
        assertNull(session.prediction.value)
    }

    /** The chat hidden while Twitch answers a claim: the topics change, the claim goes on. */
    @Test
    fun aClaimOutlivesAChangeOfTheChat() = runTest {
        val answer = CompletableDeferred<Unit>()
        points.slow = answer
        val session = session().apply { start(chatShown = true) }
        runCurrent()
        hermes.events.tryEmit(HermesEvent.ClaimAvailable("c1", "42", "7"))
        runCurrent()
        session.chatShown(false)
        runCurrent()
        answer.complete(Unit)
        runCurrent()
        assertEquals(50, session.claimed.value)
        assertEquals(listOf("42" to "c1"), points.claims)
    }
}
