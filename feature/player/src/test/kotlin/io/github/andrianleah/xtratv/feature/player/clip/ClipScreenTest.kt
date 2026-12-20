package io.github.andrianleah.xtratv.feature.player.clip

import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.InputMode
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalInputModeManager
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.twitch.ClipPlayback
import io.github.andrianleah.xtratv.core.twitch.ClipPlaybackSource
import io.github.andrianleah.xtratv.feature.player.FakePlayer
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

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ClipScreenTest {
    @get:Rule val compose = createComposeRule()

    /** Info -> Channel takes the screen out of composition, Back brings it in again: the clip plays again. */
    @Test
    fun backFromAnotherScreenPlaysAgain() {
        val player = FakePlayer().apply { duration = 30_000 }
        val playback = ClipPlayback(
            "https://clips.test/a.mp4", Clip("a", "that jump", 30, 8_100, "kairo_tv", null, "2026-12-10T20:00:00Z", "luna", "Luna"), null, null,
        )
        val vm = ClipViewModel(SavedStateHandle(mapOf("slug" to "a", "login" to "luna")), ClipPlaybackSource { playback }, player)
        val shown = mutableStateOf(true)
        compose.setContent {
            XtraTvTheme { if (shown.value) ClipScreen(onLeave = {}, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        assertEquals(1, player.clips.size)
        shown.value = false
        compose.waitForIdle()
        shown.value = true
        compose.waitForIdle()
        assertEquals(2, player.clips.size)
    }

    private var leaves = 0

    /** The clip "that jump", playing on [player]. */
    private fun show(player: FakePlayer = FakePlayer().apply { duration = 30_000 }, clips: (ClipPlayback) -> ClipPlayback = { it }): FakePlayer {
        val playback = ClipPlayback(
            "https://clips.test/a.mp4", Clip("a", "that jump", 30, 8_100, "kairo_tv", null, "2026-12-10T20:00:00Z", "luna", "Luna"), null, null,
        )
        val vm = ClipViewModel(SavedStateHandle(mapOf("slug" to "a", "login" to "luna")), ClipPlaybackSource { clips(playback) }, player)
        compose.setContent {
            val inputMode = LocalInputModeManager.current
            SideEffect { inputMode.requestInputMode(InputMode.Keyboard) }
            XtraTvTheme { ClipScreen(onLeave = { leaves++ }, onChannel = {}, viewModel = vm) }
        }
        compose.waitForIdle()
        return player
    }

    /** A lookup that fails shows Try again, focused: OK looks the clip up again, and it plays. */
    @Test
    fun aFailedClipOffersTryAgain() {
        var answers = 0
        val player = show(clips = { found -> if (answers++ == 0) error("offline") else found })
        compose.waitForIdle()
        compose.onNodeWithText("Try again").assertIsFocused()
        assertEquals(0, player.clips.size)

        press(Key.DirectionCenter)
        assertEquals(1, player.clips.size)
        compose.onNodeWithText("Try again").assertDoesNotExist()
        assertEquals(0, leaves)
    }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun backLeavesTheClip() {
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

    /** While the controls show, the time follows the clip every half second; a seek shows its time at once. */
    @Test
    fun theTimeFollowsTheClipWhileTheControlsShow() {
        val player = show()
        player.position = 12_000
        press(Key.DirectionCenter)
        compose.onNodeWithText("0:12").assertExists()
        player.position = 13_000
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onNodeWithText("0:13").assertExists()
        press(Key.DirectionRight)
        compose.onNodeWithText("0:23").assertExists()
    }

    /**
     * At the end, the D-pad and OK go to the end screen's buttons, not to the hidden controls; once it plays again, OK
     * shows the controls.
     */
    @Test
    fun keysGoToTheEndScreen() {
        val player = show()
        player.position = 30_000
        player.ended.tryEmit(Unit)
        compose.waitForIdle()
        compose.onNodeWithText("Replay").assertIsFocused()
        press(Key.DirectionRight)
        compose.onNodeWithText("Back").assertIsFocused()
        press(Key.DirectionLeft)
        compose.onNodeWithText("Replay").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(2, player.clips.size)
        compose.onNodeWithContentDescription("Pause").assertDoesNotExist()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Pause").assertExists()
    }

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

    @Test
    fun theClipHasSpeedButNoChapters() {
        show()
        press(Key.DirectionCenter)
        compose.onNodeWithContentDescription("Speed").assertExists()
        compose.onNodeWithContentDescription("Info").assertExists()
        compose.onNodeWithContentDescription("Chapters").assertDoesNotExist()
    }

    /** Design rule 2: the clip's bar is a wave while it plays; waiting for data (buffering), a straight line, as when paused. */
    @Test
    fun theBarIsStraightWhileTheVideoWaits() {
        val player = show()
        press(Key.DirectionCenter)
        assertTrue("playing: a wave", barWaves())
        compose.runOnIdle { player.moving.value = false }
        compose.waitForIdle()
        assertFalse("waiting: a straight line", barWaves())
    }

    private fun barWaves(): Boolean =
        compose.onNode(SemanticsMatcher.keyIsDefined(Waving), useUnmergedTree = true).fetchSemanticsNode().config[Waving]

    /** Pause is the size of Speed and Info (80 px, 40 dp here), and the buttons' top is 968 (484 dp). */
    @Test
    fun pauseIsTheSizeOfTheOtherButtons() {
        show()
        press(Key.DirectionCenter)
        val pause = compose.onNodeWithContentDescription("Pause").getUnclippedBoundsInRoot()
        val speed = compose.onNodeWithContentDescription("Speed").getUnclippedBoundsInRoot()
        assertEquals((speed.bottom.value - speed.top.value), (pause.bottom.value - pause.top.value), 0.01f)
        assertEquals(40f, (pause.bottom.value - pause.top.value), 0.01f)
        assertEquals(484f, pause.top.value, 0.51f)
    }
}
