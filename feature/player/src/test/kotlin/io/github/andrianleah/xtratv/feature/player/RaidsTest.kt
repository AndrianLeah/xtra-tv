package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.RaidState
import io.github.andrianleah.xtratv.core.watch.WatchClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.TestScope
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RaidsTest {
    private val driftwave = Raid(
        id = "r1", targetId = "9", targetLogin = "driftwave", targetName = "Driftwave", targetPicture = null,
        targetCategory = "Forza Horizon 5", targetViewers = 1100, createdAtSec = 0, forceSeconds = 90, jitterSeconds = 0,
    )
    private val entry = ZapEntry("driftwave", "Driftwave", null, "Forza Horizon 5", 1100)

    /** A session whose raid card and stayed-from raid the test sets; [stayHere] keeps the card's raid. */
    private class Session : WatchSession(
        LiveStream("42", "luna", "Luna", null, "", null, 0, null, null), WatchPeople(null), WatchTokens(null),
        FakeHermes(), FakeReporter(), FakePoints(), FakePredictions(), WatchClock(), { true }, TestScope(), now = { 0L }, elapsed = { 0L },
    ) {
        override val raid = MutableStateFlow<RaidState?>(null)
        override val stayed = MutableStateFlow<Raid?>(null)
        override fun stayHere() {
            stayed.value = raid.value?.raid
            raid.value = null
        }
    }

    private val session = Session()
    private val raids = Raids { session }

    @Test
    fun stayHereKeepsTheRaidForTheEndScreen() {
        session.raid.value = RaidState(driftwave, going = false)
        raids.stayHere()
        assertEquals(entry, raids.raided.value)
    }

    @Test
    fun aStreamThatEndsUnderACardGoingNowFollowsItAtOnce() {
        session.raid.value = RaidState(driftwave, going = true)
        assertEquals(driftwave, raids.streamEnded())
        assertNull(raids.raided.value)
    }

    @Test
    fun aStreamThatEndsDuringTheCountdownKeepsTheRaidForTheEndScreen() {
        session.raid.value = RaidState(driftwave, going = false)
        assertNull(raids.streamEnded())
        assertEquals(entry, raids.raided.value)
    }

    @Test
    fun aRaidCalledOffSinceStayHereIsForgottenWhenTheStreamEndsOrTheScreenGoes() {
        for (gone in listOf<() -> Unit>({ raids.streamEnded() }, { raids.leaving() })) {
            session.raid.value = RaidState(driftwave, going = false)
            raids.stayHere()
            session.stayed.value = null
            gone()
            assertNull(raids.raided.value)
        }
    }

    @Test
    fun theNextBroadcastForgetsTheRaid() {
        session.raid.value = RaidState(driftwave, going = false)
        raids.stayHere()
        raids.forget()
        assertNull(raids.raided.value)
    }

    @Test
    fun withoutASessionTheEndScreenStaysAsItWas() {
        var watching: WatchSession? = session
        val raids = Raids { watching }
        session.raid.value = RaidState(driftwave, going = false)
        raids.stayHere()
        watching = null
        assertNull(raids.streamEnded())
        raids.leaving()
        raids.stayHere()
        assertEquals(entry, raids.raided.value)
    }
}
