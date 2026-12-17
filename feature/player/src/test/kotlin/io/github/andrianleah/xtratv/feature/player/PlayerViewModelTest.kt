package io.github.andrianleah.xtratv.feature.player

import io.github.andrianleah.xtratv.core.watch.HermesEvent
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollChoice
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Prediction
import io.github.andrianleah.xtratv.core.watch.PredictionStatus
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapDirection
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatHistorySource
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.chat.EmoteSource
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import kotlinx.coroutines.flow.emptyFlow
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.player.LiveStreamPlayer
import io.github.andrianleah.xtratv.core.player.Quality
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.MasterResolver
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.RecordingLookup
import com.github.andreyasadchy.xtra.player.hls.AdLog
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.test.advanceTimeBy
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class PlayerViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val info = LiveStream("1", "luna", "Luna", null, "title", "cat", 10, null, null)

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
    ) = PlayerViewModel(
        SavedStateHandle(
            mapOf(
                "login" to login, "master" to master, "forceBreakAfterS" to forceBreakAfterS,
                "zap" to zap?.encode(), "arrivedFrom" to arrivedFrom?.name,
            ),
        ), resolver, StreamInfoSource { info }, player,
        store, ChatEventSource { emptyFlow() }, ChatHistorySource { emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() }, recordings, log, sessions, follows,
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

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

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
        assertEquals(ChatPosition.OverSolid, vm.chatPosition.value)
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
        player.paused.value = true
        assertFalse("paused: no minutes", sessions.playing())
        player.paused.value = false

        vm.settingsStore.set(io.github.andrianleah.xtratv.feature.player.chat.ChatSettings.shown, false)
        runCurrent()
        assertEquals("chat=false", sessions.calls.last())

        vm.stop()
        assertEquals("stop", sessions.calls.last())
        assertFalse("a stopped screen plays nothing", sessions.playing())
    }

    private fun listeningTo(hermes: FakeHermes) = WatchSessions { stream, playing, scope ->
        WatchSession(
            stream, WatchPeople(signedInPerson), WatchTokens(), hermes, FakeReporter(), FakePoints(), FakePredictions(),
            io.github.andrianleah.xtratv.core.watch.WatchClock(), playing, scope, now = { 0L }, elapsed = { 0L },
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

    @Test
    fun aLongPauseResumesOnTheRecording() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        player.paused.value = true
        runCurrent()
        advanceTimeBy(11_000); runCurrent()
        player.paused.value = false
        runCurrent()

        val behind = player.recordings.single().substringAfter('@').toLong()
        assertTrue("$behind", behind in 10_500L..11_500L)
        assertEquals(LivePosition.Behind(BehindReason.Pause), vm.position.value)
    }

    @Test
    fun aShortPauseStaysLive() = runTest(dispatcher) {
        val (vm, player) = liveWith(FakeRecordings(readable))
        runCurrent()

        player.paused.value = true
        runCurrent()
        advanceTimeBy(5_000); runCurrent()
        player.paused.value = false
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

        player.paused.value = true
        runCurrent()
        advanceTimeBy(11_000); runCurrent()
        player.paused.value = false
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
}
