package io.github.andrianleah.xtratv.feature.channel

import org.junit.Assert.assertEquals
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.Video
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class ChannelScreenTest {
    @get:Rule val compose = createComposeRule()

    private val stream = LiveStream("1", "luna", "Luna", null, "title", "Stardew Valley", 4_200, null, null)
    private fun page(live: LiveStream?) = ChannelPage("1", "luna", "Luna", null, null, 182_000, "Cozy farming", live)
    private fun video(id: String) = Video(id, "Video $id", 3_600, "2026-12-11T10:00:00Z", 18_000, null, "luna", "Luna")

    private fun show(state: ChannelState, lastOpened: String? = null) = compose.setContent {
        TvMode {
            XtraTvTheme {
                ChannelContent(state, lastOpened, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {})
            }
        }
    }

    @Test
    fun liveChannelFocusesWatchLive() {
        show(ChannelState("luna", HeaderState.Ready(page(stream)), videos = ListState.Ready(listOf(video("1"), video("2")))))
        compose.waitForIdle()
        compose.onNodeWithText("Watch live").assertIsFocused()
        compose.onNodeWithText("Stardew Valley · 4.2K viewers").assertExists()
    }

    /** A long name leaves less room for what is live, which ends before the button instead of under it. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun theLiveDetailsEndBeforeTheButton() {
        val live = stream.copy(displayName = "Warframe International", category = "Just Chatting")
        show(ChannelState("luna", HeaderState.Ready(page(live).copy(displayName = "Warframe International")), videos = ListState.Empty))
        compose.waitForIdle()
        val details = compose.onNodeWithText("Just Chatting · ", substring = true).getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Guarda la diretta").getUnclippedBoundsInRoot()
        assertTrue("details end at ${details.right}, the button starts at ${button.left}", details.right < button.left)
    }

    @Test
    fun offlineChannelFocusesTheFirstVideo() {
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = ListState.Ready(listOf(video("1"), video("2")))))
        compose.waitForIdle()
        compose.onNodeWithTag("video-1").assertIsFocused()
        compose.onNodeWithText("Watch live").assertDoesNotExist()
    }

    /** Back from a video lands on its card, even on a live channel. */
    @Test
    fun comingBackFocusesTheVideoYouOpened() {
        show(ChannelState("luna", HeaderState.Ready(page(stream)), videos = ListState.Ready(listOf(video("1"), video("2")))), lastOpened = "2")
        compose.waitForIdle()
        compose.onNodeWithTag("video-2").assertIsFocused()
    }

    /**
     * Opened on Watch live, then a video, then Back: the page is restored, not new, and must still land on the video
     * (on the emulator it went back to Watch live, and OK opened the live stream).
     */
    @Test
    fun backFromAVideoLandsOnItAfterStartingOnWatchLive() {
        val restore = StateRestorationTester(compose)
        var lastOpened: String? = null
        val state = ChannelState("luna", HeaderState.Ready(page(stream)), videos = ListState.Ready(listOf(video("1"), video("2"))))
        restore.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(state, lastOpened, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {})
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Watch live").assertIsFocused()

        lastOpened = "2"
        restore.emulateSavedInstanceStateRestore()
        compose.waitForIdle()
        compose.onNodeWithTag("video-2").assertIsFocused()
    }

    /** Review Focus 5. */
    @Test
    fun emptyTabIsNotAnError() {
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = ListState.Empty))
        compose.waitForIdle()
        compose.onNodeWithText("No past broadcasts yet").assertExists()
        compose.onNodeWithText("Try again").assertDoesNotExist()
        compose.onNodeWithTag("tab-0").assertIsFocused()
    }

    @Test
    fun unknownChannelSaysSo() {
        show(ChannelState("luna", HeaderState.Unknown))
        compose.onNodeWithText("No channel called “luna”").assertExists()
    }

    /** The empty, unknown and unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = androidx.compose.runtime.mutableStateOf(ChannelState("luna", HeaderState.Unknown))
        compose.setContent {
            TvMode { XtraTvTheme { ChannelContent(state.value, null, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {}) } }
        }
        listOf(
            ChannelState("luna", HeaderState.Unknown),
            ChannelState("luna", HeaderState.Unreachable),
            ChannelState("luna", HeaderState.Ready(page(null)), videos = ListState.Empty),
            ChannelState("luna", HeaderState.Ready(page(null)), videos = ListState.Unreachable),
        ).forEach { next ->
            compose.runOnIdle { state.value = next }
            compose.waitForIdle()
            compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        }
    }

    /** The tabs sit 28 px under content-top and the first row of cards 32 px under them; the picture ends at content-top. */
    @Test
    fun theHeaderTabsAndListSitOnTheScaffold() {
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = ListState.Ready(listOf(video("1"), video("2")))))
        compose.waitForIdle()
        val tabs = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot()
        assertEquals(268.px.value, tabs.top.value, 1f)
        assertEquals(116.px.value, tabs.left.value, 1f)
        assertEquals(372.px.value, compose.onNodeWithTag("video-1").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(84.px.value, compose.onNodeWithText("Luna").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** The message starts `state-top` under content-top (unknown channel) or `state-list` (an empty list under the tabs). */
    @Test
    fun theMessagesSitUnderTheirTokens() {
        val state = androidx.compose.runtime.mutableStateOf(ChannelState("luna", HeaderState.Unknown))
        compose.setContent {
            TvMode { XtraTvTheme { ChannelContent(state.value, null, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {}) } }
        }
        compose.waitForIdle()
        assertEquals(248.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
        compose.runOnIdle { state.value = ChannelState("luna", HeaderState.Ready(page(null)), videos = ListState.Empty) }
        compose.waitForIdle()
        assertEquals(392.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }
}
