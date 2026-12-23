package io.github.andrianleah.xtratv.feature.player.vod

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.andrianleah.xtratv.core.accounts.People
import io.github.andrianleah.xtratv.core.model.Storyboard
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.testing.MainDispatcherRule
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.Chapter
import io.github.andrianleah.xtratv.core.twitch.ChapterSource
import io.github.andrianleah.xtratv.core.twitch.CommentFragment
import io.github.andrianleah.xtratv.core.twitch.StoryboardSource
import io.github.andrianleah.xtratv.core.twitch.TwitchPosition
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.core.twitch.VideoDetailsSource
import io.github.andrianleah.xtratv.core.twitch.VodComment
import io.github.andrianleah.xtratv.core.twitch.VodCommentPage
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import io.github.andrianleah.xtratv.core.twitch.VodResolver
import io.github.andrianleah.xtratv.core.twitch.VodResult
import io.github.andrianleah.xtratv.feature.player.FakeHistory
import io.github.andrianleah.xtratv.feature.player.FakePlayer
import io.github.andrianleah.xtratv.feature.player.WatchPeople
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.noEmotes
import io.github.andrianleah.xtratv.feature.player.signedInPerson
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class VodViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private val id = "2955747194"
    private val url = "https://usher.test/vod/$id.m3u8"
    // No channel id: the chat replay, which polls the player for as long as it runs, stays closed (see the chat test).
    private val details = VideoDetails(Video(id, "Day 2", 15_128, "2026-12-11T17:03:54Z", 18_000, null, "luna", "Luna"), "", null, null, null)

    private class Positions(private val saved: Map<String, Long>) : ResumePositions {
        val sets = mutableListOf<Triple<String, Long, Long>>()
        override suspend fun get(videoId: String) = saved[videoId]
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) { sets += Triple(videoId, ms, durationMs) }
    }

    private val created = mutableListOf<VodViewModel>()

    private fun viewModel(
        player: FakePlayer,
        positions: ResumePositions = Positions(emptyMap()),
        vods: VodResolver = VodResolver { VodResult.Ready(url) },
        found: VideoDetails = details,
        comments: VodCommentsSource = VodCommentsSource { _, _ -> VodCommentPage(emptyList(), null) },
        chapters: ChapterSource = ChapterSource { emptyList() },
        history: FakeHistory = FakeHistory(),
        people: People = WatchPeople(null),
        detailsSource: VideoDetailsSource = VideoDetailsSource { found },
        storyboards: StoryboardSource = StoryboardSource { null },
        store: SettingsStore = MemorySettingsStore(),
    ) = VodViewModel(
        SavedStateHandle(mapOf("videoId" to id, "login" to "luna")), vods, detailsSource, storyboards,
        PositionSync(positions, history, people), player, store, comments, noEmotes(),
        BadgeSource { emptyList() }, chapters, CoroutineScope(SupervisorJob() + dispatcher),
    ).also { created += it }

    /** The view model saves every minute while it plays; in virtual time that would never let the test end. */
    private fun vodTest(body: suspend TestScope.() -> Unit) = runTest(dispatcher) {
        try {
            body()
        } finally {
            created.forEach { it.viewModelScope.cancel() }
        }
    }

    @get:Rule val main = MainDispatcherRule(dispatcher)

    /** Left at 1:12:40 of 4:12:08: the prompt asks first, and nothing plays until it is answered. */
    @Test
    fun opensAtTheSavedPositionAfterAsking() = vodTest {
        val player = FakePlayer()
        val vm = viewModel(player, Positions(mapOf(id to 4_360_000L)))
        runCurrent()
        assertEquals(VodState.Resume(4_360_000), vm.state.value)
        assertEquals(emptyList<String>(), player.vods)

        vm.resume()
        runCurrent()
        assertEquals(listOf("vod:$url@4360000"), player.vods)
        assertEquals(VodState.Playing, vm.state.value)
    }

    @Test
    fun startOverPlaysFromTheBeginning() = vodTest {
        val player = FakePlayer()
        val vm = viewModel(player, Positions(mapOf(id to 4_360_000L)))
        runCurrent()
        vm.startOver()
        runCurrent()
        assertEquals(listOf("vod:$url@0"), player.vods)
    }

    @Test
    fun nothingSavedPlaysAtOnce() = vodTest {
        val player = FakePlayer()
        val vm = viewModel(player)
        runCurrent()
        assertEquals(listOf("vod:$url@0"), player.vods)
        assertEquals(VodState.Playing, vm.state.value)
        assertEquals(details, vm.details.value)
    }

    @Test
    fun savesThePositionWhenLeaving() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000

        vm.stop()
        runCurrent()

        assertEquals(listOf(Triple(id, 5_000_000L, 15_128_000L)), positions.sets)
        assertEquals("stop", player.calls.last())
    }

    @Test
    fun savesThePositionEvenWhenTheViewModelIsAlreadyGoing() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000

        // Leaving a screen can clear its view model before the screen's own stop runs.
        vm.viewModelScope.cancel()
        vm.stop()
        runCurrent()

        assertEquals(listOf(Triple(id, 5_000_000L, 15_128_000L)), positions.sets)
    }

    /** Coming back (Home, then the app again) continues where it stopped, without asking again. */
    @Test
    fun resumeAfterStopContinuesWhereItStopped() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()

        vm.resumeAfterStop()
        runCurrent()
        assertEquals("vod:$url@5000000", player.vods.last())
        assertEquals(VodState.Playing, vm.state.value)
    }

    @Test
    fun resumeAfterStopWhileOpenDoesNothing() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player)
        runCurrent()
        val before = player.vods.size

        vm.resumeAfterStop()
        runCurrent()
        assertEquals(before, player.vods.size)
    }

    /** The chat beside the video is the replay at the player's position; leaving closes it. */
    @Test
    fun theChatReplaysAtThePlayersPosition() = vodTest {
        val player = FakePlayer()
        val said = VodComment("c1", 5, null, "kairo", "kairo", null, emptyList(), listOf(CommentFragment("hi", null)))
        val vm = viewModel(player, found = details.copy(channelId = "52130765"), comments = { _, _ -> VodCommentPage(listOf(said), null) })
        runCurrent()
        assertEquals(emptyList<String>(), vm.chatLines.value.map { it.id })

        player.position = 6_000
        advanceTimeBy(1_100)
        assertEquals(listOf("c1"), vm.chatLines.value.map { it.id })

        vm.stop()
        runCurrent()
        assertEquals(emptyList<String>(), vm.chatLines.value.map { it.id })
    }

    /** Review Focus 4. */
    @Test
    fun subscribersOnlyShowsTheMessage() = vodTest {
        val player = FakePlayer()
        val vm = viewModel(player, vods = { VodResult.SubscribersOnly })
        runCurrent()
        assertEquals(VodState.SubscribersOnly, vm.state.value)
        assertEquals(emptyList<String>(), player.vods)
    }

    @Test
    fun theEndShowsTheEndScreenAndForgetsThePosition() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 15_128_000

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(VodState.Ended, vm.state.value)
        assertEquals(Triple(id, 15_128_000L, 15_128_000L), positions.sets.last())
        assertEquals("nothing left for the play key to start, heard and not seen", 1, player.stops)
    }

    /** Playback fails mid-video: the position is saved as when leaving, so Try again offers where it stopped. */
    @Test
    fun aFailureMidVideoSavesThePosition() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000

        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(VodState.Failed, vm.state.value)
        assertEquals(listOf(Triple(id, 5_000_000L, 15_128_000L)), positions.sets)
        assertEquals("nothing left for the play key to start, heard and not seen", 1, player.stops)
    }

    /** Left in the back stack (the channel's page on top, then a live stream): another video's end is not this one's. */
    @Test
    fun aStoppedVodIgnoresAnotherScreensEnd() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()
        val saved = positions.sets.toList()

        player.position = 15_128_000
        player.ended.tryEmit(Unit)
        runCurrent()

        assertEquals(VodState.Playing, vm.state.value)
        assertEquals(saved, positions.sets)
    }

    /** A second stop (the screen leaves the back stack later) neither stops the player again nor overwrites the saved position. */
    @Test
    fun aSecondStopDoesNothing() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val vm = viewModel(player, positions)
        runCurrent()
        player.position = 5_000_000
        vm.stop()
        runCurrent()
        val saved = positions.sets.toList()
        val stops = player.calls.count { it == "stop" }

        player.position = 9_000_000
        vm.stop()
        runCurrent()

        assertEquals(stops, player.calls.count { it == "stop" })
        assertEquals(saved, positions.sets)
    }

    /** A new video, or the same one again, starts at 1×. */
    @Test
    fun eachVideoStartsAtNormalSpeed() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player)
        runCurrent()
        vm.setSpeed(2f)
        assertEquals(2f, vm.speed.value, 0f)

        vm.replay()
        runCurrent()
        assertEquals(1f, vm.speed.value, 0f)

        assertEquals(1f, viewModel(FakePlayer().apply { duration = 15_128_000 }).speed.value, 0f)
    }

    /** Watched on the phone since: Twitch's position, the newer, is the one offered. */
    @Test
    fun twitchsPositionIsOfferedToo() = vodTest {
        val history = FakeHistory(TwitchPosition(4_360_000, updatedAtMs = 2_000))
        val vm = viewModel(FakePlayer(), history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        assertEquals(VodState.Resume(4_360_000), vm.state.value)
    }

    /** 61 s of playing: one save, on the TV and on Twitch (in seconds). */
    @Test
    fun thePositionGoesToTwitchEveryMinute() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val history = FakeHistory()
        viewModel(player, positions, history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        player.position = 754_000

        advanceTimeBy(61_000)
        runCurrent()

        assertEquals(listOf(Triple("7", id, 754)), history.saves)
        assertEquals(listOf(Triple(id, 754_000L, 15_128_000L)), positions.sets)
    }

    /** Only while it plays: not while the question waits for an answer. */
    @Test
    fun nothingIsSavedWhileTheResumeQuestionWaits() = vodTest {
        val positions = Positions(mapOf(id to 4_360_000L))
        val history = FakeHistory()
        val vm = viewModel(FakePlayer().apply { duration = 15_128_000 }, positions, history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        assertEquals(VodState.Resume(4_360_000), vm.state.value)

        advanceTimeBy(121_000)
        runCurrent()

        assertEquals(emptyList<Triple<String, String, Int>>(), history.saves)
        assertEquals(emptyList<Triple<String, Long, Long>>(), positions.sets)
    }

    @Test
    fun stopSavesItToo() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val history = FakeHistory()
        val vm = viewModel(player, history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        player.position = 5_000_000

        vm.stop()
        runCurrent()
        assertEquals(listOf(Triple("7", id, 5_000)), history.saves)

        // Stopped (another screen on top): the minute's save stops too.
        advanceTimeBy(121_000)
        runCurrent()
        assertEquals(1, history.saves.size)
    }

    /** The length, so Twitch knows it was finished; and nothing more after. */
    @Test
    fun atTheEndTwitchGetsTheLength() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val history = FakeHistory()
        val vm = viewModel(player, history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        player.position = 15_128_000

        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(VodState.Ended, vm.state.value)
        assertEquals(listOf(Triple("7", id, 15_128)), history.saves)

        advanceTimeBy(121_000)
        runCurrent()
        assertEquals(1, history.saves.size)
    }

    /** Paused on the TV, carried on on the phone: the TV sends nothing more, not even when it stops. */
    @Test
    fun aPausedVideoSendsNothingMore() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val positions = Positions(emptyMap())
        val history = FakeHistory()
        val vm = viewModel(player, positions, history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        player.position = 754_000
        advanceTimeBy(61_000)
        runCurrent()
        assertEquals(1, history.saves.size)

        vm.togglePause()
        advanceTimeBy(121_000)
        runCurrent()
        vm.stop()
        runCurrent()

        assertEquals(listOf(Triple("7", id, 754)), history.saves)
        assertEquals(listOf(Triple(id, 754_000L, 15_128_000L)), positions.sets)
    }

    /** Twitch is asked while the playlist is fetched, not after it: no wait added before the first frame. */
    @Test
    fun twitchIsAskedBesideThePlaylist() = vodTest {
        val playlist = CompletableDeferred<VodResult>()
        val history = FakeHistory()
        val vm = viewModel(FakePlayer(), vods = { playlist.await() }, history = history, people = WatchPeople(signedInPerson))
        runCurrent()
        assertEquals(1, history.asked)
        assertEquals(VodState.Opening, vm.state.value)

        playlist.complete(VodResult.Ready(url))
        runCurrent()
        assertEquals(VodState.Playing, vm.state.value)
        assertEquals(1, history.asked)
    }

    private val chapters = listOf(
        Chapter("Just Chatting", 0, 7_510_000, null),
        Chapter("Elden Ring", 7_510_000, 3_710_000, null),
        Chapter("Art", 11_220_000, 3_908_000, null),
    )

    /** The last chapter started; before the first (or with none started) the first. */
    @Test
    fun theChapterPlayingIsTheLastStarted() {
        val later = chapters.drop(1)
        assertEquals(later[0], chapterPlaying(later, 1_000))
        assertEquals(chapters[0], chapterPlaying(chapters, 0))
        assertEquals(chapters[0], chapterPlaying(chapters, 7_509_999))
        assertEquals(chapters[1], chapterPlaying(chapters, 7_510_000))
        assertEquals(chapters[2], chapterPlaying(chapters, 15_000_000))
        assertNull(chapterPlaying(emptyList(), 0))
    }

    @Test
    fun twoChaptersOrMoreAreKept() = vodTest {
        val vm = viewModel(FakePlayer(), chapters = ChapterSource { chapters })
        runCurrent()
        assertEquals(chapters, vm.chapters.value)
    }

    @Test
    fun oneChapterIsNoButton() = vodTest {
        val vm = viewModel(FakePlayer(), chapters = ChapterSource { chapters.take(1) })
        runCurrent()
        assertEquals(emptyList<Chapter>(), vm.chapters.value)
    }

    /** A load that failed is asked again by Try again, and plays once Twitch answers. */
    @Test
    fun retryLoadsAFailedPastBroadcastAgain() = vodTest {
        var answers = 0
        val player = FakePlayer()
        val vm = viewModel(player, vods = VodResolver { if (answers++ == 0) VodResult.Failed(java.io.IOException("offline")) else VodResult.Ready(url) })
        runCurrent()
        assertEquals(VodState.Failed, vm.state.value)
        assertEquals(emptyList<String>(), player.vods)

        vm.retry()
        runCurrent()
        assertEquals(VodState.Playing, vm.state.value)
        assertEquals(listOf("vod:$url@0"), player.vods)
    }

    @Test
    fun aFailedQueryIsNoButton() = vodTest {
        val vm = viewModel(FakePlayer(), chapters = ChapterSource { error("Twitch said no") })
        runCurrent()
        assertEquals(emptyList<Chapter>(), vm.chapters.value)
        assertEquals(VodState.Playing, vm.state.value)
    }

    /** A chapter at 0 ms seeks to 1 ms: at 0 the player would read as not started. */
    @Test
    fun seekingToAChapterGoesToItsStart() = vodTest {
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player, chapters = ChapterSource { chapters })
        runCurrent()
        vm.seekToChapter(chapters[2])
        assertEquals(11_220_000L, player.position)
        vm.seekToChapter(chapters[0])
        assertEquals(1L, player.position)
    }

    /** The network was down for a moment as the video opened: Try again brings all of it, and still asks where to start. */
    @Test
    fun tryAgainAsksForTheDetailsAgain() = vodTest {
        var up = false
        fun <T> answer(value: T): T = if (up) value else throw java.io.IOException("offline")
        val board = Storyboard(listOf("a.jpg"), cols = 5, rows = 5, width = 220, height = 124, intervalSeconds = 10, count = 25)
        val vm = viewModel(
            FakePlayer(), Positions(mapOf(id to 4_360_000L)), vods = { if (up) VodResult.Ready(url) else VodResult.Failed(java.io.IOException("offline")) },
            chapters = { answer(chapters) }, detailsSource = { answer(details.copy(seekPreviewsUrl = "https://previews.test/info.json")) }, storyboards = { answer(board) },
        )
        runCurrent()
        assertEquals(VodState.Failed, vm.state.value)
        assertNull(vm.details.value)

        up = true
        vm.retry()
        runCurrent()
        assertEquals(VodState.Resume(4_360_000), vm.state.value)
        assertEquals("Day 2", vm.details.value?.video?.title)
        assertEquals(chapters, vm.chapters.value)
        assertEquals(board, vm.storyboard.value)
    }

    /** Without the details the length is unknown: the saved position is offered all the same, and leaving keeps it. */
    @Test
    fun aSavedPositionIsOfferedWithoutTheDetails() = vodTest {
        val player = FakePlayer()
        val vm = viewModel(player, Positions(mapOf(id to 4_360_000L)), detailsSource = { throw java.io.IOException("lost") })
        runCurrent()
        assertEquals("a moment for the length", VodState.Opening, vm.state.value)
        advanceTimeBy(2_000); runCurrent()
        assertEquals(VodState.Resume(4_360_000), vm.state.value)
        assertEquals(emptyList<String>(), player.vods)
    }

    /** One request lost at the start: the title and the chat come a moment later, not never. */
    @Test
    fun detailsThatFailAreAskedForAgainWhileItPlays() = vodTest {
        var asked = 0
        val said = VodComment("c1", 0, null, "kairo", "kairo", null, emptyList(), listOf(CommentFragment("hi", null)))
        val vm = viewModel(
            FakePlayer(), detailsSource = { if (asked++ == 0) throw java.io.IOException("lost") else details.copy(channelId = "52130765") },
            comments = { _, _ -> VodCommentPage(listOf(said), null) },
        )
        runCurrent()
        assertEquals("the video does not wait", VodState.Playing, vm.state.value)
        assertNull(vm.details.value)

        advanceTimeBy(5_600); runCurrent()
        assertEquals("Day 2", vm.details.value?.video?.title)
        assertEquals(listOf("c1"), vm.chatLines.value.map { it.id })
    }

    /** Ended, the TV asleep, back: the end screen waits as it was left, and Watch again loads the video again. */
    @Test
    fun backAfterTheEndShowsTheEndScreen() = vodTest {
        var resolved = 0
        val player = FakePlayer().apply { duration = 15_128_000 }
        val vm = viewModel(player, vods = { VodResult.Ready("$url?${resolved++}") })
        runCurrent()
        player.position = 15_128_000
        player.ended.tryEmit(Unit)
        runCurrent()
        assertEquals(VodState.Ended, vm.state.value)

        vm.stop()
        runCurrent()
        vm.resumeAfterStop()
        runCurrent()
        assertEquals(VodState.Ended, vm.state.value)
        assertEquals(listOf("vod:$url?0@0"), player.vods)

        vm.replay()
        runCurrent()
        assertEquals(VodState.Playing, vm.state.value)
        assertEquals("its address has expired", listOf("vod:$url?0@0", "vod:$url?1@0"), player.vods)
    }

    /** As in a live stream: a chat kept hidden asks Twitch for no comments. */
    @Test
    fun aHiddenReplayOpensWhenItIsShown() = vodTest {
        var asked = 0
        val store = MemorySettingsStore().apply { set(ChatSettings.shown, false) }
        val _ = viewModel(FakePlayer(), found = details.copy(channelId = "52130765"), store = store, comments = { _, _ -> asked++; VodCommentPage(emptyList(), null) })
        advanceTimeBy(30_000)
        assertEquals(0, asked)

        store.set(ChatSettings.shown, true)
        advanceTimeBy(1_100)
        assertTrue("$asked", asked > 0)
    }

    /** Left in the back stack, the chat switched on in the player on top: this one's opens once its screen is back. */
    @Test
    fun aStoppedVodDoesNotOpenItsReplay() = vodTest {
        var asked = 0
        val store = MemorySettingsStore().apply { set(ChatSettings.shown, false) }
        val vm = viewModel(FakePlayer(), found = details.copy(channelId = "52130765"), store = store, comments = { _, _ -> asked++; VodCommentPage(emptyList(), null) })
        runCurrent()
        vm.stop()
        store.set(ChatSettings.shown, true)
        advanceTimeBy(1_100)
        assertEquals(0, asked)

        vm.resumeAfterStop()
        advanceTimeBy(1_100)
        assertTrue("$asked", asked > 0)
    }
}
