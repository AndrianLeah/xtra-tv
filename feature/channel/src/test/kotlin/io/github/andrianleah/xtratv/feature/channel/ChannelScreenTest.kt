package io.github.andrianleah.xtratv.feature.channel

import android.provider.Settings
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.ChannelPage
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowPhase
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.ScheduleSegment
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import io.github.andrianleah.xtratv.core.twitch.ChannelSource
import io.github.andrianleah.xtratv.core.twitch.ClipsSource
import io.github.andrianleah.xtratv.core.twitch.FollowSource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.ScheduleSource
import io.github.andrianleah.xtratv.core.twitch.VideosSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Instant
import java.util.TimeZone

@RunWith(RobolectricTestRunner::class)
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

    /** The badge keeps its whole text beside a long name and both buttons: the name is the one cut short. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "it-w960dp-h540dp-xhdpi")
    fun aLongNameLeavesTheBadgeWhole() {
        var name by mutableStateOf("Luna")
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    val state = ChannelState("luna", HeaderState.Ready(page(stream).copy(displayName = name)), videos = Paged.Empty)
                    ChannelContent(state, null, {}, {}, {}, {}, {}, {}, follow = FollowState.Shown("1", followed = true))
                }
            }
        }
        val whole = compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot()

        name = "Warframe International"

        val badge = compose.onNodeWithTag("live-badge").getUnclippedBoundsInRoot()
        val button = compose.onNodeWithText("Guarda la diretta").getUnclippedBoundsInRoot()
        assertEquals("as wide as beside a short name", whole.width.value, badge.width.value, 0.5f)
        assertTrue("the badge ends at ${badge.right}, the button starts at ${button.left}", badge.right < button.left)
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

    /** No highlights or no uploads is said as such: only an empty Past broadcasts says there are none of those. */
    @Test
    fun anEmptyTypeSaysWhichKindIsMissing() {
        val state = androidx.compose.runtime.mutableStateOf(ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Empty, videoType = VideoType.Highlight))
        compose.setContent {
            TvMode { XtraTvTheme { ChannelContent(state.value, null, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithText("No videos of this kind yet").assertExists()
        compose.onNodeWithText("No past broadcasts yet").assertDoesNotExist()

        compose.runOnIdle { state.value = state.value.copy(videoType = VideoType.Upload) }
        compose.waitForIdle()
        compose.onNodeWithText("No videos of this kind yet").assertExists()
        compose.onNodeWithText("No past broadcasts yet").assertDoesNotExist()

        compose.runOnIdle { state.value = state.value.copy(videoType = VideoType.Archive) }
        compose.waitForIdle()
        compose.onNodeWithText("No past broadcasts yet").assertExists()
        compose.onNodeWithText("No videos of this kind yet").assertDoesNotExist()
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
            ChannelState("luna", HeaderState.Ready(page(null)), tab = ChannelTab.Schedule, schedule = Paged.Empty),
            ChannelState("luna", HeaderState.Ready(page(null)), tab = ChannelTab.Schedule, schedule = Paged.Unreachable),
        ).forEach { next ->
            compose.runOnIdle { state.value = next }
            compose.waitForIdle()
            compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        }
    }

    /** The tabs sit 28 px under content-top and the first row of cards 384, under the taller pill; the picture ends at content-top. */
    @Test
    fun theHeaderTabsAndListSitOnTheScaffold() {
        show(ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1"), video("2")), More.End)))
        compose.waitForIdle()
        val tabs = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot()
        assertEquals(268.px.value, tabs.top.value, 1f)
        assertEquals(116.px.value, tabs.left.value, 1f)
        assertEquals(384.px.value, compose.onNodeWithTag("video-1").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(84.px.value, compose.onNodeWithText("Luna").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** The list's viewport starts where the tabs and the pill end, so scrolled cards never draw over them. */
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
        fun check(what: String) {
            val start = compose.onNodeWithTag("card-grid").getUnclippedBoundsInRoot().top.value
            for (tag in listOf("tab-0", "choice-pill")) {
                val bottom = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().bottom.value
                assertTrue("$what: grid at $start, $tag ends at $bottom", start >= bottom - 0.5f)
            }
        }
        check("Videos")

        compose.runOnIdle { state.value = state.value.copy(tab = ChannelTab.Clips, clips = Paged.Ready(clips, More.End)) }
        compose.waitForIdle()
        check("Clips")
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
        videos: List<Video> = listOf(video("1")),
        onFollow: () -> Unit = {},
        onUnfollow: () -> Unit = {},
        onRetryFollow: () -> Unit = {},
    ) = compose.setContent {
        TvMode {
            XtraTvTheme {
                ChannelContent(
                    ChannelState("luna", HeaderState.Ready(page(live)), videos = Paged.Ready(videos, More.End)), null,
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
        showFollow(FollowState.Shown("1", followed = true, phase = FollowPhase.Failed), onFollow = { asked++ }, onUnfollow = { asked++ }, onRetryFollow = { retried++ })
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
        val follow = androidx.compose.runtime.mutableStateOf(FollowState.Shown("1", followed = true, phase = FollowPhase.Working))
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

        compose.runOnIdle { follow.value = FollowState.Shown("1", followed = false, phase = FollowPhase.Working) }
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
                        follow = follow.value, onUnfollow = { follow.value = FollowState.Shown("1", followed = false, phase = FollowPhase.Working) },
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

    private val calls = mutableListOf<String>()

    private fun showChoices(state: ChannelState): androidx.compose.runtime.MutableState<ChannelState> {
        val shown = androidx.compose.runtime.mutableStateOf(state)
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(
                        shown.value, null, onTab = {}, onPeriod = { calls += "period $it" }, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {},
                        onVideoType = { calls += "type $it" }, onVideoOrder = { calls += "order $it" },
                    )
                }
            }
        }
        compose.waitForIdle()
        return shown
    }

    private fun top(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().top.value

    private val offline get() = ChannelState("luna", HeaderState.Ready(page(null)), videos = Paged.Ready(listOf(video("1")), More.End))

    @Test
    fun thePillSaysTypeAndOrder() {
        val state = showChoices(offline)
        compose.onNodeWithTag("choice-pill").assertTextEquals("Past broadcasts · Newest first")
        compose.runOnIdle { state.value = state.value.copy(videoType = VideoType.Highlight, videoOrder = VideoOrder.MostViewed) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Highlights · Most viewed")
        compose.runOnIdle { state.value = state.value.copy(tab = ChannelTab.Clips, clips = Paged.Empty) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Last week")
    }

    @Test
    fun thePanelHasTypeAndOrderButNoLanguage() {
        showChoices(offline)
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-type-Archive").assertIsFocused().assertIsSelected()
        compose.onNodeWithTag("choice-type-Highlight").assertTextEquals("Highlights")
        compose.onNodeWithTag("choice-type-Upload").assertTextEquals("Uploads")
        compose.onNodeWithTag("choice-video-order-Newest").assertIsSelected()
        compose.onNodeWithTag("choice-video-order-MostViewed").assertTextEquals("Most viewed")
        assertTrue(top("choice-type-Upload") < top("choice-video-order-Newest"))
        compose.onNodeWithText("Type").assertIsDisplayed()
        compose.onNodeWithText("Order").assertIsDisplayed()
        compose.onNodeWithText("All languages").assertDoesNotExist()
        compose.onNodeWithText("Language").assertDoesNotExist()

        compose.onNodeWithTag("choice-type-Highlight").performClick()
        compose.onNodeWithTag("choice-video-order-MostViewed").performClick()
        assertEquals(listOf("type Highlight", "order MostViewed"), calls)
    }

    @Test
    fun theClipsPanelStartsWithLast24Hours() {
        showChoices(offline.copy(tab = ChannelTab.Clips, clips = Paged.Empty))
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-period-LastDay").assertTextEquals("Last 24 hours")
        compose.onNodeWithTag("choice-period-LastWeek").assertIsFocused().assertIsSelected()
        assertTrue(top("choice-period-LastDay") < top("choice-period-LastWeek"))
        assertTrue(top("choice-period-LastWeek") < top("choice-period-LastMonth"))
        assertTrue(top("choice-period-LastMonth") < top("choice-period-AllTime"))
        compose.onNodeWithText("Period").assertIsDisplayed()
        compose.onNodeWithText("All languages").assertDoesNotExist()

        compose.press(Key.DirectionUp)
        compose.press(Key.DirectionCenter)
        assertEquals(listOf("period ${ClipPeriod.LastDay}"), calls)
    }

    @Test
    fun noPeriodChips() {
        showChoices(offline.copy(tab = ChannelTab.Clips, clips = Paged.Empty))
        compose.onAllNodesWithTag("tab-0").assertCountEquals(1)
        compose.onNodeWithText("Last month").assertDoesNotExist()
        compose.onNodeWithText("All time").assertDoesNotExist()
    }

    @Test
    fun closingThePanelPutsTheFocusOnThePill() {
        showChoices(offline)
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-type-Archive").assertIsFocused()
        compose.press(Key.Back)
        compose.onNodeWithTag("choice-type-Archive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    /** The header's "last live" is the channel's own, whatever type or order the list shows. */
    @Test
    fun lastLiveDoesNotDependOnTheList() {
        val offline = ChannelState(
            "luna", HeaderState.Ready(page(null).copy(lastLiveAt = "2020-01-01T00:00:00Z")),
            videos = Paged.Ready(listOf(video("1").copy(createdAt = "2026-12-11T10:00:00Z")), More.End),
            videoType = VideoType.Highlight, videoOrder = VideoOrder.MostViewed,
        )
        val state = androidx.compose.runtime.mutableStateOf(offline)
        compose.setContent { TvMode { XtraTvTheme { ChannelContent(state.value, null, {}, {}, {}, {}, {}, {}) } } }
        compose.waitForIdle()
        val line = compose.onNodeWithText("182K followers", substring = true)
        line.assertExists()
        val shown = line.fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        assertTrue(shown, shown.startsWith("182K followers · last live ") && shown.endsWith("years ago"))

        // While the list reloads, it stays.
        compose.runOnIdle { state.value = state.value.copy(videos = Paged.Loading) }
        compose.waitForIdle()
        val during = compose.onNodeWithText("182K followers", substring = true).fetchSemanticsNode().config[androidx.compose.ui.semantics.SemanticsProperties.Text].first().text
        assertEquals(shown, during)
    }

    /** Two streams of January 2030: Friday afternoon, and a cancelled Saturday evening with no end and no category. */
    private val nextWeek = listOf(
        ScheduleSegment("1", "LEC Finals", Instant.parse("2030-01-04T14:00:00Z"), Instant.parse("2030-01-04T21:00:00Z"), false, "League of Legends", null),
        ScheduleSegment("2", "Q&A", Instant.parse("2030-01-05T18:00:00Z"), null, true, null, null),
    )

    private val schedule get() = offline.copy(tab = ChannelTab.Schedule, schedule = Paged.Ready(nextWeek, More.End))

    /** Schedule has nothing to choose; its list starts where the grids do, so nothing jumps between the tabs. */
    @Test
    fun theScheduleTabHasNoPill() {
        val state = showChoices(offline)
        val grid = top("card-grid")
        val card = top("video-1")
        compose.runOnIdle { state.value = schedule }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-2").assertTextEquals("Schedule")
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()
        assertEquals(grid, top("schedule-list"), 0.5f)
        assertEquals(card, top("schedule-1"), 0.5f)
    }

    /** In the TV's time zone and language (here Rome and British English); the stream under way says Now. */
    @Test
    @Config(qualifiers = "en-rGB-w960dp-h540dp-xhdpi")
    fun rowsShowTimeTitleAndCategory() {
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("Europe/Rome"))
        try {
            val now = Instant.now()
            val underWay = ScheduleSegment("0", "Ranked grind", now.minusSeconds(3_600), now.plusSeconds(7_200), false, "League of Legends", null)
            show(offline.copy(tab = ChannelTab.Schedule, schedule = Paged.Ready(listOf(underWay) + nextWeek, More.End)))
            compose.waitForIdle()
            compose.onNodeWithTag("schedule-1").assertTextEquals("Fri, 4 Jan · 15:00 – 22:00", "LEC Finals", "League of Legends")
            compose.onNodeWithTag("schedule-2").assertTextEquals("Sat, 5 Jan · from 19:00", "Q&A", "Cancelled")
            compose.onNodeWithTag("schedule-0").assert(hasText("Ranked grind")).assert(hasText("Now"))
            compose.onAllNodesWithText("Now").assertCountEquals(1)
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    /** OK on the stream under way opens it, as Watch live does; on another row, or while the channel is offline, OK does nothing. */
    @Test
    fun okOnTheStreamUnderWayWatchesLive() {
        val now = Instant.now()
        val underWay = ScheduleSegment("0", "Ranked grind", now.minusSeconds(3_600), now.plusSeconds(7_200), false, "League of Legends", null)
        val state = androidx.compose.runtime.mutableStateOf(
            ChannelState("luna", HeaderState.Ready(page(stream)), tab = ChannelTab.Schedule, schedule = Paged.Ready(listOf(underWay) + nextWeek, More.End)),
        )
        var watched = 0
        compose.setContent {
            TvMode { XtraTvTheme { ChannelContent(state.value, null, onTab = {}, onPeriod = {}, onWatchLive = { watched++ }, onVideo = {}, onClip = {}, onRetry = {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("schedule-1").requestFocus()
        compose.press(Key.DirectionCenter)
        assertEquals("another row", 0, watched)

        compose.onNodeWithTag("schedule-0").requestFocus()
        compose.press(Key.DirectionCenter)
        assertEquals("the row under way", 1, watched)

        compose.runOnIdle { state.value = state.value.copy(header = HeaderState.Ready(page(null))) }
        compose.waitForIdle()
        compose.onNodeWithTag("schedule-0").requestFocus()
        compose.press(Key.DirectionCenter)
        assertEquals("offline, Now opens nothing", 1, watched)
    }

    /** The hours follow the TV's own 24-hour setting, also where its language would say AM and PM. */
    @Test
    @Config(qualifiers = "en-rUS-w960dp-h540dp-xhdpi")
    fun theScheduleFollowsTheTvsClock() {
        val zone = TimeZone.getDefault()
        TimeZone.setDefault(TimeZone.getTimeZone("UTC"))
        try {
            Settings.System.putString(RuntimeEnvironment.getApplication().contentResolver, Settings.System.TIME_12_24, "24")
            show(schedule)
            compose.waitForIdle()
            compose.onNodeWithTag("schedule-1").assert(hasText("Fri, Jan 4 · 14:00 – 21:00"))
        } finally {
            TimeZone.setDefault(zone)
        }
    }

    /** Mockup "Channel — Schedule, no schedule": the page's empty message, and the focus stays on the tabs. */
    @Test
    fun noScheduleSaysSo() {
        val xqc = page(null).copy(login = "xqc", displayName = "xQc")
        show(ChannelState("xqc", HeaderState.Ready(xqc), tab = ChannelTab.Schedule, videos = Paged.Ready(listOf(video("1")), More.End), schedule = Paged.Empty))
        compose.waitForIdle()
        compose.onNodeWithText("xQc has no schedule").assertExists()
        compose.onNodeWithText("Streams they plan show up here.").assertExists()
        compose.onNodeWithText("Try again").assertDoesNotExist()
        compose.onNodeWithTag("tab-2").assertIsFocused()
    }

    @Test
    fun aFailedScheduleSaysSoAndRetries() {
        var retried = 0
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(offline.copy(tab = ChannelTab.Schedule, schedule = Paged.Unreachable), null, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = { retried++ })
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Can’t reach Twitch").assertExists()
        compose.onNodeWithText("Try again").assertIsFocused().performClick()
        assertEquals(1, retried)
    }

    /** The first row takes the focus as a grid's first card does; the D-pad moves through the rows, and Up from the first goes back to the tabs. */
    @Test
    fun upFromTheFirstRowGoesBackToTheTabs() {
        show(schedule)
        compose.waitForIdle()
        compose.onNodeWithTag("schedule-1").assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("schedule-2").assertIsFocused()
        compose.press(Key.DirectionUp)
        compose.press(Key.DirectionUp)
        compose.onNodeWithTag("tab-2").assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("schedule-1").assertIsFocused()
    }

    /** Try again, as Browse's and a category's, sends the focus back to the first item once the list shows, though a live channel's list does not take the focus at first. */
    @Test
    fun tryAgainGoesBackToTheFirstItem() {
        val state = androidx.compose.runtime.mutableStateOf(
            ChannelState("luna", HeaderState.Ready(page(stream)), videos = Paged.Unreachable),
        )
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    ChannelContent(
                        state.value, null, onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {},
                        onRetry = { state.value = state.value.copy(videos = Paged.Ready(listOf(video("1"), video("2")), More.End)) },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Try again").assertIsFocused().performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("video-1").assertIsFocused()
    }

    /** Up from the first card of the right column reaches the pill beside the tabs, not Follow above it. */
    @Test
    fun upFromTheRightColumnReachesThePill() {
        val videos = (1..12).map { video("$it") }
        showFollow(FollowState.Shown("1", followed = false), live = null, videos = videos)
        compose.waitForIdle()
        compose.onNodeWithTag("video-1").assertIsFocused()
        val columns = videos.indexOfFirst { compose.onNodeWithTag("video-${it.id}").getUnclippedBoundsInRoot().top.value > compose.onNodeWithTag("video-1").getUnclippedBoundsInRoot().top.value + 1f }
        assertTrue("several columns", columns > 1)
        repeat(columns - 1) { compose.press(Key.DirectionRight) }
        compose.onNodeWithTag("video-$columns").assertIsFocused()
        compose.press(Key.DirectionUp)
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    /** The screen's start asks Twitch again whether this person follows the channel (it may have changed in the player): once with the page's own first question. */
    @Test
    fun theScreenStartRefreshesFollow() {
        val asked = mutableListOf<String>()
        val follows = object : FollowSource {
            override suspend fun followStatus(name: String): FollowStatus? { asked += "status $name"; return FollowStatus("1", own = false, followed = false) }
            override suspend fun follow(id: String) = true
            override suspend fun unfollow(id: String) = true
        }
        val viewModel = ChannelViewModel(
            ChannelSource { page(null) }, VideosSource { _, _, _, _ -> Page(listOf(video("1")), null) }, ClipsSource { _, _, _ -> Page(emptyList(), null) },
            ScheduleSource { emptyList() }, follows, MemorySettingsStore(), object : ResumePositions {
                override suspend fun get(videoId: String): Long? = null
                override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
            },
            SavedStateHandle(mapOf("login" to "luna")), PendingFollows(), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined),
        )
        compose.setContent { TvMode { XtraTvTheme { ChannelScreen(onWatchLive = {}, onVideo = {}, onClip = {}, viewModel = viewModel) } } }
        compose.waitForIdle()
        assertEquals(2, asked.count { it == "status luna" })
    }

    /** Down from the tabs and from the pill goes back into the grid (what tracks the grid's focus must not trap it). */
    private fun downReachesTheGrid(live: LiveStream?) {
        val clips = listOf(io.github.andrianleah.xtratv.core.model.Clip("c1", "Clip 1", 30, 100, "Fan", null, null, "luna", "Luna"))
        val state = androidx.compose.runtime.mutableStateOf(
            ChannelState("luna", HeaderState.Ready(page(live)), videos = Paged.Ready((1..6).map { video("$it") }, More.End), clips = Paged.Ready(clips, More.End)),
        )
        compose.setContent {
            TvMode { XtraTvTheme { ChannelContent(state.value, "1", onTab = {}, onPeriod = {}, onWatchLive = {}, onVideo = {}, onClip = {}, onRetry = {}) } }
        }
        compose.waitForIdle()
        for ((tab, first) in listOf(ChannelTab.Videos to "video-1", ChannelTab.Clips to "clip-c1")) {
            compose.runOnIdle { state.value = state.value.copy(tab = tab) }
            compose.waitForIdle()
            compose.onNodeWithTag(first).requestFocus()
            compose.press(Key.DirectionUp)
            compose.onNodeWithTag("tab-${tab.ordinal}").assertIsFocused()
            compose.press(Key.DirectionDown)
            compose.onNodeWithTag(first).assertIsFocused()
            compose.onNodeWithTag("choice-pill").requestFocus()
            compose.press(Key.DirectionDown)
            compose.onNodeWithTag(first).assertIsFocused()
        }
    }

    @Test
    fun downFromTheTabsAndThePillReachesTheGridOffline() = downReachesTheGrid(null)

    @Test
    fun downFromTheTabsAndThePillReachesTheGridLive() = downReachesTheGrid(stream)

    /** One level a row: Down from Watch live and from Follow enters the row of tabs (the selected tab), never skipping to a card. */
    @Test
    fun downFromTheHeaderReachesTheTabs() {
        showFollow(FollowState.Shown("1", followed = false), videos = (1..6).map { video("$it") })
        compose.waitForIdle()
        compose.onNodeWithText("Watch live").assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("tab-0").assertIsFocused()

        compose.onNodeWithText("Follow").requestFocus()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("tab-0").assertIsFocused()
    }

    /** Up from the tabs still reaches the header's buttons. */
    @Test
    fun upFromTheTabsReachesTheHeader() {
        showFollow(FollowState.Shown("1", followed = false), live = null)
        compose.waitForIdle()
        compose.onNodeWithTag("tab-0").requestFocus()
        compose.press(Key.DirectionUp)
        compose.onNodeWithText("Follow").assertIsFocused()
    }

    /** A choice made in the panel whose list fails: Try again shows behind the panel, and the focus stays in it, then goes to the pill. */
    @Test
    fun aListThatFailsBehindThePanelLeavesTheFocusInIt() {
        val state = showChoices(offline)
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.runOnIdle { state.value = state.value.copy(videoType = VideoType.Highlight, videos = Paged.Loading) }
        compose.waitForIdle()
        compose.runOnIdle { state.value = state.value.copy(videos = Paged.Unreachable) }
        compose.waitForIdle()
        compose.onNodeWithText("Try again").assertExists().assertIsNotFocused()
        compose.onNodeWithTag("choice-type-Archive").assertIsFocused()

        compose.press(Key.Back)
        compose.onNodeWithTag("choice-type-Archive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    /** Mockup "Channel — unfollow": the question is over the whole page, in its middle, not only over what is under the header. */
    @Test
    fun theQuestionCoversTheHeader() {
        showFollow(FollowState.Shown("1", followed = true), live = null)
        compose.waitForIdle()
        compose.onNodeWithText("Following").performClick()
        compose.waitForIdle()
        val page = compose.onRoot().getUnclippedBoundsInRoot()
        val card = compose.onNodeWithTag("dialog-card").getUnclippedBoundsInRoot()
        assertEquals("in the middle of the page", (page.bottom / 2).value, ((card.top + card.bottom) / 2).value, 1f)
    }

    /** The stream ends while Watch live has the focus: the button goes, and the tab in use has the focus, so the D-pad is never lost. */
    @Test
    fun whenTheStreamEndsTheTabTakesTheFocus() {
        val state = showChoices(offline.copy(header = HeaderState.Ready(page(stream))))
        compose.onNodeWithText("Watch live").assertIsFocused()
        compose.runOnIdle { state.value = state.value.copy(header = HeaderState.Ready(page(null))) }
        compose.waitForIdle()
        compose.onNodeWithText("Watch live").assertDoesNotExist()
        compose.onNodeWithTag("tab-0").assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("video-1").assertIsFocused()
    }

    /** The stream ends, or starts, while a card has the focus: it keeps it. */
    @Test
    fun aHeaderThatChangesLeavesTheFocusOnTheCard() {
        val state = showChoices(offline)
        compose.onNodeWithTag("video-1").assertIsFocused()
        compose.runOnIdle { state.value = state.value.copy(header = HeaderState.Ready(page(stream))) }
        compose.waitForIdle()
        compose.onNodeWithText("Watch live").assertExists()
        compose.onNodeWithTag("video-1").assertIsFocused()
        compose.runOnIdle { state.value = state.value.copy(header = HeaderState.Ready(page(null))) }
        compose.waitForIdle()
        compose.onNodeWithTag("video-1").assertIsFocused()
    }
}
