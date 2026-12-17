package io.github.andrianleah.xtratv.feature.channel

import androidx.compose.ui.unit.height
import org.junit.Assert.assertEquals
import io.github.andrianleah.xtratv.core.designsystem.px
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.unit.Density
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.performClick
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.Paged
import io.github.andrianleah.xtratv.core.model.More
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
        show(ChannelState("luna", HeaderState.Ready(page(stream)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End)))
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
        show(ChannelState("luna", HeaderState.Ready(page(live).copy(displayName = "Warframe International")), videos = Paged.Empty))
        compose.waitForIdle()
        val details = compose.onNodeWithText("Just Chatting · ", substring = true).getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Guarda la diretta").getUnclippedBoundsInRoot()
        assertTrue("details end at ${details.right}, the button starts at ${button.left}", details.right < button.left)
    }

    /** The description (third line under the name) shows whole, above the tabs, when the text is taller (a CJK name, a larger text size). */
    @Test
    fun theBioLineIsNotClipped() {
        val long = page(stream).copy(description = "Cozy farming games")
        compose.setContent {
            val density = LocalDensity.current
            CompositionLocalProvider(LocalDensity provides Density(density.density, fontScale = 1.15f)) {
                TvMode { XtraTvTheme { ChannelContent(ChannelState("luna", HeaderState.Ready(long), videos = Paged.Empty), null, {}, {}, {}, {}, {}, {}) } }
            }
        }
        compose.waitForIdle()
        val followers = compose.onNodeWithText("182K followers").getUnclippedBoundsInRoot()
        val bio = compose.onNodeWithText("Cozy farming games").getUnclippedBoundsInRoot()
        val tabs = compose.onNodeWithText("Videos").getUnclippedBoundsInRoot()
        assertEquals("the whole line: as high as the one above", followers.height.value, bio.height.value, 0.5f)
        assertTrue("above the tabs: ${bio.bottom} of ${tabs.top}", bio.bottom.value <= tabs.top.value)
    }

    @Test
    fun offlineChannelFocusesTheFirstVideo() {
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End)))
        compose.waitForIdle()
        compose.onNodeWithTag("video-1").assertIsFocused()
        compose.onNodeWithText("Watch live").assertDoesNotExist()
    }

    /** Back from a video lands on its card, even on a live channel. */
    @Test
    fun comingBackFocusesTheVideoYouOpened() {
        show(ChannelState("luna", HeaderState.Ready(page(stream)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End)), lastOpened = "2")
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
        val state = ChannelState("luna", HeaderState.Ready(page(stream)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End))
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
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Empty))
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
            ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Empty),
            ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Unreachable),
        ).forEach { next ->
            compose.runOnIdle { state.value = next }
            compose.waitForIdle()
            compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        }
    }

    /** The tabs sit 28 px under content-top and the first row of cards 40 px under them; the picture ends at content-top. */
    @Test
    fun theHeaderTabsAndListSitOnTheScaffold() {
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End)))
        compose.waitForIdle()
        val tabs = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot()
        assertEquals(268.px.value, tabs.top.value, 1f)
        assertEquals(116.px.value, tabs.left.value, 1f)
        assertEquals(380.px.value, compose.onNodeWithTag("video-1").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(84.px.value, compose.onNodeWithText("Luna").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** The list's viewport starts where the tabs end, so scrolled cards never draw over the tabs or the periods. */
    @Test
    fun theListStartsUnderTheTabs() {
        val clips = listOf(
            io.github.andrianleah.xtratv.core.model.Clip("c1", "Clip 1", 30, 100, "Fan", null, null, "luna", "Luna"),
        )
        val state = androidx.compose.runtime.mutableStateOf(
            ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End)),
        )
        compose.setContent {
            TvMode { XtraTvTheme { ChannelContent(state.value, null, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {}) } }
        }
        compose.waitForIdle()
        val tabsBottom = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot().bottom.value
        assertTrue("Videos: grid at ${compose.onNodeWithTag("card-grid").getUnclippedBoundsInRoot().top}, tabs end at $tabsBottom",
            compose.onNodeWithTag("card-grid").getUnclippedBoundsInRoot().top.value >= tabsBottom - 0.5f)

        compose.runOnIdle { state.value = state.value.copy(tab = ChannelTab.Clips, clips = Paged.Ready(clips, More.End)) }
        compose.waitForIdle()
        val tabs = compose.onAllNodesWithTag("tab-0")
        tabs.assertCountEquals(2)
        val grid = compose.onNodeWithTag("card-grid").getUnclippedBoundsInRoot().top.value
        for (i in 0..1) {
            val bottom = tabs[i].getUnclippedBoundsInRoot().bottom.value
            assertTrue("Clips: grid at $grid, tab row $i ends at $bottom", grid >= bottom - 0.5f)
        }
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
        compose.runOnIdle { state.value = ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Empty) }
        compose.waitForIdle()
        assertEquals(392.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }

    private fun showFollow(
        follow: FollowState,
        live: LiveStream? = stream,
        onFollow: () -> Unit = {},
        onUnfollow: () -> Unit = {},
        onRetryFollow: () -> Unit = {},
    ) = compose.setContent {
        TvMode {
            XtraTvTheme {
                ChannelContent(
                    ChannelState("luna", HeaderState.Ready(page(live)), videos = Paged.Ready(listOf(video("1")), More.End)), null,
                    onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {},
                    follow = follow, onFollow = onFollow, onUnfollow = onUnfollow, onRetryFollow = onRetryFollow,
                )
            }
        }
    }

    @Test
    fun followShowsBesideWatchLive() {
        showFollow(FollowState.Shown("1", followed = false))
        compose.waitForIdle()
        compose.onNodeWithText("Watch live").assertIsFocused()
        val watch = compose.onNodeWithText("Watch live").getUnclippedBoundsInRoot()
        val follow = compose.onNodeWithText("Follow").getUnclippedBoundsInRoot()
        assertTrue("Follow after Watch live: ${watch.right} of ${follow.left}", follow.left > watch.right)
    }

    /** Review Focus 3. */
    @Test
    fun noFollowWhenHidden() {
        showFollow(FollowState.Hidden)
        compose.waitForIdle()
        compose.onNodeWithText("Follow").assertDoesNotExist()
        compose.onNodeWithText("Following").assertDoesNotExist()
        compose.onNodeWithText("Try again").assertDoesNotExist()
    }

    @Test
    fun pressingFollowingAsksFirst() {
        var unfollowed = 0
        showFollow(FollowState.Shown("1", followed = true), live = null, onUnfollow = { unfollowed++ })
        compose.waitForIdle()
        compose.onNodeWithText("Following").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow Luna?").assertExists()
        compose.onNodeWithText("Cancel").assertIsFocused()
        assertEquals(0, unfollowed)
        compose.onNodeWithText("Cancel").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        compose.onNodeWithText("Following").assertIsFocused()
        assertEquals(0, unfollowed)
    }

    @Test
    fun confirmingUnfollows() {
        var unfollowed = 0
        showFollow(FollowState.Shown("1", followed = true), live = null, onUnfollow = { unfollowed++ })
        compose.waitForIdle()
        compose.onNodeWithText("Following").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow").performClick()
        compose.waitForIdle()
        assertEquals(1, unfollowed)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
    }

    @Test
    fun aFailedFollowRetriesOnPress() {
        var retried = 0
        var asked = 0
        showFollow(FollowState.Shown("1", followed = true, failed = true), onFollow = { asked++ }, onUnfollow = { asked++ }, onRetryFollow = { retried++ })
        compose.waitForIdle()
        compose.onNodeWithText("Try again").performClick()
        compose.waitForIdle()
        assertEquals(1, retried)
        assertEquals(0, asked)
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
    }

    @Test
    fun pressingFollowFollows() {
        var followed = 0
        showFollow(FollowState.Shown("1", followed = false), onFollow = { followed++ })
        compose.waitForIdle()
        compose.onNodeWithText("Follow").performClick()
        assertEquals(1, followed)
    }

    /** While Twitch answers a press, another opens nothing and calls nothing: a quick double press on Follow never asks to unfollow. */
    @Test
    fun aPressWhileWorkingDoesNothing() {
        val follow = androidx.compose.runtime.mutableStateOf(FollowState.Shown("1", followed = true, working = true))
        var calls = 0
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(
                        ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1")), More.End)), null,
                        onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {},
                        follow = follow.value, onFollow = { calls++ }, onUnfollow = { calls++ }, onRetryFollow = { calls++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Following").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()

        compose.runOnIdle { follow.value = FollowState.Shown("1", followed = false, working = true) }
        compose.onNodeWithText("Follow").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        assertEquals(0, calls)
    }

    /** The real flow: confirming turns the state into not followed and working; the button still takes the focus back. */
    @Test
    fun focusReturnsToFollowAfterConfirmWhileWorking() {
        val follow = androidx.compose.runtime.mutableStateOf<FollowState>(FollowState.Shown("1", followed = true))
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(
                        ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1")), More.End)), null,
                        onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {},
                        follow = follow.value, onUnfollow = { follow.value = FollowState.Shown("1", followed = false, working = true) },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Following").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow").performClick()
        compose.waitForIdle()
        compose.onNodeWithText("Unfollow Luna?").assertDoesNotExist()
        compose.onNodeWithText("Follow").assertIsFocused()
    }

    /** A card of the last row asks for the next page of the tab shown. */
    @Test
    fun theLastRowAsksForMoreVideos() {
        var asked = 0
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(
                        ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1"), video("2")), More.Idle)), null,
                        onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {}, onMore = { asked++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("video-1").assertIsFocused()
        assertEquals(1, asked)
    }

    @Test
    fun aFailedNextPageSaysSoAndRetriesOnlyTheList() {
        var retried = 0
        var page = 0
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(
                        ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1")), More.Failed)), null,
                        onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = { page++ }, onRetryMore = { retried++ },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more videos")
        compose.onNodeWithTag("more-retry").performClick()
        assertEquals(1, retried)
        assertEquals(0, page)
    }
}
