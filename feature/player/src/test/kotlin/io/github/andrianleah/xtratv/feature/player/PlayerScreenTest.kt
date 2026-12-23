package io.github.andrianleah.xtratv.feature.player

import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.requestFocus
import androidx.lifecycle.SavedStateHandle
import com.github.andreyasadchy.xtra.player.hls.AdLog
import io.github.andrianleah.xtratv.core.chat.ChatEventSource
import io.github.andrianleah.xtratv.core.chat.ChatHistorySource
import io.github.andrianleah.xtratv.core.designsystem.Waving
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.ZapEntry
import io.github.andrianleah.xtratv.core.navigation.ZapList
import io.github.andrianleah.xtratv.core.player.AdState
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.testing.KeyInput
import io.github.andrianleah.xtratv.core.testing.press
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.MasterResult
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.Recording
import io.github.andrianleah.xtratv.core.twitch.StreamInfoSource
import io.github.andrianleah.xtratv.core.watch.HermesEvent
import io.github.andrianleah.xtratv.core.watch.Poll
import io.github.andrianleah.xtratv.core.watch.PollChoice
import io.github.andrianleah.xtratv.core.watch.PollStatus
import io.github.andrianleah.xtratv.core.watch.Raid
import io.github.andrianleah.xtratv.core.watch.RaidWatch
import io.github.andrianleah.xtratv.core.watch.WatchClock
import io.github.andrianleah.xtratv.feature.player.chat.ChatPosition
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.chat.ChatSide
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode

/** The whole player screen with a fake player: what the remote's keys do. */
@OptIn(ExperimentalTestApi::class, ExperimentalComposeUiApi::class)
@RunWith(RobolectricTestRunner::class)
class PlayerScreenTest {
    @get:Rule val compose = createComposeRule()

    private val zaps = mutableListOf<PlayerRoute>()
    private val list = ZapList(listOf("anna", "luna", "zoe").map { ZapEntry(it, it, null) }, "luna")

    private val player = FakePlayer()
    private var leaves = 0

    /** The system's Back, as the activity sends it when no node has the focus to see the key first. */
    private var back: OnBackPressedDispatcher? = null

    private lateinit var viewModel: PlayerViewModel

    private fun show(
        store: MemorySettingsStore = MemorySettingsStore(),
        sessions: WatchSessions = quietSessions,
        answers: FakeResolver = FakeResolver(MasterResult.Ready("https://usher/luna.m3u8")),
        follows: FakeFollows = FakeFollows(),
        recordings: FakeRecordings = FakeRecordings(Recording.None),
        beside: @Composable () -> Unit = {},
    ): MutableState<Boolean> {
        val shown = mutableStateOf(true)
        val viewModel = PlayerViewModel(
            SavedStateHandle(mapOf("login" to "luna", "zap" to list.encode())), answers,
            StreamInfoSource { watchedStream }, player, store, ChatEventSource { emptyFlow() }, ChatHistorySource { emptyList() }, noEmotes(),
            BadgeSource { emptyList() }, recordings, AdLog { _, _ -> }, sessions, follows, PendingFollows(), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        ).also { this.viewModel = it }
        compose.setContent {
            back = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
            KeyInput()
            beside()
            XtraTvTheme {
                if (shown.value) PlayerScreen(onLeave = { leaves++ }, onChannel = {}, onZap = { zaps += it }, viewModel = viewModel)
            }
        }
        compose.waitForIdle()
        return shown
    }

    /** Info -> Channel takes the screen out of composition, Back brings it in again: the stream must play again. */
    @Test
    fun backFromAnotherScreenPlaysAgain() {
        val ready = MasterResult.Ready("https://usher/luna.m3u8")
        val shown = show(answers = FakeResolver(ready, ready))
        assertEquals(1, player.played.size)
        shown.value = false
        compose.waitForIdle()
        shown.value = true
        compose.waitForIdle()
        assertEquals(2, player.played.size)
    }

    /** Andrian: "sennò si rischia di cambiare stream per sbaglio". */
    @Test
    fun hiddenControlsLeftAndRightDoNotZap() {
        show()
        compose.onNodeWithContentDescription("Next stream: zoe").assertDoesNotExist()
        compose.press(Key.DirectionRight)
        compose.onNodeWithContentDescription("Next stream: zoe").assertExists()
        compose.press(Key.DirectionRight)
        compose.press(Key.DirectionLeft)
        assertTrue("only the controls were shown", zaps.isEmpty())
    }

    @Test
    fun anArrowOpensItsStream() {
        show()
        compose.press(Key.DirectionCenter)
        compose.press(Key.DirectionUp)
        compose.press(Key.DirectionCenter)
        assertEquals(listOf("zoe"), zaps.map { it.login })
    }

    @Test
    fun backLeavesThePlayer() {
        show()
        compose.press(Key.Back)
        assertEquals(1, leaves)
    }

    @Test
    fun okOnHiddenControlsShowsThem() {
        show()
        compose.onNodeWithContentDescription("Chat").assertDoesNotExist()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Chat").assertExists()
    }

    /** A key while the controls show starts their 5 seconds again. */
    @Test
    fun aKeyWhileTheControlsShowKeepsThemUp() {
        show()
        compose.press(Key.DirectionCenter)
        compose.mainClock.advanceTimeBy(4_000)
        compose.press(Key.DirectionRight)
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Chat").assertExists()
    }

    /** Untouched, the controls hide after 5 seconds, and OK brings them back. */
    @Test
    fun theControlsHideOnTheirOwn() {
        show()
        compose.press(Key.DirectionCenter)
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Chat").assertExists()
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Chat").assertDoesNotExist()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Chat").assertExists()
    }

    /** Offline, the D-pad and OK go to the end screen's buttons, not to the hidden controls. */
    @Test
    fun keysGoToTheEndScreen() {
        show(answers = FakeResolver(MasterResult.Offline))
        compose.onNodeWithContentDescription("Next stream: zoe").assertIsFocused()
        compose.press(Key.DirectionLeft)
        compose.onNodeWithContentDescription("Previous stream: anna").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(listOf("anna"), zaps.map { it.login })
    }

    /** The next stream is highlighted: the first OK opens it. */
    @Test
    fun okOnAnEndedStreamOpensTheNextAtOnce() {
        show(answers = FakeResolver(MasterResult.Offline))
        compose.onNodeWithContentDescription("Next stream: zoe").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(listOf("zoe"), zaps.map { it.login })
    }

    /** It ends while the controls show: when their time is up, the choice must still be highlighted. */
    @Test
    fun theEndedScreenKeepsTheFocus() {
        show(answers = FakeResolver(MasterResult.Ready("https://usher/luna.m3u8"), MasterResult.Offline))
        compose.press(Key.DirectionCenter)
        compose.runOnIdle { player.ended.tryEmit(Unit) }
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Next stream: zoe").assertIsFocused()
        compose.mainClock.advanceTimeBy(7_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Next stream: zoe").assertIsFocused()
    }

    private val hermes = FakeHermes()
    private val points = FakePoints()

    /** Signed in, listening to [hermes]. */
    private val watching = WatchSessions { stream, playing, scope ->
        WatchSession(
            stream, WatchPeople(signedInPerson), WatchTokens(), hermes, FakeReporter(), points, FakePredictions(),
            WatchClock(), playing, scope, now = { 0L }, elapsed = { 0L },
        )
    }

    private fun poll(id: String, status: PollStatus = PollStatus.Active) =
        HermesEvent.PollUpdate(Poll(id, "42", "Question $id", listOf(PollChoice("a", "Chess", 3)), status, null))

    private fun says(event: HermesEvent) {
        compose.runOnIdle { hermes.events.tryEmit(event) }
        compose.waitForIdle()
    }

    @Test
    fun noCardsWithTheChatHidden() {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.shown, false) }
        show(store, watching)
        says(poll("p1"))
        compose.onNodeWithText("Question p1").assertDoesNotExist()
        runBlocking { store.set(ChatSettings.shown, true) }
        compose.waitForIdle()
        says(poll("p1"))
        compose.onNodeWithText("Question p1").assertExists()
    }

    @Test
    fun theBonusChipShows() {
        show(sessions = watching)
        says(HermesEvent.ClaimAvailable("c1", "42", "7"))
        compose.onNodeWithContentDescription("+50 channel points").assertExists()
    }

    /** From the arrows Right reaches the card; collapsing keeps the focus on the button; closing gives it back to the controls. */
    @Test
    fun theRemoteCollapsesAndClosesTheCard() {
        show(sessions = watching)
        says(poll("p1"))
        compose.onNodeWithContentDescription("Poll: collapse").assertDoesNotExist()
        compose.press(Key.DirectionCenter)
        compose.press(Key.DirectionUp)
        compose.press(Key.DirectionRight)
        compose.onNodeWithContentDescription("Poll: collapse").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Question p1").assertDoesNotExist()
        compose.onNodeWithContentDescription("Poll: expand").assertIsFocused()
        compose.press(Key.DirectionRight)
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Chess 100%").assertDoesNotExist()
        compose.onNodeWithContentDescription("Chat").assertIsFocused()

        says(poll("p1", PollStatus.Completed))
        compose.onNodeWithText("Question p1").assertDoesNotExist()
        says(poll("p2"))
        compose.onNodeWithText("Question p2").assertExists()
    }

    @Test
    fun aCardThatGoesWhileFocusedGivesTheFocusBack() {
        show(sessions = watching)
        says(poll("p1"))
        compose.press(Key.DirectionCenter)
        compose.press(Key.DirectionUp)
        compose.press(Key.DirectionRight)
        says(poll("p1", PollStatus.Archived))
        compose.onNodeWithContentDescription("Chat").assertIsFocused()
    }

    /** The chat's lines end under the card instead of showing cut in half behind it, and get the space back after. */
    @Test
    fun theChatStaysBelowTheCard() {
        show(sessions = watching)
        val top = compose.onNodeWithTag("chat-lines").getUnclippedBoundsInRoot().top
        says(poll("p1"))
        val card = compose.onNodeWithTag("live-cards").getUnclippedBoundsInRoot()
        assertTrue(compose.onNodeWithTag("chat-lines").getUnclippedBoundsInRoot().top >= card.bottom)
        says(poll("p1", PollStatus.Archived))
        assertEquals(top, compose.onNodeWithTag("chat-lines").getUnclippedBoundsInRoot().top)
    }

    /** The controls show, and the heart (described as [label]) has the focus. */
    private fun onTheHeart(label: String) {
        compose.press(Key.DirectionCenter)
        compose.onNodeWithContentDescription(label).requestFocus()
        compose.waitForIdle()
    }

    private val followed = FollowStatus("42", own = false, followed = true)

    /** A quick double press on the heart: one follow, and no question while Twitch answers it. */
    @Test
    fun aPressWhileTheHeartWorksOpensNothing() {
        val follows = FakeFollows(answer = { awaitCancellation() })
        show(follows = follows)
        onTheHeart("Follow")
        compose.press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Following").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        assertEquals(listOf("follow 42"), follows.asked.filterNot { it.startsWith("status") })
    }

    /** The red heart asks first; confirming unfollows and closes the question, and the player stays. */
    @Test
    fun theHeartAsksThenUnfollows() {
        val follows = FakeFollows(followed)
        show(follows = follows)
        onTheHeart("Following")
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertExists()
        compose.onNodeWithText("Cancel").assertIsFocused()
        assertEquals(emptyList<String>(), follows.asked.filterNot { it.startsWith("status") })
        compose.press(Key.DirectionRight)
        compose.onNodeWithText("Unfollow").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        assertEquals(listOf("unfollow 42"), follows.asked.filterNot { it.startsWith("status") })
        assertEquals(0, leaves)
    }

    /** Back from the question closes it, unfollows nothing, and stays on the stream. */
    @Test
    fun backFromTheQuestionClosesIt() {
        val follows = FakeFollows(followed)
        show(follows = follows)
        onTheHeart("Following")
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertExists()
        compose.press(Key.Back)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Following").assertExists()
        assertEquals(emptyList<String>(), follows.asked.filterNot { it.startsWith("status") })
        assertEquals(0, leaves)
    }

    /** With no arrow to go through, from the pill: Chat, Quality, Info, the heart, then the card. */
    @Test
    fun rightFromThePillReachesTheCard() {
        show(sessions = watching)
        says(poll("p1"))
        compose.press(Key.DirectionCenter)
        repeat(4) { compose.press(Key.DirectionRight) }
        compose.onNodeWithContentDescription("Poll: collapse").assertIsFocused()
    }

    /** driftwave's raid, its countdown far from over by the TV's clock (and the session's clock, at 0, never ends the card). */
    private val raid = HermesEvent.RaidUpdate(
        Raid("r1", "9", "driftwave", "driftwave", null, "Forza Horizon 5", 1_100, createdAtSec = System.currentTimeMillis() / 1_000 + 60, forceSeconds = 90, jitterSeconds = 0),
    )

    private fun card() = compose.onNodeWithTag("raid-card").getUnclippedBoundsInRoot()

    /** At the top of the chat column, where a poll would be (the column is 240 dp wide, 16 inside it, 14 from the top); the lines below it. */
    @Test
    fun theRaidCardShowsInTheChatColumn() {
        show(sessions = watching)
        says(raid)
        val card = card()
        assertEquals(736f, card.left.value, 1f)
        assertEquals(944f, card.right.value, 1f)
        assertEquals(14f, card.top.value, 1f)
        assertTrue(compose.onNodeWithTag("chat-lines").getUnclippedBoundsInRoot().top >= card.bottom)
        compose.onNodeWithText("Stay here").assertExists()
    }

    /** The chat hidden: the same card in the same corner over the video, 28 dp (the mockup's 56 px) from the top and the right. */
    @Test
    fun theRaidCardShowsWithTheChatHidden() {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.shown, false) }
        show(store, watching)
        says(raid)
        val card = card()
        assertEquals(932f, card.right.value, 1f)
        assertEquals(28f, card.top.value, 1f)
        assertEquals(208f, (card.right - card.left).value, 1f)
    }

    /** The controls hidden, Stay here is drawn focused: OK presses it, the card goes, the stream plays on and no control shows. */
    @Test
    fun okOnHiddenControlsStaysHere() {
        show(sessions = watching)
        says(raid)
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        compose.onNodeWithContentDescription("Chat").assertDoesNotExist()
        assertTrue(zaps.isEmpty())
        assertEquals(0, leaves)
    }

    /** Back while the card shows, with the controls hidden or shown, answers it: the card goes and the player stays. */
    @Test
    fun backWhileTheRaidCardShowsStaysAndDoesNotLeave() {
        show(sessions = watching)
        says(raid)
        compose.press(Key.Back)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertEquals(0, leaves)

        says(raid.copy(raid = raid.raid.copy(id = "r2")))
        compose.press(Key.DirectionRight)
        compose.onNodeWithContentDescription("Chat").assertExists()
        compose.press(Key.Back)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertEquals(0, leaves)
        compose.press(Key.Back)
        assertEquals("with no card, Back leaves again", 1, leaves)
    }

    /** The system's Back, when no node has the focus to see the key (one that had it went away, as a poll that closed), answers the card too. */
    @Test
    fun theSystemsBackAnswersTheRaidCardToo() {
        show(sessions = watching)
        says(raid)
        compose.runOnIdle { back!!.onBackPressed() }
        compose.waitForIdle()
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertEquals(0, leaves)
    }

    /** Under the "Skipping an ad" cover the card can't be seen: OK shows the controls and leaves the raid be, and Back leaves. */
    @Test
    fun aCardUnderTheAdCoverAnswersNothing() {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.shown, false) }
        show(store, watching)
        says(raid)
        compose.runOnIdle { player.adState.value = AdState.Waiting }
        compose.waitForIdle()
        compose.onNodeWithText("Skipping an ad").assertExists()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Chat").assertExists()
        compose.onNodeWithTag("raid-card").assertExists()
        compose.press(Key.Back)
        compose.onNodeWithTag("raid-card").assertExists()
        assertEquals(1, leaves)
    }

    /** Under the cover, with the controls shown, Stay here can't be reached: nothing unseen is pressed. */
    @Test
    fun stayHereTakesNoFocusUnderTheAdCover() {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.shown, false) }
        show(store, watching)
        says(raid)
        compose.runOnIdle { player.adState.value = AdState.Waiting }
        compose.waitForIdle()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("raid-stay").requestFocus()
        compose.waitForIdle()
        compose.onNodeWithTag("raid-stay").assertIsNotFocused()
    }

    /** A raid comes while a panel is open: OK and Back stay with the panel (OK there hides the chat); once it closes, Back answers the card. */
    @Test
    fun aPanelKeepsTheKeysWhileARaidCounts() {
        val store = MemorySettingsStore()
        show(store, watching)
        compose.press(Key.DirectionCenter)
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("setting-chat.shown").assertExists()
        says(raid)
        compose.onNodeWithTag("raid-card").assertExists()
        compose.press(Key.DirectionCenter)
        assertEquals(false, runBlocking { store.flow(ChatSettings.shown).first() })
        compose.onNodeWithTag("raid-card").assertExists()
        compose.press(Key.Back)
        compose.onNodeWithTag("setting-chat.shown").assertDoesNotExist()
        compose.onNodeWithTag("raid-card").assertExists()
        compose.press(Key.Back)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertEquals(0, leaves)
    }

    /** With the controls shown, Stay here is reached as a poll's buttons are: from the pill, past the heart. */
    @Test
    fun rightFromThePillReachesStayHere() {
        show(sessions = watching)
        says(raid)
        compose.press(Key.DirectionRight)
        repeat(4) { compose.press(Key.DirectionRight) }
        compose.onNodeWithTag("raid-stay").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertEquals(0, leaves)
    }

    /** Signed in, listening to [hermes]; a raid that goes waits its whole jitter (600 s), so its card stays on "going now". */
    private val slowRaids = WatchSessions { stream, playing, scope ->
        WatchSession(
            stream, WatchPeople(signedInPerson), WatchTokens(), hermes, FakeReporter(), FakePoints(), FakePredictions(),
            WatchClock(), playing, scope, now = { 0L }, elapsed = { 0L }, raids = RaidWatch(scope, nowMs = { 0L }, random = { it - 1 }),
        )
    }

    /** With the controls shown, the card takes the focus when it comes, once: not at each second of its countdown, nor when it goes now. */
    @Test
    fun aRaidThatComesWithTheControlsShownTakesTheFocus() {
        show(sessions = slowRaids)
        compose.press(Key.DirectionRight)
        compose.onNodeWithContentDescription("Chat").assertIsFocused()
        says(raid)
        compose.onNodeWithTag("raid-stay").assertIsFocused()

        compose.onNodeWithContentDescription("Chat").requestFocus()
        compose.mainClock.advanceTimeBy(1_500)
        says(HermesEvent.RaidGo(raid.raid.copy(jitterSeconds = 600)))
        compose.onNodeWithText("Raid · going now").assertExists()
        compose.onNodeWithContentDescription("Chat").assertIsFocused()

        compose.onNodeWithTag("raid-stay").requestFocus()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertTrue(zaps.isEmpty())
        assertEquals(0, leaves)
    }

    /** Spec 16.5: with the chat over the video on the left, "+50 Channel points" springs in past the column, not over it. */
    @Test
    fun thePointsBurstStaysOffAChatOverTheVideoOnTheLeft() {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.side, ChatSide.Left) }
        show(store, watching)
        says(HermesEvent.ClaimAvailable("c1", "42", "7"))
        for (position in listOf(ChatPosition.OverSolid, ChatPosition.OverSeeThrough, ChatPosition.Beside)) {
            runBlocking { store.set(ChatSettings.position, position) }
            compose.waitForIdle()
            val chat = compose.onNodeWithTag("chat-lines").getUnclippedBoundsInRoot()
            val burst = compose.onNodeWithTag("points-burst", useUnmergedTree = true).getUnclippedBoundsInRoot()
            val pill = compose.onNodeWithTag("points-pill", useUnmergedTree = true).getUnclippedBoundsInRoot()
            assertTrue("$position: the burst ${burst.left} starts past the column's edge ${chat.right}", burst.left >= chat.right)
            assertTrue("$position: so does the pill", pill.left >= chat.right)
        }
    }

    /** The bar's shape, as the wave says it ([Waving]). */
    private fun barWaves(): Boolean =
        compose.onNode(SemanticsMatcher.keyIsDefined(Waving), useUnmergedTree = true).fetchSemanticsNode().config[Waving]

    /** Design rule 2: a wave while the video plays; waiting for data (buffering), a straight line, as when paused. */
    @Test
    fun theBarIsStraightWhileTheVideoWaits() {
        show()
        compose.press(Key.DirectionCenter)
        assertTrue("playing: a wave", barWaves())
        compose.runOnIdle { player.moving.value = false }
        compose.waitForIdle()
        assertFalse("waiting: a straight line", barWaves())
    }

    /** Beside the chat the video is centred in the screen at every chat width; the bar's row (at 932) may lie on its last rows, on the scrim. */
    @Test
    fun besideTheChatTheVideoIsCentred() {
        val store = MemorySettingsStore()
        show(store)
        compose.press(Key.DirectionCenter)
        for (width in ChatWidth.entries) {
            runBlocking { store.set(ChatSettings.width, width) }
            compose.waitForIdle()
            val video = compose.onNodeWithTag("player-video").getUnclippedBoundsInRoot()
            assertEquals("$width: the band above the video is as high as the one below", 540f - video.bottom.value, video.top.value, 1f)
        }
    }

    /** Beside the chat, the title row stays in the band above the video, whatever the chat's width: it ends at or above the video's top. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun besideTheChatTheTitleRowLeavesTheVideosFirstRows() {
        val store = MemorySettingsStore()
        show(store)
        compose.press(Key.DirectionCenter)
        for (width in ChatWidth.entries) {
            runBlocking { store.set(ChatSettings.width, width) }
            compose.waitForIdle()
            val video = compose.onNodeWithTag("player-video").getUnclippedBoundsInRoot()
            val title = compose.onNodeWithTag("title-row").getUnclippedBoundsInRoot()
            assertTrue("$width: the title row ends at ${title.bottom}, at or above the video's top ${video.top}", title.bottom <= video.top)
        }
    }

    /** The ad chips stand where the title row does, at 44, beside every chat width. */
    @Test
    fun theAdChipsStandAt44BesideEveryChat() {
        val store = MemorySettingsStore()
        show(store)
        compose.press(Key.DirectionCenter)
        compose.runOnIdle { player.adState.value = AdState.AlternateSource("embed", 720) }
        for (width in ChatWidth.entries) {
            runBlocking { store.set(ChatSettings.width, width) }
            compose.waitForIdle()
            assertEquals("$width", 44.px.value, compose.onNodeWithTag("overlay-chip").getUnclippedBoundsInRoot().top.value, 0.51f)
        }
    }

    /** Spec 16.5: Back to live that can't open the live says so, and the recording plays on. */
    @Test
    fun theScreenSaysWhenBackToLiveFails() {
        val ready = MasterResult.Ready("https://usher/luna.m3u8")
        show(answers = FakeResolver(ready, MasterResult.Failed(RuntimeException("usher"))), recordings = FakeRecordings(Recording.Readable("2958400574", "rec")))
        compose.press(Key.DirectionCenter)
        compose.runOnIdle { viewModel.rewind(10_000) }
        compose.waitForIdle()
        compose.onNodeWithText("Back to live").requestFocus()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Can’t go back to live right now").assertExists()
        compose.onNodeWithText("Back to live").assertExists()
    }

    /** Spec 16.5: after the question, whatever the answer (Cancel, Back, Unfollow), the heart has the focus again, not Chat. */
    @Test
    fun afterTheUnfollowQuestionTheFocusGoesBackToTheHeart() {
        show(follows = FakeFollows(followed))
        onTheHeart("Following")
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Cancel").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Following").assertIsFocused()

        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertExists()
        compose.press(Key.Back)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Following").assertIsFocused()

        compose.press(Key.DirectionCenter)
        compose.press(Key.DirectionRight)
        compose.onNodeWithText("Unfollow").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        compose.onNodeWithContentDescription("Follow").assertIsFocused()
    }

    /** A raid that came while a panel was open takes the focus when the panel closes: OK then stays here. */
    @Test
    fun closingAPanelGivesStayHereTheFocus() {
        show(sessions = slowRaids)
        compose.press(Key.DirectionCenter)
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("setting-chat.shown").assertExists()
        says(raid)
        compose.onNodeWithTag("raid-stay").assertIsNotFocused()
        compose.press(Key.Back)
        compose.onNodeWithTag("setting-chat.shown").assertDoesNotExist()
        compose.onNodeWithTag("raid-stay").assertIsFocused()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithTag("raid-card").assertDoesNotExist()
        assertTrue(zaps.isEmpty())
        assertEquals(0, leaves)
    }

    /** The screen's start asks Twitch again whether this person follows the channel (it may have changed on the channel's page): once with the page's own first question. */
    @Test
    fun theScreenStartRefreshesFollow() {
        val follows = FakeFollows()
        show(follows = follows)
        assertEquals(2, follows.asked.count { it == "status luna" })
    }

    /** Nothing plays on the end screen: no chip speaks of an ad skipped. */
    @Test
    fun noAdChipOnceTheStreamHasEnded() {
        show(answers = FakeResolver(MasterResult.Offline))
        compose.runOnIdle { player.adState.value = AdState.AlternateSource("embed", 720) }
        compose.waitForIdle()
        compose.onNodeWithTag("overlay-chip").assertDoesNotExist()
    }

    /** The end screen takes the place of an open panel: the first Back leaves. */
    @Test
    fun backLeavesTheEndScreenEvenWithAPanelLeftOpen() {
        show(answers = FakeResolver(MasterResult.Ready("https://usher/luna.m3u8"), MasterResult.Offline))
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Chat").requestFocus()
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Position").assertExists()
        compose.runOnIdle { player.ended.tryEmit(Unit) }
        compose.waitForIdle()
        compose.press(Key.Back)
        assertEquals(1, leaves)
    }

    /** The TV's screen-off timeout must not blank a video nobody touches; nothing else is kept lit on an OLED. */
    @Test
    fun theTvStaysAwakeOnlyForAVideoThatPlays() {
        lateinit var view: android.view.View
        show(answers = FakeResolver(MasterResult.Ready("https://usher/luna.m3u8"), MasterResult.Offline)) { view = androidx.compose.ui.platform.LocalView.current }
        assertTrue("playing", view.keepScreenOn)
        compose.runOnIdle { player.moving.value = false }
        compose.waitForIdle()
        assertTrue("waiting for data", view.keepScreenOn)
        compose.runOnIdle { player.pause(true) }
        compose.waitForIdle()
        assertFalse("paused", view.keepScreenOn)
        compose.runOnIdle { player.pause(false) }
        compose.waitForIdle()
        assertTrue("playing again", view.keepScreenOn)
        compose.runOnIdle { player.ended.tryEmit(Unit) }
        compose.waitForIdle()
        assertFalse("ended", view.keepScreenOn)
    }

    /** With a list to go on through, Try again still has the focus: OK opens the stream again. */
    @Test
    fun okOnTheErrorScreenTriesAgain() {
        show(answers = FakeResolver(MasterResult.Failed(RuntimeException("no network")), MasterResult.Ready("https://usher/luna.m3u8")))
        compose.onNodeWithText("Can’t open this stream").assertExists()
        compose.press(Key.DirectionCenter)
        assertEquals(1, player.played.size)
        compose.onNodeWithText("Can’t open this stream").assertDoesNotExist()
        assertTrue("no arrow pressed", zaps.isEmpty())
    }

    /** Controls the remote reaches are seen: over the ad cover, not under it. */
    @Test
    fun theControlsShowOverTheAdCover() {
        val store = MemorySettingsStore()
        runBlocking { store.set(ChatSettings.shown, false) }
        show(store)
        compose.runOnIdle { player.adState.value = AdState.Waiting }
        compose.waitForIdle()
        compose.press(Key.DirectionCenter)
        // Compose lists the nodes in the order it draws them.
        val tags = compose.onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.TestTag), useUnmergedTree = true)
            .fetchSemanticsNodes().map { it.config[SemanticsProperties.TestTag] }
        val cover = tags.indexOf("ad-cover")
        assertTrue("$tags", cover >= 0 && cover < tags.indexOf("controls-layer"))
    }

    /** The bar's time and the wait before the controls hide move at every tick: the bar draws the first, nothing the second. */
    @Test
    fun aTickDrawsTheBarAndNotTheWholeScreen() {
        compose.mainClock.autoAdvance = true
        show()
        compose.press(Key.DirectionCenter)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
        val before = player.composed
        repeat(4) {
            player.position += 1_000
            compose.mainClock.advanceTimeBy(1_000)
        }
        assertEquals("the screen was drawn again", before, player.composed)
    }
}
