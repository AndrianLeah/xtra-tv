package io.github.andrianleah.xtratv.feature.player.vod

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.chat.EmoteCatalog
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.BadgeSource
import io.github.andrianleah.xtratv.core.twitch.Chapter
import io.github.andrianleah.xtratv.core.twitch.ChapterSource
import io.github.andrianleah.xtratv.core.twitch.StoryboardSource
import io.github.andrianleah.xtratv.core.twitch.VideoDetails
import io.github.andrianleah.xtratv.core.twitch.VideoDetailsSource
import io.github.andrianleah.xtratv.core.twitch.VodCommentsSource
import io.github.andrianleah.xtratv.core.twitch.VodResolver
import io.github.andrianleah.xtratv.core.twitch.VodResult
import io.github.andrianleah.xtratv.feature.player.FakeHistory
import io.github.andrianleah.xtratv.feature.player.FakePlayer
import io.github.andrianleah.xtratv.feature.player.WatchPeople
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.ui.test.SemanticsMatcher
import io.github.andrianleah.xtratv.core.designsystem.Waving
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import io.github.andrianleah.xtratv.feature.player.chat.ChatSettings
import io.github.andrianleah.xtratv.feature.player.chat.ChatWidth
import kotlinx.coroutines.runBlocking
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithTag

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class VodScreenTest {
    @get:Rule val compose = createComposeRule()

    /**
     * The video ends while the controls show; when they hide 5 s later, focus must stay on the end screen's button
     * (on the emulator it went back to the screen, with no button focused).
     */
    @Test
    fun theEndScreenKeepsItsFocusWhenTheControlsHide() {
        val player = FakePlayer().apply { duration = 3_600_000 }
        val details = VideoDetails(Video("1", "Day 2", 3_600, null, 18_000, null, "luna", "Luna"), "", null, null, null)
        val vm = VodViewModel(
            SavedStateHandle(mapOf("videoId" to "1", "login" to "luna")), VodResolver { VodResult.Ready("https://usher.test/vod/1.m3u8") },
            VideoDetailsSource { details }, StoryboardSource { null },
            PositionSync(
                object : ResumePositions {
                    override suspend fun get(videoId: String): Long? = null
                    override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
                },
                FakeHistory(), WatchPeople(null),
            ),
            player, MemorySettingsStore(), VodCommentsSource { _, _ -> emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() }, ChapterSource { emptyList() },
        )
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { VodScreen(onLeave = {}, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()

        player.position = 3_600_000
        player.ended.tryEmit(Unit)
        compose.mainClock.advanceTimeBy(7_000)
        compose.waitForIdle()

        compose.onNodeWithText("Back to Luna").assertIsFocused()
    }

    private val day2 = VideoDetails(Video("1", "Day 2", 3_600, null, 18_000, null, "luna", "Luna"), "", null, null, null)
    private var leaves = 0

    /** The past broadcast "Day 2" of luna, playing on [player]; [saved] is where it was left last time. */
    private fun show(player: FakePlayer = FakePlayer().apply { duration = 3_600_000 }, saved: Long? = null, chapters: List<Chapter> = emptyList(), store: MemorySettingsStore = MemorySettingsStore()): FakePlayer {
        val vm = VodViewModel(
            SavedStateHandle(mapOf("videoId" to "1", "login" to "luna")), VodResolver { VodResult.Ready("https://usher.test/vod/1.m3u8") },
            VideoDetailsSource { day2 }, StoryboardSource { null },
            PositionSync(
                object : ResumePositions {
                    override suspend fun get(videoId: String): Long? = saved
                    override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
                },
                FakeHistory(), WatchPeople(null),
            ),
            player, store, VodCommentsSource { _, _ -> emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() }, ChapterSource { chapters },
        )
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { VodScreen(onLeave = { leaves++ }, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        return player
    }

    /** A load that fails shows Try again, focused: OK loads it again, and it plays. */
    @Test
    fun aFailedPastBroadcastOffersTryAgain() {
        var answers = 0
        val player = FakePlayer().apply { duration = 3_600_000 }
        val vm = VodViewModel(
            SavedStateHandle(mapOf("videoId" to "1", "login" to "luna")),
            VodResolver { if (answers++ == 0) VodResult.Failed(java.io.IOException("offline")) else VodResult.Ready("https://usher.test/vod/1.m3u8") },
            VideoDetailsSource { day2 }, StoryboardSource { null },
            PositionSync(
                object : ResumePositions {
                    override suspend fun get(videoId: String): Long? = null
                    override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
                },
                FakeHistory(), WatchPeople(null),
            ),
            player, MemorySettingsStore(), VodCommentsSource { _, _ -> emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() }, ChapterSource { emptyList() },
        )
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { VodScreen(onLeave = { leaves++ }, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Try again").assertIsFocused()
        assertEquals(0, player.vods.size)

        press(Key.DirectionCenter)
        assertEquals(1, player.vods.size)
        compose.onNodeWithText("Try again").assertDoesNotExist()
        assertEquals(0, leaves)
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun backLeavesThePastBroadcast() {
        show()
        press(Key.Back)
        assertEquals(1, leaves)
    }

    @Test
    fun okOnHiddenControlsShowsThem() {
        show()
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    @Test
    fun dpadOnHiddenControlsShowsThem() {
        show()
        press(Key.DirectionDown)
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    /** A key while the controls show starts their 5 seconds again. */
    @Test
    fun aKeyWhileTheControlsShowKeepsThemUp() {
        show()
        press(Key.DirectionCenter)
        compose.mainClock.advanceTimeBy(4_000)
        press(Key.DirectionDown)
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    /** Untouched, the controls hide after 5 seconds, and OK brings them back. */
    @Test
    fun theControlsHideOnTheirOwn() {
        show()
        press(Key.DirectionCenter)
        compose.mainClock.advanceTimeBy(4_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause").assertExists()
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    /** Paused, the controls stay however long nobody touches the remote; playing again, they hide after their 5 seconds. */
    @Test
    fun theControlsStayWhilePaused() {
        val player = show()
        press(Key.DirectionCenter)
        player.pause(true)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Play").assertExists()
        player.pause(false)
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(5_500)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
    }

    /** While Right is held on the seek bar (a seek target shows), the controls stay; let go, they hide after their 5 seconds. */
    @Test
    fun theControlsStayWhileSeeking() {
        show()
        press(Key.DirectionCenter)
        compose.onRoot().performKeyInput { keyDown(Key.DirectionRight) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(6_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause").assertExists()
        compose.onRoot().performKeyInput { keyUp(Key.DirectionRight) }
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(5_500)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
    }

    /** While the controls show, the time follows the video every half second. */
    @Test
    fun theTimeFollowsTheVideoWhileTheControlsShow() {
        val player = show()
        player.position = 754_000
        press(Key.DirectionCenter)
        compose.onNodeWithText("12:34").assertExists()
        player.position = 755_000
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onNodeWithText("12:35").assertExists()
    }

    /**
     * At the end, the D-pad and OK go to the end screen's buttons, not to the hidden controls; once it plays again, OK
     * shows the controls.
     */
    @Test
    fun keysGoToTheEndScreen() {
        val player = show()
        player.position = 3_600_000
        player.ended.tryEmit(Unit)
        compose.waitForIdle()
        compose.onNodeWithText("Back to Luna").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithText("Watch again").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(2, player.vods.size)
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    /** The question where to start takes the D-pad and OK the same way, and gives them back once the video plays. */
    @Test
    fun keysGoToTheResumePrompt() {
        val player = show(saved = 600_000)
        compose.onNodeWithText("Resume").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithText("Start over").assertIsFocused()
        press(Key.DirectionLeft)
        compose.onNodeWithText("Resume").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(600_000, player.position)
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

    /** Info -> Channel takes the screen out of composition, Back brings it in again: the video plays again. */
    @Test
    fun backFromAnotherScreenPlaysAgain() {
        val player = FakePlayer().apply { duration = 3_600_000 }
        val details = VideoDetails(Video("1", "Day 2", 3_600, null, 18_000, null, "luna", "Luna"), "", null, null, null)
        val vm = VodViewModel(
            SavedStateHandle(mapOf("videoId" to "1", "login" to "luna")), VodResolver { VodResult.Ready("https://usher.test/vod/1.m3u8") },
            VideoDetailsSource { details }, StoryboardSource { null },
            PositionSync(
                object : ResumePositions {
                    override suspend fun get(videoId: String): Long? = null
                    override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
                },
                FakeHistory(), WatchPeople(null),
            ),
            player, MemorySettingsStore(), VodCommentsSource { _, _ -> emptyList() }, EmoteCatalog(emptySet()), BadgeSource { emptyList() }, ChapterSource { emptyList() },
        )
        val shown = mutableStateOf(true)
        compose.setContent {
            XtraTvTheme { if (shown.value) VodScreen(onLeave = {}, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        assertEquals(1, player.vods.size)
        shown.value = false
        compose.waitForIdle()
        shown.value = true
        compose.waitForIdle()
        assertEquals(2, player.vods.size)
    }

    /** Speed opens its panel, a pick sets the speed and closes the panel, and the button reads it. */
    @Test
    fun speedButtonOpensThePanelAndPicksASpeed() {
        val player = show()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Speed").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("1.5×").performClick()
        compose.waitForIdle()
        assertEquals(1.5f, player.speed.value, 0f)
        compose.onNodeWithText("1.25×").assertDoesNotExist()
        compose.onNodeWithContentDescription("Speed").assertTextEquals("1.5×")
    }

    private val chapters = listOf(
        Chapter("Just Chatting", 0, 7_510_000, null),
        Chapter("Elden Ring", 7_510_000, 3_710_000, null),
        Chapter("Art", 11_220_000, 3_908_000, null),
    )

    @Test
    fun noChaptersNoButton() {
        show()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Chapters").assertDoesNotExist()
        compose.onNodeWithContentDescription("Info").assertExists()
    }

    /** The panel opens with the focus on the chapter playing, which reads "Now · from …". */
    @Test
    fun chaptersButtonOpensThePanelOnThePlayingOne() {
        val player = show(FakePlayer().apply { duration = 15_128_000 }, chapters = chapters)
        player.position = 8_000_000
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Chapters").assertTextEquals("Chapters")
        compose.onNodeWithContentDescription("Chapters").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Elden Ring").assertIsFocused()
        compose.onNodeWithText("Now · from 2:05:10 · 1 h 01 min").assertExists()
        compose.onNodeWithText("from 0:00 · 2 h 05 min").assertExists()
        compose.onNodeWithText("from 3:07:00 · 1 h 05 min").assertExists()
    }

    @Test
    fun pickingAChapterSeeksToItsStartAndCloses() {
        val player = show(FakePlayer().apply { duration = 15_128_000 }, chapters = chapters)
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Chapters").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Art").performClick()
        compose.waitForIdle()
        assertEquals(11_220_000L, player.position)
        compose.onNodeWithText("Elden Ring").assertDoesNotExist()
    }

    /** Design rule 2: the past broadcast's bar is a wave while it plays; waiting for data (buffering), a straight line, as when paused. */
    @Test
    fun theBarIsStraightWhileTheVideoWaits() {
        val player = show()
        press(Key.DirectionCenter)
        assertTrue("playing: a wave", barWaves())
        compose.runOnIdle { player.moving.value = false }
        compose.waitForIdle()
        assertFalse("waiting: a straight line", barWaves())
    }

    /** Beside the chat, the title row stays in the band above the video, whatever the chat's width: nothing lies over the video. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun besideTheChatTheTitleRowLeavesTheVideosFirstRows() {
        val store = MemorySettingsStore()
        show(store = store)
        press(Key.DirectionCenter)
        for (width in ChatWidth.entries) {
            runBlocking { store.set(ChatSettings.width, width) }
            compose.waitForIdle()
            val video = compose.onNodeWithTag("player-video").getUnclippedBoundsInRoot()
            val title = compose.onNodeWithTag("title-row").getUnclippedBoundsInRoot()
            assertTrue("$width: the title row ends at ${title.bottom}, at or above the video's top ${video.top}", title.bottom <= video.top)
        }
    }

    private fun barWaves(): Boolean =
        compose.onNode(SemanticsMatcher.keyIsDefined(Waving), useUnmergedTree = true).fetchSemanticsNode().config[Waving]
}
