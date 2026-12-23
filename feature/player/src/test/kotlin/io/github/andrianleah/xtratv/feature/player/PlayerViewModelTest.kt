package io.github.andrianleah.xtratv.feature.player

import androidx.lifecycle.SavedStateHandle
import com.github.andreyasadchy.xtra.player.hls.AdLog
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatHistorySource
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.testing.MainDispatcherRule
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import io.github.andrianleah.xtratv.core.watch.HermesEvent
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollChoice
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.RaidState
import io.github.andrianleah.xtratv.core.watch.RaidWatch
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private var info = LiveStream("1", "luna", "Luna", null, "title", "cat", 10, null, null)

    private val readable = Recording.Readable("2958400574", "rec")
    private val events = mutableListOf<String>()
    private val log = AdLog { name, fields -> events += if ("reason" in fields) "$name:${fields["reason"]}" else name }

    private fun viewModel(
        resolver: MasterResolver,
        player: LiveStreamPlayer,
        master: String? = null,
        store: SettingsStore = MemorySettingsStore(),
        recordings: RecordingLookup = FakeRecordings(Recording.None),
        forceBreakAfterS: Int? = null,
        sessions: WatchSessions = quietSessions,
        login: String = "luna",
        zap: ZapList? = null,
        arrivedFrom: ZapDirection? = null,
        follows: FollowSource = FakeFollows(),
        details: StreamInfoSource = StreamInfoSource { info },
        chat: ChatEventSource = ChatEventSource { emptyFlow() },
    ) = PlayerViewModel(
        SavedStateHandle(
            mapOf(
                "login" to login, "master" to master, "forceBreakAfterS" to forceBreakAfterS,
                "zap" to zap?.encode(), "arrivedFrom" to arrivedFrom?.name,
            ),
        ), resolver, details, player,
        store, chat, ChatHistorySource { emptyList() }, noEmotes(), BadgeSource { emptyList() }, recordings, log, sessions, follows, PendingFollows(), CoroutineScope(SupervisorJob() + dispatcher),
    )

    private val ready = MasterResult.Ready("https://usher/luna.m3u8")

    @Test
    fun theFollowStateLoadsForTheStream() = runTest(dispatcher) {
        val follows = FakeFollows()
        val vm = viewModel(FakeResolver(ready), FakePlayer(), follows = follows)
        assertEquals(FollowState.Hidden, vm.follow.value)
        runCurrent()
        assertEquals(listOf("status luna"), follows.asked)
        assertEquals(FollowState.Shown("42", followed = false), vm.follow.value)
        vm.follow()
        runCurrent()
        assertEquals(FollowState.Shown("42", followed = true), vm.follow.value)
        vm.unfollow()
        runCurrent()
        assertEquals(listOf("status luna", "follow 42", "unfollow 42"), follows.asked)
    }

    /** Player → Info → Channel → Follow → Back: the player asks again, and the heart never hides meanwhile. */
    @Test
    fun theFollowStateIsAskedAgainOnReturn() = runTest(dispatcher) {
        val follows = FakeFollows()
        val vm = viewModel(FakeResolver(ready), FakePlayer(), follows = follows)
        runCurrent()
        follows.status = FollowStatus("42", own = false, followed = true)
        vm.refreshFollow()
        assertEquals(FollowState.Shown("42", followed = false), vm.follow.value)
        runCurrent()
        assertEquals(listOf("status luna", "status luna"), follows.asked)
        assertEquals(FollowState.Shown("42", followed = true), vm.follow.value)
    }

    @get:Rule val main = MainDispatcherRule(dispatcher)

    @Test
    fun animatedEmotesStartOnAndCanBeSwitchedOff() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        val vm = viewModel(FakeResolver(ready), FakePlayer(), store = store)
        runCurrent()
        assertEquals(true, vm.chatStyle.value.animatedEmotes)

        store.set(ChatSettings.animatedEmotes, false)
        runCurrent()

        assertEquals(false, vm.chatStyle.value.animatedEmotes)
    }

    /** Review Focus 4: resizing or moving the chat must not restart the stream. */
    @Test
    fun changingWidthKeepsThePlayer() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready), player, store = store)
        runCurrent()

        store.set(ChatSettings.width, ChatWidth.Wide)
        store.set(ChatSettings.side, ChatSide.Left)
        runCurrent()

        assertEquals(1, player.played.size)
        assertEquals(ChatWidth.Wide, vm.chatStyle.value.width)
        assertEquals(ChatSide.Left, vm.chatStyle.value.side)
    }

    @Test
    fun chatOptionsComeFromTheStore() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        store.set(ChatSettings.position, ChatPosition.OverSolid)
        val vm = viewModel(FakeResolver(ready), FakePlayer(), store = store)
        runCurrent()
        assertEquals(ChatPosition.OverSolid, vm.chatStyle.value.position)
    }

    @Test
    fun servicesSwitchedOffReachTheSession() = runTest(dispatcher) {
        val store = MemorySettingsStore()
        val vm = viewModel(FakeResolver(ready), FakePlayer(), store = store)
        store.set(ChatSettings.bttv, false)
        runCurrent()
        assertEquals(setOf(EmoteSource.Twitch, EmoteSource.SevenTv, EmoteSource.Ffz), vm.emoteSources.value)

        store.set(ChatSettings.emotes, false)
        runCurrent()
        assertEquals(emptySet<EmoteSource>(), vm.emoteSources.value)
    }

    @Test
    fun opensResolvedStream() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")), player)

        runCurrent()

        assertEquals(listOf("luna" to "https://usher/luna.m3u8"), player.played)
        assertEquals(PlayerState.Playing(info), vm.state.value)
    }

    @Test
    fun offlineOnOpen() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(MasterResult.Offline), FakePlayer())
        runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)
    }

    @Test
    fun endedStreamShowsOffline() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(MasterResult.Ready("https://usher/luna.m3u8"), MasterResult.Offline), player)
        runCurrent()

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(PlayerState.Offline("luna"), vm.state.value)
    }

    @Test
    fun newStreamStartsOnAuto() = runTest(dispatcher) {
        // One player serves the whole app: a quality picked on the last channel must not cap this one.
        val player = FakePlayer()
        viewModel(FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")), player)

        runCurrent()

        assertEquals(listOf("quality:null", "play"), player.calls.filterNot { it.startsWith("proxies:") })
    }

    @Test
    fun debugMasterSkipsResolve() = runTest(dispatcher) {
        val player = FakePlayer()
        val resolver = FakeResolver()
        viewModel(resolver, player, master = "https://x")

        runCurrent()

        assertEquals(listOf("luna" to "https://x"), player.played)
        assertEquals(0, resolver.calls)
    }

    @Test
    fun resumeAfterStopOpensAgain() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.None), ready, ready)
        runCurrent()
        vm.stop()
        vm.resume()
        runCurrent()
        assertEquals(2, player.played.size)
    }

    @Test
    fun resumeWhileOpenDoesNothing() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.None), ready, ready)
        runCurrent()
        vm.resume()
        runCurrent()
        assertEquals(1, player.played.size)
    }

    // Plan 7: ad breaks without interruption, and rewinding the live.

    private fun liveWith(
        recordings: RecordingLookup,
        vararg answers: MasterResult = arrayOf(ready),
        sessions: WatchSessions = quietSessions,
    ): Pair<PlayerViewModel, FakePlayer> {
        val player = FakePlayer()
        return viewModel(FakeResolver(*answers), player, recordings = recordings, sessions = sessions) to player
    }

    /** Sessions that remember what the player says about playing, and what was asked of them. */
    private class Recorded : WatchSessions {
        var playing: () -> Boolean = { false }
        val calls = mutableListOf<String>()
        override fun create(stream: LiveStream, playing: () -> Boolean, scope: kotlinx.coroutines.CoroutineScope): WatchSession {
            this.playing = playing
            calls += "create ${stream.login}"
            return object : WatchSession(
                stream, WatchPeople(null), WatchTokens(null), FakeHermes(), FakeReporter(), FakePoints(), FakePredictions(),
                io.github.andrianleah.xtratv.core.watch.WatchClock(), playing, scope, now = { 0L }, elapsed = { 0L },
            ) {
                override fun start(chatShown: Boolean) { calls += "start chat=$chatShown" }
                override fun chatShown(shown: Boolean) { calls += "chat=$shown" }
                override fun stop() { calls += "stop" }
                override fun broadcastRestarted(id: String) { calls += "broadcast $id" }
            }
        }
    }

    @Test
    fun theWatchSessionFollowsTheStream() = runTest(dispatcher) {
        val sessions = Recorded()
        val (vm, player) = liveWith(FakeRecordings(Recording.None), sessions = sessions)
        runCurrent()
        assertEquals(listOf("create luna", "start chat=true"), sessions.calls)
        assertTrue(sessions.playing())
        player.pause(true)
        assertFalse("paused: no minutes", sessions.playing())
        player.pause(false)
        player.moving.value = false
        assertFalse("waiting for data: no minutes", sessions.playing())
        player.moving.value = true

        vm.settingsStore.set(io.github.andrianleah.xtratv.feature.player.chat.ChatSettings.shown, false)
        runCurrent()
        assertEquals("chat=false", sessions.calls.last())

        vm.stop()
        assertEquals("stop", sessions.calls.last())
        assertFalse("a stopped screen plays nothing", sessions.playing())
    }

    /** The stream ends and plays again from a fresh playlist: the broadcast may be a new one, and the minutes follow it. */
    @Test
    fun aStreamThatPlaysAgainGivesTheSessionItsCurrentBroadcast() = runTest(dispatcher) {
        val sessions = Recorded()
        info = info.copy(streamId = "s1")
        val (_, player) = liveWith(FakeRecordings(Recording.None), ready, ready, sessions = sessions)
        runCurrent()
        info = info.copy(streamId = "s2")
        player.ended.emit(Unit)
        runCurrent()
        assertEquals("broadcast s2", sessions.calls.last())
    }

    /** Sessions that hear [hermes]; signed out, nothing runs on a timer. A raid that goes waits its whole jitter. */
    private fun listeningTo(hermes: FakeHermes, signedIn: Boolean = true) = WatchSessions { stream, playing, scope ->
        WatchSession(
            stream, WatchPeople(signedInPerson.takeIf { signedIn }), WatchTokens(), hermes, FakeReporter(), FakePoints(), FakePredictions(),
            io.github.andrianleah.xtratv.core.watch.WatchClock(), playing, scope, now = { 0L }, elapsed = { 0L },
            raids = RaidWatch(scope, nowMs = { 0L }, random = { it - 1 }),
        )
    }

    @Test
    fun aClosedPollStaysClosedButTheNextOneShows() = runTest(dispatcher) {
        val hermes = FakeHermes()
        val (vm, _) = liveWith(FakeRecordings(Recording.None), sessions = listeningTo(hermes))
        fun poll(id: String, status: PollStatus = PollStatus.Active) {
            hermes.events.tryEmit(HermesEvent.PollUpdate(Poll(id, "1", "Q", listOf(PollChoice("a", "A", 1)), status, null)))
            runCurrent()
        }
        runCurrent()
        poll("p1")
        assertEquals("p1", vm.poll.value?.id)
        vm.closePoll()
        runCurrent()
        assertNull(vm.poll.value)
        poll("p1", PollStatus.Completed)
        assertNull("not even for its result", vm.poll.value)
        poll("p2")
        assertEquals("p2", vm.poll.value?.id)
        vm.stop()
    }

    @Test
    fun aClosedPredictionStaysClosed() = runTest(dispatcher) {
        val hermes = FakeHermes()
        val (vm, _) = liveWith(FakeRecordings(Recording.None), sessions = listeningTo(hermes))
        fun prediction(id: String, status: PredictionStatus = PredictionStatus.Active) {
            hermes.events.tryEmit(HermesEvent.PredictionUpdate(Prediction(id, "1", "Q", emptyList(), status, null, null)))
            runCurrent()
        }
        runCurrent()
        prediction("e1")
        vm.closePrediction()
        prediction("e1", PredictionStatus.Locked)
        assertNull(vm.prediction.value)
        vm.stop()
    }

    private fun entry(login: String) = ZapEntry(login, login.uppercase(), null)
    private fun list(current: String) = ZapList(listOf(entry("anna"), entry("luna"), entry("zoe")), current)

    @Test
    fun neighboursComeFromTheSnapshot() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(ready), FakePlayer(), zap = list("luna"))
        assertEquals(entry("anna") to entry("zoe"), vm.neighbours)
    }

    @Test
    fun theLastStreamHasNoNextArrow() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready), player, login = "zoe", zap = list("zoe"))
        runCurrent()
        assertEquals(entry("luna") to null, vm.neighbours)
        assertNull(vm.zap(ZapDirection.Next))
        assertEquals("nowhere to go: the stream plays on", 0, player.stops)
    }

    @Test
    fun noSnapshotNoArrows() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(ready), FakePlayer())
        assertEquals(null to null, vm.neighbours)
        assertNull(vm.zap(ZapDirection.Next))
    }

    @Test
    fun zappingKeepsTheList() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(ready), FakePlayer(), zap = list("luna"))
        runCurrent()
        val route = vm.zap(ZapDirection.Previous)!!
        assertEquals("anna", route.login)
        assertEquals(list("anna"), ZapList.decode(route.zap))
        assertEquals("Previous", route.arrivedFrom)
    }

    /** Both player screens live through the change of screen, and share one player. */
    @Test
    fun theScreenLeftBehindDoesNotStopTheNextStream() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready), player, zap = list("luna"))
        runCurrent()
        vm.zap(ZapDirection.Next)
        assertEquals("stopped when the arrow is pressed", 1, player.stops)
        vm.stop()
        assertEquals("and not again when its screen goes", 1, player.stops)
    }

    @Test
    fun aSecondPressWhileLeavingDoesNothing() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(ready), FakePlayer(), zap = list("luna"))
        runCurrent()
        assertEquals("zoe", vm.zap(ZapDirection.Next)?.login)
        assertNull(vm.zap(ZapDirection.Next))
        assertNull(vm.zap(ZapDirection.Previous))
    }

    /** The stream broke, the arrow was pressed while a new address was on its way: the old channel must not come back over the new. */
    @Test
    fun aLateRecoveryLeavesThePlayerAlone() = runTest(dispatcher) {
        val late = CompletableDeferred<MasterResult>()
        var asked = 0
        val player = FakePlayer()
        val resolver = object : MasterResolver {
            override suspend fun resolve(login: String, playerType: String) = if (asked++ == 0) ready else late.await()
        }
        val vm = viewModel(resolver, player, zap = list("luna"))
        runCurrent()
        player.ended.emit(Unit)
        runCurrent()
        assertEquals(2, asked)
        vm.zap(ZapDirection.Next)
        late.complete(ready)
        runCurrent()
        assertEquals(1, player.played.size)
    }

    @Test
    fun anOfflineNeighbourIsSkipped() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(MasterResult.Offline), player, zap = list("luna"), arrivedFrom = ZapDirection.Next)
        val skipped = async { vm.autoZap.first() }
        runCurrent()
        val route = skipped.await()
        assertEquals("zoe", route.login)
        assertEquals("Next", route.arrivedFrom)
        assertEquals("no 'stream ended' on the way", PlayerState.Opening, vm.state.value)
        val stops = player.stops
        vm.stop()
        assertEquals(stops, player.stops)
    }

    @Test
    fun anOfflineStreamWithNothingFurtherStays() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(MasterResult.Offline), FakePlayer(), login = "zoe", zap = list("zoe"), arrivedFrom = ZapDirection.Next)
        runCurrent()
        assertEquals(PlayerState.Offline("zoe"), vm.state.value)
    }

    @Test
    fun anOfflineStreamOpenedDirectlyStays() = runTest(dispatcher) {
        val vm = viewModel(FakeResolver(MasterResult.Offline), FakePlayer(), zap = list("luna"))
        val zaps = mutableListOf<PlayerRoute>()
        backgroundScope.launch { vm.autoZap.collect { zaps += it } }
        runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)
        assertTrue(zaps.isEmpty())
    }

    @Test
    fun aStreamThatEndsWhileWatchedStays() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready, MasterResult.Offline, MasterResult.Offline), player, zap = list("luna"), arrivedFrom = ZapDirection.Next)
        val zaps = mutableListOf<PlayerRoute>()
        backgroundScope.launch { vm.autoZap.collect { zaps += it } }
        runCurrent()
        player.ended.emit(Unit)
        runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)

        vm.stop()
        vm.open()
        runCurrent()
        assertEquals("nor when the screen comes back", PlayerState.Offline("luna"), vm.state.value)
        assertTrue(zaps.isEmpty())
    }

    // Plan 15: a raid that leaves takes the player along.

    private val driftwave = Raid(
        "r1", "1002", "driftwave", "Driftwave", "https://cdn/profile_image-70x70.png", "Forza Horizon 5", 1100, 1797662869, 90,
        jitterSeconds = 2,
    )
    private val driftwaveEntry = ZapEntry("driftwave", "Driftwave", "https://cdn/profile_image-70x70.png", "Forza Horizon 5", 1100)

    /**
     * luna, opened from [zap], whose channel raids: Twitch's [answers] in turn (live, then offline once it [end]s); what it
     * opens by itself in [routes].
     */
    private inner class Raiding(
        private val scope: TestScope,
        zap: ZapList? = list("luna"),
        answers: List<MasterResult> = listOf(ready, MasterResult.Offline),
    ) {
        val hermes = FakeHermes()
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(*answers.toTypedArray()), player, zap = zap, sessions = listeningTo(hermes, signedIn = false))
        val routes = mutableListOf<PlayerRoute>()

        init {
            scope.backgroundScope.launch { vm.autoZap.collect { routes += it } }
            scope.runCurrent()
        }

        fun send(event: HermesEvent) {
            hermes.events.tryEmit(event)
            scope.runCurrent()
        }

        fun end() {
            player.ended.tryEmit(Unit)
            scope.runCurrent()
        }
    }

    @Test
    fun aRaidThatLeavesOpensItsChannelKeepingTheList() = runTest(dispatcher) {
        with(Raiding(this)) {
            send(HermesEvent.RaidUpdate(driftwave))
            assertEquals(RaidState(driftwave, going = false), vm.raid.value)
            send(HermesEvent.RaidGo(driftwave))
            assertEquals(RaidState(driftwave, going = true), vm.raid.value)
            advanceTimeBy(1_999); runCurrent()
            assertTrue("not before the jitter", routes.isEmpty())

            advanceTimeBy(1); runCurrent()
            val route = routes.single()
            assertEquals("driftwave", route.login)
            assertEquals("the arrows keep the first stream's list", "luna", ZapList.decode(route.zap)?.current)
            assertEquals(list("luna"), ZapList.decode(route.zap))
            assertNull(route.arrivedFrom)
            assertEquals("this screen stopped first, as an arrow does", 1, player.stops)
        }
    }

    /** As an arrow opens a neighbour: a raided channel that is in the list becomes its current, so no arrow leads to itself. */
    @Test
    fun aRaidToAChannelOfTheListMovesTheListToIt() = runTest(dispatcher) {
        val zap = ZapList(listOf(entry("anna"), entry("luna"), entry("driftwave"), entry("zoe")), "luna")
        with(Raiding(this, zap = zap)) {
            send(HermesEvent.RaidGo(driftwave))
            advanceTimeBy(2_000); runCurrent()
            val route = routes.single()
            assertEquals("driftwave", route.login)
            assertEquals(zap.movedTo("driftwave"), ZapList.decode(route.zap))
            assertEquals(entry("luna") to entry("zoe"), ZapList.decode(route.zap)?.let { it.previous() to it.next() })
        }
    }

    @Test
    fun theEndScreenOpensARaidedChannelOfTheListAsItsCurrent() = runTest(dispatcher) {
        val zap = ZapList(listOf(entry("anna"), entry("luna"), entry("driftwave")), "luna")
        with(Raiding(this, zap = zap)) {
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            end()
            assertEquals("driftwave", ZapList.decode(vm.openRaided()?.zap)?.current)
        }
    }

    @Test
    fun aRaidWithoutAListOpensItsChannel() = runTest(dispatcher) {
        with(Raiding(this, zap = null)) {
            send(HermesEvent.RaidGo(driftwave))
            advanceTimeBy(2_000); runCurrent()
            assertEquals("driftwave", routes.single().login)
            assertNull(routes.single().zap)
        }
    }

    @Test
    fun stayHereKeepsTheStream() = runTest(dispatcher) {
        with(Raiding(this)) {
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            runCurrent()
            assertNull(vm.raid.value)
            assertEquals("driftwave", vm.raided.value?.login)
            send(HermesEvent.RaidGo(driftwave))
            advanceTimeBy(5_000); runCurrent()
            assertTrue("a raid stayed away from is never followed", routes.isEmpty())
            assertEquals(0, player.stops)

            end()
            assertEquals(PlayerState.Offline("luna"), vm.state.value)
            assertEquals("still there for the end screen", driftwaveEntry, vm.raided.value)
        }
    }

    /** Stay here, then the streamer calls the raid off: the end screen says nothing of a raid that never went. */
    @Test
    fun aRaidCancelledAfterStayHereIsNotOnTheEndScreen() = runTest(dispatcher) {
        with(Raiding(this)) {
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            runCurrent()
            send(HermesEvent.RaidCancel("r1"))
            end()
            assertEquals(PlayerState.Offline("luna"), vm.state.value)
            assertNull(vm.raided.value)
        }
    }

    /** Stay here, the raid called off, Home, and back to a stream that ended meanwhile: no raid on its end screen. */
    @Test
    fun aRaidCancelledBeforeLeavingIsNotOnTheEndScreenLater() = runTest(dispatcher) {
        with(Raiding(this, answers = listOf(ready, MasterResult.Offline))) {
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            runCurrent()
            send(HermesEvent.RaidCancel("r1"))
            vm.stop()
            vm.resume()
            runCurrent()
            assertEquals(PlayerState.Offline("luna"), vm.state.value)
            assertNull(vm.raided.value)
        }
    }

    /** The same without the cancel: the raid stayed away from still goes first. */
    @Test
    fun aRaidStayedAwayFromBeforeLeavingIsOnTheEndScreenLater() = runTest(dispatcher) {
        with(Raiding(this, answers = listOf(ready, MasterResult.Offline))) {
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            runCurrent()
            vm.stop()
            vm.resume()
            runCurrent()
            assertEquals(PlayerState.Offline("luna"), vm.state.value)
            assertEquals(driftwaveEntry, vm.raided.value)
        }
    }

    /** The screen waits in the back stack and comes back to a new broadcast: the last one's raid is forgotten, and its end too. */
    @Test
    fun theNextBroadcastForgetsTheLastOnesRaid() = runTest(dispatcher) {
        with(Raiding(this, answers = listOf(ready, MasterResult.Offline, ready, MasterResult.Offline))) {
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            end()
            assertEquals(driftwaveEntry, vm.raided.value)

            vm.stop()
            vm.resume()
            runCurrent()
            assertEquals(PlayerState.Playing(info), vm.state.value)
            assertNull("playing again", vm.raided.value)

            end()
            assertEquals(PlayerState.Offline("luna"), vm.state.value)
            assertNull("a broadcast that ends without a raid", vm.raided.value)
        }
    }

    @Test
    fun aRaidAfterComingBackIsFollowedOnce() = runTest(dispatcher) {
        with(Raiding(this, answers = listOf(ready, ready))) {
            vm.stop()
            vm.resume()
            runCurrent()
            send(HermesEvent.RaidGo(driftwave))
            advanceTimeBy(2_000); runCurrent()
            assertEquals("the replaced session's raid, once", listOf("driftwave"), routes.map { it.login })
        }
    }

    @Test
    fun theRaidedChannelOpensFromTheEndScreen() = runTest(dispatcher) {
        with(Raiding(this)) {
            assertNull("no raid stayed away from", vm.openRaided())
            send(HermesEvent.RaidUpdate(driftwave))
            vm.stayHere()
            end()
            assertEquals("the end screen leaves nothing in the player", 1, player.stops)

            val route = vm.openRaided()
            assertEquals("driftwave", route?.login)
            assertEquals("the list unchanged", list("luna"), ZapList.decode(route?.zap))
            assertNull(route?.arrivedFrom)
            assertEquals("this screen stopped first", 2, player.stops)
            assertNull("a second press while leaving", vm.openRaided())
        }
    }

    /** Review Focus 2: left (Back, Home) while the raid counts or waits its jitter, nothing opens later. */
    @Test
    fun noRaidIsFollowedOnceTheScreenStopped() = runTest(dispatcher) {
        with(Raiding(this)) {
            send(HermesEvent.RaidUpdate(driftwave))
            send(HermesEvent.RaidGo(driftwave))
            vm.stop()
            send(HermesEvent.RaidGo(driftwave))
            advanceTimeBy(5_000); runCurrent()
            assertTrue(routes.isEmpty())
            assertNull(vm.raid.value)
        }
    }

    /** Review Focus 3: streamers end the stream as the raid leaves. */
    @Test
    fun aStreamThatEndsWhileTheRaidGoesFollowsItAtOnce() = runTest(dispatcher) {
        with(Raiding(this)) {
            send(HermesEvent.RaidGo(driftwave))
            end()
            val route = routes.single()
            assertEquals("before its jitter", "driftwave", route.login)
            assertEquals(list("luna"), ZapList.decode(route.zap))
            assertEquals("once: the player is the next screen's now", 1, player.stops)

            advanceTimeBy(5_000); runCurrent()
            assertEquals("followed once", 1, routes.size)
        }
    }

    @Test
    fun aStreamThatEndsDuringTheCountdownPutsTheRaidFirst() = runTest(dispatcher) {
        with(Raiding(this)) {
            send(HermesEvent.RaidUpdate(driftwave))
            end()
            assertEquals(PlayerState.Offline("luna"), vm.state.value)
            assertEquals(driftwaveEntry, vm.raided.value)
            assertTrue("the end screen comes: nothing opens by itself", routes.isEmpty())
            assertEquals(1, player.stops)
        }
    }

    @Test
    fun behindOnTheRecordingStillCounts() = runTest(dispatcher) {
        val sessions = Recorded()
        val (vm, _) = liveWith(FakeRecordings(readable), sessions = sessions)
        runCurrent()
        vm.rewind(10_000)
        runCurrent()
        assertEquals(LivePosition.Behind(BehindReason.Rewind), vm.position.value)
        assertTrue(sessions.playing())
    }

    @Test
    fun aBreakWithNoCleanCopyMovesToTheRecordingAfterTwoSeconds() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        player.adState.value = AdState.Waiting
        advanceTimeBy(1_999); runCurrent()
        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals(emptyList<String>(), player.recordings)

        advanceTimeBy(1); runCurrent()
        assertEquals(LivePosition.Behind(BehindReason.AdBreak), vm.position.value)
        assertEquals(listOf("rec:rec@0"), player.recordings)
        assertTrue(events.toString(), "recording_found" in events && "recording_switch:AdBreak" in events)
    }

    @Test
    fun aShortWaitStaysLive() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        player.adState.value = AdState.Waiting
        advanceTimeBy(1_000); runCurrent()
        player.adState.value = AdState.Clean
        advanceTimeBy(5_000); runCurrent()

        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals(emptyList<String>(), player.recordings)
    }

    @Test
    fun afterTheBreakItStaysOnTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()

        player.adState.value = AdState.Clean
        advanceTimeBy(60_000); runCurrent()

        assertEquals(LivePosition.Behind(BehindReason.AdBreak), vm.position.value)
        assertEquals(1, player.played.size)
    }

    @Test
    fun theAdSkippedChipSaysHowFarBehindThenGoes() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        player.behind = 18_000
        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()

        assertEquals(18, vm.adSkippedBehindS.value)
        assertEquals(18_000L, vm.behindMs())
        advanceTimeBy(5_000); runCurrent()
        assertNull(vm.adSkippedBehindS.value)
    }

    @Test
    fun withoutARecordingProxiesAreSwitchedOnAndTheWaitStays() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.None))
        runCurrent()
        assertEquals("proxies:true", player.calls.last { it.startsWith("proxies:") })
        assertTrue(events.toString(), "recording_none" in events && "proxies_on" in events)

        player.adState.value = AdState.Waiting
        advanceTimeBy(10_000); runCurrent()

        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals(emptyList<String>(), player.recordings)
        assertEquals(false, vm.canRewind.value)
    }

    @Test
    fun withARecordingProxiesStayOff() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        assertTrue(player.calls.toString(), "proxies:true" !in player.calls)
        assertEquals(true, vm.canRewind.value)
    }

    @Test
    fun aRecordingFoundLaterIsUsed() = runTest(dispatcher) {
        val recordings = FakeRecordings(Recording.None, readable)
        val (vm, player) = liveWith(recordings)
        runCurrent()

        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()

        assertEquals(2, recordings.calls)
        assertEquals(LivePosition.Behind(BehindReason.AdBreak), vm.position.value)
        assertEquals(listOf("rec:rec@0"), player.recordings)
        assertEquals("proxies:false", player.calls.last { it.startsWith("proxies:") })
    }

    @Test
    fun rewindFromLiveMovesIntoTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        vm.rewind(10_000)

        assertEquals(listOf("rec:rec@10000"), player.recordings)
        assertEquals(LivePosition.Behind(BehindReason.Rewind), vm.position.value)
    }

    @Test
    fun rewindWithoutARecordingDoesNothing() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.None))
        runCurrent()

        vm.rewind(10_000)

        assertEquals(emptyList<String>(), player.recordings)
        assertEquals(LivePosition.Live, vm.position.value)
    }

    @Test
    fun forwardAndRewindSeekWhileBehind() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        vm.forward(10_000)
        assertTrue("forward does nothing while live", player.calls.none { it.startsWith("seek:") })

        vm.rewind(10_000)
        vm.rewind(30_000)
        vm.forward(10_000)

        assertEquals(listOf("seek:-30000", "seek:10000"), player.calls.filter { it.startsWith("seek:") })
        assertEquals(LivePosition.Behind(BehindReason.Rewind), vm.position.value)
    }

    @Test
    fun backToLivePlaysTheLiveStreamAgain() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable), ready, MasterResult.Ready("https://usher/luna2.m3u8"))
        runCurrent()
        vm.rewind(10_000)

        vm.backToLive()
        runCurrent()

        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals("luna" to "https://usher/luna2.m3u8", player.played.last())
        assertEquals(0L, vm.behindMs())
        assertTrue(events.toString(), "back_to_live" in events)
    }

    /** Spec 16.5: the live can't be opened: the recording plays on, the screen says so for a moment, and nothing else changes. */
    @Test
    fun aBackToLiveThatFailsStaysOnTheRecordingAndSaysSo() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable), ready, MasterResult.Failed(RuntimeException("usher")))
        runCurrent()
        vm.rewind(10_000)

        vm.backToLive()
        runCurrent()

        assertEquals(LivePosition.Behind(BehindReason.Rewind), vm.position.value)
        assertEquals(PlayerState.Playing(info), vm.state.value)
        assertEquals(1, player.played.size)
        assertTrue("the notice shows", vm.backToLiveFailed.value)
        advanceTimeBy(LiveTimeline.CHIP_MS); runCurrent()
        assertFalse("then it goes", vm.backToLiveFailed.value)
    }

    @Test
    fun aLongPauseResumesOnTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        player.pause(true)
        runCurrent()
        advanceTimeBy(11_000); runCurrent()
        player.pause(false)
        runCurrent()

        val behind = player.recordings.single().substringAfter('@').toLong()
        assertTrue("$behind", behind in 10_500L..11_500L)
        assertEquals(LivePosition.Behind(BehindReason.Pause), vm.position.value)
    }

    @Test
    fun aShortPauseStaysLive() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        player.pause(true)
        runCurrent()
        advanceTimeBy(5_000); runCurrent()
        player.pause(false)
        runCurrent()

        assertEquals(emptyList<String>(), player.recordings)
        assertEquals(LivePosition.Live, vm.position.value)
    }

    @Test
    fun theChosenQualityCarriesOverToTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        val hd = Quality(720, 60f)
        vm.selectQuality(hd)

        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()

        val beforeSwitch = player.calls.subList(0, player.calls.indexOf("rec:rec@0"))
        assertEquals("quality:$hd", beforeSwitch.last { it.startsWith("quality:") })
    }

    /** Review Focus 1: the recording plays to its end, then today's handling, never an error loop. */
    @Test
    fun theStreamEndingWhileBehindEndsQuietly() = runTest(dispatcher) {
        val resolver = FakeResolver(ready, MasterResult.Offline)
        val player = FakePlayer()
        val vm = viewModel(resolver, player, recordings = FakeRecordings(readable))
        runCurrent()
        vm.rewind(10_000)

        player.ended.tryEmit(Unit)
        runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(PlayerState.Offline("luna"), vm.state.value)
        assertEquals(2, resolver.calls)
        assertEquals(1, player.played.size)
    }

    /** Review Focus 2: the recording has no ads, and no splicer runs. */
    @Test
    fun aBreakWhileBehindChangesNothing() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        vm.rewind(10_000)

        player.adState.value = AdState.Waiting
        advanceTimeBy(10_000); runCurrent()

        assertEquals(listOf("rec:rec@10000"), player.recordings)
        assertEquals(LivePosition.Behind(BehindReason.Rewind), vm.position.value)
    }

    /** Review Focus 3: back to the recording's edge after 2 s, never an ad in between. */
    @Test
    fun backToLiveDuringABreakReturnsToTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable), ready, ready)
        runCurrent()
        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()

        vm.backToLive()
        runCurrent()
        assertEquals(LivePosition.Live, vm.position.value)
        // A new playback starts clean; the player's first look at its splicer says that the break goes on.
        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()

        assertEquals(LivePosition.Behind(BehindReason.AdBreak), vm.position.value)
        assertEquals(listOf("rec:rec@0", "rec:rec@0"), player.recordings)
    }

    /** Review Focus 4: a slow or failing lookup never delays the stream's start. */
    @Test
    fun theStreamStartsBeforeTheLookupAnswers() = runTest(dispatcher) {
        val (vm, player) = liveWith(RecordingLookup { awaitCancellation() })
        runCurrent()

        assertEquals(listOf("luna" to ready.url), player.played)
        assertEquals(PlayerState.Playing(info), vm.state.value)
        assertEquals(false, vm.canRewind.value)
    }

    /** Review Focus 5: the shared player keeps nothing from the last channel; proxies off until this lookup answers. */
    @Test
    fun openingResetsProxiesUntilTheLookupAnswers() = runTest(dispatcher) {
        val (_, player) = liveWith(RecordingLookup { awaitCancellation() })
        runCurrent()

        assertEquals(listOf("proxies:false", "quality:null", "play"), player.calls)
    }

    /** Debug builds can force a break (Task 7): from 20 s it is as if no clean copy were found, so at 22 s the recording plays. */
    @Test
    fun aForcedBreakMovesToTheRecording() = runTest(dispatcher) {
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready), player, recordings = FakeRecordings(readable), forceBreakAfterS = 20)
        runCurrent()

        advanceTimeBy(21_999); runCurrent()
        assertEquals(LivePosition.Live, vm.position.value)
        advanceTimeBy(1); runCurrent()

        assertEquals(LivePosition.Behind(BehindReason.AdBreak), vm.position.value)
        assertEquals(listOf("rec:rec@0"), player.recordings)
    }

    @Test
    fun withoutAForcedBreakNothingChanges() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        advanceTimeBy(60_000); runCurrent()

        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals(emptyList<String>(), player.recordings)
    }

    // Final review: a live screen left in the back stack (the channel's page, a past broadcast) leaves the shared player alone.

    @Test
    fun aStoppedScreenLeavesAnotherScreensPauseAlone() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        vm.stop()

        player.pause(true)
        runCurrent()
        advanceTimeBy(11_000); runCurrent()
        player.pause(false)
        runCurrent()

        assertEquals(emptyList<String>(), player.recordings)
        assertEquals(LivePosition.Live, vm.position.value)
    }

    @Test
    fun aStoppedScreenLeavesAnotherScreensBreakAlone() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()
        vm.stop()

        player.adState.value = AdState.Waiting
        advanceTimeBy(3_000); runCurrent()

        assertEquals(emptyList<String>(), player.recordings)
        assertEquals(LivePosition.Live, vm.position.value)
    }

    @Test
    fun aLookupAnsweringAfterTheScreenStoppedTouchesNothing() = runTest(dispatcher) {
        val answer = CompletableDeferred<Recording>()
        val (vm, player) = liveWith(RecordingLookup { answer.await() })
        runCurrent()
        vm.stop()
        val before = player.calls.size

        answer.complete(Recording.None)
        runCurrent()

        assertEquals(emptyList<String>(), player.calls.drop(before))
    }

    @Test
    fun aStoppedScreenLeavesAnotherScreensEndAlone() = runTest(dispatcher) {
        val resolver = FakeResolver(ready, ready)
        val player = FakePlayer()
        viewModel(resolver, player).also { runCurrent() }.stop()

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(1, resolver.calls)
        assertEquals(1, player.played.size)
    }

    /** A recording that ends or fails to play is not tried again: no loop of switches ending on the error screen. */
    @Test
    fun aRecordingThatFailsIsNotTriedAgain() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable), ready, ready)
        runCurrent()
        player.adState.value = AdState.Waiting
        advanceTimeBy(2_000); runCurrent()
        assertEquals(listOf("rec:rec@0"), player.recordings)

        player.adState.value = AdState.Clean
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(LivePosition.Live, vm.position.value)
        player.adState.value = AdState.Waiting
        advanceTimeBy(3_000); runCurrent()

        assertEquals(listOf("rec:rec@0"), player.recordings)
        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals(false, vm.canRewind.value)
        assertTrue(vm.state.value is PlayerState.Playing)
    }

    // The stream recovers by itself.

    private val down = MasterResult.Failed(java.io.IOException("no network"))

    /** The network goes for a moment while a new address is asked for: the picture comes back, no error screen. */
    @Test
    fun aRecoveryThatFailsIsTriedAgain() = runTest(dispatcher) {
        val resolver = FakeResolver(ready, down, down, ready)
        val player = FakePlayer()
        val vm = viewModel(resolver, player)
        runCurrent()

        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals("at once the first time", 2, resolver.calls)
        advanceTimeBy(6_000); runCurrent()

        assertEquals(4, resolver.calls)
        assertEquals(2, player.played.size)
        assertEquals(PlayerState.Playing(info), vm.state.value)
    }

    /** Nothing is left for the remote's play key to start behind the end screen: the stream would be heard and not seen. */
    @Test
    fun aStreamThatEndsLeavesThePlayerEmpty() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.None), ready, MasterResult.Offline)
        runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)
        assertEquals(1, player.stops)
    }

    /** The same behind the error screen, once the network is back; Try again plays the stream as before. */
    @Test
    fun aStreamThatFailsLeavesThePlayerEmpty() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.None), ready, down, down, down, down, down, ready)
        runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()
        advanceTimeBy(29_999); runCurrent()
        assertEquals("while it still tries", 0, player.stops)
        advanceTimeBy(1); runCurrent()
        assertEquals(PlayerState.Failed, vm.state.value)
        assertEquals(1, player.stops)

        vm.retry()
        runCurrent()
        assertEquals("play", player.calls.last { !it.startsWith("proxies:") })
        assertEquals(1, player.stops)
    }

    /** Half a minute without an answer is the error screen, and Try again there opens the stream. */
    @Test
    fun tryAgainOpensTheStreamThatFailed() = runTest(dispatcher) {
        val resolver = FakeResolver(ready, down, down, down, down, down, ready)
        val player = FakePlayer()
        val vm = viewModel(resolver, player)
        runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()
        advanceTimeBy(29_999); runCurrent()
        assertEquals(PlayerState.Playing(info), vm.state.value)
        advanceTimeBy(1); runCurrent()
        assertEquals(PlayerState.Failed, vm.state.value)

        vm.retry()
        runCurrent()
        assertEquals(PlayerState.Playing(info), vm.state.value)
        assertEquals(2, player.played.size)
    }

    /** A whole evening has more than five drops: they count only when the stream does not play in between. */
    @Test
    fun aRecoveryAfterAStretchOfPlayStartsTheCountAgain() = runTest(dispatcher) {
        val drops = 12
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(*Array(drops + 1) { ready }), player)
        runCurrent()
        repeat(drops) {
            // As the real player: what ends does not move.
            player.moving.value = false
            player.ended.tryEmit(Unit)
            runCurrent()
            player.moving.value = true
            advanceTimeBy(PlayerViewModel.PLAYED_WELL_MS); runCurrent()
        }
        assertEquals(PlayerState.Playing(info), vm.state.value)
        assertEquals(drops + 1, player.played.size)
    }

    /** Away and back while a new address was on its way: its late answer is the old visit's. */
    @Test
    fun aRecoveryLeftBehindTouchesNothing() = runTest(dispatcher) {
        val late = CompletableDeferred<MasterResult>()
        var asked = 0
        val player = FakePlayer()
        val resolver = object : MasterResolver {
            override suspend fun resolve(login: String, playerType: String) = if (asked++ == 1) late.await() else ready
        }
        val vm = viewModel(resolver, player)
        runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()
        vm.stop()
        vm.resume()
        runCurrent()
        assertEquals(2, player.played.size)

        late.complete(MasterResult.Offline)
        runCurrent()
        assertEquals(PlayerState.Playing(info), vm.state.value)
        assertEquals(2, player.played.size)
    }

    /** The recording still plays when the live stream turns out to be over: not on under the end screen. */
    @Test
    fun backToLiveOnAnEndedBroadcastStopsTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable), ready, MasterResult.Offline)
        runCurrent()
        vm.rewind(10_000)
        vm.backToLive()
        runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)
        assertEquals(1, player.stops)
    }

    /** One request lost at the start: the chat, the points and the raids come a moment later, not never. */
    @Test
    fun detailsThatFailAreAskedForAgain() = runTest(dispatcher) {
        val sessions = Recorded()
        var asked = 0
        val vm = viewModel(FakeResolver(ready), FakePlayer(), sessions = sessions, details = { if (asked++ == 0) throw java.io.IOException("lost") else info })
        runCurrent()
        assertEquals(PlayerState.Playing(null), vm.state.value)
        assertEquals(emptyList<String>(), sessions.calls)

        advanceTimeBy(5_000); runCurrent()
        assertEquals(PlayerState.Playing(info), vm.state.value)
        assertTrue(sessions.calls.toString(), sessions.calls.isNotEmpty())
        advanceTimeBy(600_000); runCurrent()
        assertEquals("then no more", 2, asked)
    }

    /** The broadcast ended and another began: rewind goes into the new one's recording. */
    @Test
    fun aRestartedBroadcastHasItsOwnRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable, Recording.Readable("2958400999", "new")), ready, ready)
        runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()
        vm.rewind(10_000)
        assertEquals(listOf("rec:new@10000"), player.recordings)
    }

    /** Not "this channel has no recording": the public proxies stay out of it, and the next answer counts. */
    @Test
    fun aLookupThatFailsIsAskedAgainWithTheProxiesOff() = runTest(dispatcher) {
        val recordings = FakeRecordings(Recording.Unknown, readable)
        val (vm, player) = liveWith(recordings)
        runCurrent()
        assertEquals(false, vm.canRewind.value)

        advanceTimeBy(5_000); runCurrent()
        assertEquals(true, vm.canRewind.value)
        assertEquals(2, recordings.calls)
        assertTrue(player.calls.toString(), "proxies:true" !in player.calls)
    }

    /** An ad waits and the lookup fails: it is asked again while the ad lasts, and the picture still moves. */
    @Test
    fun aBreakAsksAgainForARecordingItCouldNotLookUp() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(Recording.Unknown, Recording.Unknown, readable))
        runCurrent()
        player.adState.value = AdState.Waiting
        advanceTimeBy(LiveTimeline.SWITCH_AFTER_WAITING_MS + LiveTimeline.ASK_IN_BREAK_MS); runCurrent()
        assertEquals(LivePosition.Behind(BehindReason.AdBreak), vm.position.value)
        assertEquals(listOf("rec:rec@0"), player.recordings)
    }

    /** Ten minutes into the recording the network drops: the recording was fine, and is there to go back to. */
    @Test
    fun aRecordingThatPlayedIsStillThereAfterADrop() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable), ready, ready)
        runCurrent()
        vm.rewind(10_000)
        advanceTimeBy(600_000); runCurrent()
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(LivePosition.Live, vm.position.value)
        assertEquals(true, vm.canRewind.value)
        vm.rewind(10_000)
        assertEquals(listOf("rec:rec@10000", "rec:rec@10000"), player.recordings)
    }

    /** The stream is over: nothing shows the chat, and nothing listens to it any more. */
    @Test
    fun theChatClosesWhenTheStreamEnds() = runTest(dispatcher) {
        val chat = QuietChat()
        val player = FakePlayer()
        val vm = viewModel(FakeResolver(ready, MasterResult.Offline), player, chat = chat)
        runCurrent()
        assertEquals(1, chat.listening)

        player.ended.tryEmit(Unit)
        advanceTimeBy(60_000); runCurrent()
        assertEquals(PlayerState.Offline("luna"), vm.state.value)
        assertEquals(0, chat.listening)
    }

    /** Kept hidden, the chat costs nothing; shown once, it goes on, so that hiding and showing it loses no line. */
    @Test
    fun aHiddenChatOpensWhenItIsShown() = runTest(dispatcher) {
        val chat = QuietChat()
        val store = MemorySettingsStore().apply { set(ChatSettings.shown, false) }
        val _ = viewModel(FakeResolver(ready), FakePlayer(), store = store, chat = chat)
        runCurrent()
        assertEquals(emptyList<String>(), chat.opened)

        store.set(ChatSettings.shown, true)
        runCurrent()
        assertEquals(listOf("luna"), chat.opened)
        store.set(ChatSettings.shown, false)
        runCurrent()
        store.set(ChatSettings.shown, true)
        runCurrent()
        assertEquals(1, chat.listening)
        assertEquals(listOf("luna"), chat.opened)
    }

    /** Left in the back stack, the chat switched on in the player on top: this one's opens once its screen is back. */
    @Test
    fun aStoppedScreenDoesNotOpenItsChat() = runTest(dispatcher) {
        val chat = QuietChat()
        val store = MemorySettingsStore().apply { set(ChatSettings.shown, false) }
        val vm = viewModel(FakeResolver(ready, ready), FakePlayer(), store = store, chat = chat)
        runCurrent()
        vm.stop()
        store.set(ChatSettings.shown, true)
        runCurrent()
        assertEquals(emptyList<String>(), chat.opened)

        vm.resume()
        runCurrent()
        assertEquals(listOf("luna"), chat.opened)
    }
}
