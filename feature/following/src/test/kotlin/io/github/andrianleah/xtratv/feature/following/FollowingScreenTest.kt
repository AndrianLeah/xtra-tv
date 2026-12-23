package io.github.andrianleah.xtratv.feature.following

import android.content.res.Configuration
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.requestFocus
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.dialog
import androidx.navigation.compose.rememberNavController
import io.github.andrianleah.xtratv.core.designsystem.XtraTheme
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.FollowedChannel
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.navigation.FollowingRoute
import io.github.andrianleah.xtratv.core.navigation.LocalTopNav
import io.github.andrianleah.xtratv.core.navigation.PlayerRoute
import io.github.andrianleah.xtratv.core.navigation.SearchRoute
import io.github.andrianleah.xtratv.core.navigation.SignInRoute
import io.github.andrianleah.xtratv.core.navigation.TopNav
import io.github.andrianleah.xtratv.core.navigation.UpdateRoute
import io.github.andrianleah.xtratv.core.navigation.startOver
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.testing.TvMode
import io.github.andrianleah.xtratv.core.testing.press
import io.github.andrianleah.xtratv.core.testing.stream
import io.github.andrianleah.xtratv.core.twitch.FollowedChannelsSource
import io.github.andrianleah.xtratv.core.twitch.FollowedLiveSource
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.SignedIn
import io.github.andrianleah.xtratv.core.twitch.TwitchGqlException
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.GraphicsMode
import java.util.Locale

@RunWith(RobolectricTestRunner::class)
class FollowingScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun channel(login: String, viewers: Int? = null, lastLiveAt: String? = null) =
        FollowedChannel(login, login, login, null, null, null, lastLiveAt, viewers)

    private fun <T> ready(items: List<T>) = Paged.Ready(items, More.End)

    private object NoPositions : ResumePositions {
        override suspend fun get(videoId: String): Long? = null
        override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
    }

    private fun video(id: String, type: VideoType = VideoType.Archive) =
        Video(id, "Title $id", 3_725, "2026-12-16T20:00:00Z", 21_400, null, "luna", "Luna", type)

    private var signedIn = true
    private val account = SignedIn { signedIn }

    private fun following(source: FollowedLiveSource) = FollowingViewModel(
        source, { _, _, _ -> Page(emptyList(), null) }, FollowedChannelsSource { emptyList() }, { _, _ -> emptyList() },
        NoPositions, MemorySettingsStore(), account, SavedStateHandle(), PendingFollows(),
    )

    private lateinit var controller: NavHostController

    /** Every screen the back stack has led to, by its route's name. */
    private val shown = mutableListOf<String?>()

    /** Following on a real back stack, where each list of who is live comes from [source]. */
    private fun showOnABackStack(source: FollowedLiveSource) {
        compose.setContent {
            controller = rememberNavController()
            TvMode {
                XtraTvTheme {
                    NavHost(controller, FollowingRoute) {
                        composable<FollowingRoute> { entry ->
                            FollowingScreen({ _, _ -> }, onSignedOut = { controller.signInAgain(entry) }, onChannel = {}, viewModel = viewModel { following(source) })
                        }
                        composable<PlayerRoute> {}
                        composable<SignInRoute> {}
                        dialog<UpdateRoute> {}
                    }
                }
            }
        }
        compose.runOnIdle {
            controller.addOnDestinationChangedListener { _, to, _ -> shown += to.route?.substringBefore('/')?.substringBefore('?')?.substringAfterLast('.') }
        }
    }

    /** Twitch refuses the sign-in: the account has none left, and the request waiting for [this] fails. */
    private fun CompletableDeferred<List<LiveStream>>.refuse() {
        signedIn = false
        completeExceptionally(TwitchGqlException("no followed channels in the answer"))
    }

    private fun assertSignInCameOnce() {
        compose.waitForIdle()
        assertEquals("$shown", listOf("SignInRoute"), shown.filter { it == "SignInRoute" })
        assertEquals("$shown", "SignInRoute", shown.last())
        assertEquals(null, controller.previousBackStackEntry)
    }

    /** Following on [tabs], nobody live on the Live tab. */
    private fun showTabs(
        tabs: FollowingTabs,
        lastChannel: String? = null,
        onTab: (FollowingTab) -> Unit = {},
        onOrder: (FollowedOrder) -> Unit = {},
        onChannel: (String) -> Unit = {},
        onRetryTab: () -> Unit = {},
        onVideo: (Video) -> Unit = {},
        navigate: (Any) -> Unit = {},
        lastVideo: String? = null,
    ) = compose.setContent {
        CompositionLocalProvider(LocalTopNav provides TopNav(emptyList(), navigate = navigate)) {
            TvMode {
                XtraTvTheme {
                    FollowingContent(
                        FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {},
                        tabs = tabs, lastChannel = lastChannel, onTab = onTab, onOrder = onOrder, onChannel = onChannel, onRetryTab = onRetryTab, onVideo = onVideo,
                        lastVideo = lastVideo,
                    )
                }
            }
        }
    }.also { compose.waitForIdle() }

    /**
     * Key input from the first frame, as on the TV (and as Browse's test): a window that turns to key input only later
     * gives its first focus to whatever is nearest its top, now the tabs, not to the card the screen asked for.
     */
    @Test
    fun focusStartsOnFirstCard() {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    FollowingContent(
                        state = FollowingState.Live(listOf(stream("a"), stream("b"), stream("c"))),
                        lastOpened = null,
                        onOpen = { _, _ -> },
                        onRetry = {},
                    )
                }
            }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("card-a").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun openingGivesTheWholeList() {
        var opened: Pair<String, List<String>>? = null
        val streams = listOf(stream("a"), stream("b"), stream("c"))
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    FollowingContent(
                        state = FollowingState.Live(streams),
                        lastOpened = "b",
                        onOpen = { stream, list -> opened = stream.login to list.map { it.login } },
                        onRetry = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-b").assertIsFocused()

        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()

        assertEquals("b" to listOf("a", "b", "c"), opened)
    }

    @Test
    fun theWatchedStreamHasTheFocusOnReturn() {
        // Opened "a" from the list, then zapped to "c" in the player: the list focuses "c" on return.
        val viewModel = following { listOf(stream("a"), stream("b"), stream("c")) }.also { it.opened("a") }
        compose.setContent {
            TvMode { XtraTvTheme { FollowingScreen(onOpen = { _, _ -> }, onSignedOut = {}, onChannel = {}, lastWatched = "c", viewModel = viewModel) } }
        }
        compose.waitForIdle()

        compose.onNodeWithTag("card-c").assertIsFocused()
    }

    @Test
    fun aRefusedSignInLeadsToSignIn() {
        val live = CompletableDeferred<List<LiveStream>>()
        showOnABackStack { live.await() }

        compose.runOnIdle { live.refuse() }

        assertSignInCameOnce()
    }

    /** The dialog is not closed for it, and nothing asks Twitch again when it closes: Following is still on screen under it. */
    @Test
    fun aSignInRefusedUnderTheUpdateDialogLeadsToSignInOnceItCloses() {
        val live = CompletableDeferred<List<LiveStream>>()
        showOnABackStack { live.await() }
        compose.runOnIdle { controller.navigate(UpdateRoute) }

        compose.runOnIdle { live.refuse() }
        compose.waitForIdle()
        assertEquals("UpdateRoute", shown.last())

        compose.runOnIdle { controller.popBackStack() }
        assertSignInCameOnce()
    }

    /** A stream opened as Twitch refuses the sign-in plays on; Sign in comes after it, and not again once someone has signed in. */
    @Test
    fun aSignInRefusedAsAStreamOpensLeadsToSignInAfterIt() {
        val live = CompletableDeferred<List<LiveStream>>()
        showOnABackStack { if (signedIn && live.isCompleted) listOf(stream("a")) else live.await() }
        compose.runOnIdle {
            controller.navigate(PlayerRoute("luna"))
            live.refuse()
        }
        compose.waitForIdle()
        assertEquals("PlayerRoute", shown.last())

        compose.runOnIdle { controller.popBackStack() }
        assertSignInCameOnce()

        compose.runOnIdle {
            signedIn = true
            controller.startOver(FollowingRoute, listOf(FollowingRoute))
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-a").assertIsFocused()
        assertEquals("$shown", 1, shown.count { it == "SignInRoute" })
    }

    /** Opened "b", then a raid led to a channel the list does not have: Back focuses "b", not the first card. */
    @Test
    fun aRaidedChannelOutsideTheListGivesTheFocusToTheOneOpened() {
        val streams = listOf(stream("a"), stream("b"), stream("c"))
        val state = mutableStateOf<FollowingState>(FollowingState.Live(streams))
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(state.value, lastOpened = "b", onOpen = { _, _ -> }, onRetry = {}, lastWatched = "raided") } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-b").assertIsFocused()

        compose.runOnIdle { state.value = FollowingState.NobodyLive(listOf(stream("big")) + streams) }
        compose.waitForIdle()
        compose.onNodeWithTag("card-b").assertIsFocused()
    }

    @OptIn(ExperimentalTestApi::class)
    @Test
    fun withNobodyLiveThePopularOnesCanBeOpened() {
        var opened: Pair<String, List<String>>? = null
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(listOf(stream("big"), stream("huge"))), null, { s, list -> opened = s.login to list.map { it.login } }, {}) } }
        }
        compose.waitForIdle()
        compose.onNodeWithText("None of your followed channels is live").assertIsDisplayed()
        compose.onNodeWithText("Popular right now").assertIsDisplayed()
        compose.onNodeWithTag("card-big").assertIsFocused()
        compose.onRoot().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals("the arrows go through them", "big" to listOf("big", "huge"), opened)
    }

    /**
     * Pair 04: the shape's top at 228 (the file draws 227, 13 above content-top), one `grid-tabs` lower under the tabs, and
     * the title and body block's centre 24 above the shape's centre (the file draws it ~22 above), not centred on it.
     */
    @Test
    fun thePopularHeaderStandsAgainstTheShapeAsTheFileDrawsIt() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(listOf(stream("big"))), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        val shape = compose.onNodeWithTag("popular-shape").getUnclippedBoundsInRoot()
        val title = compose.onNodeWithText("None of your followed channels is live").getUnclippedBoundsInRoot()
        val body = compose.onNodeWithText("Meanwhile, here is who is on now.").getUnclippedBoundsInRoot()
        assertEquals((228 + 60).px.value, shape.top.value, 0.51f)
        val shapeCentre = (shape.top.value + shape.bottom.value) / 2
        assertEquals(shapeCentre - 24.px.value, (title.top.value + body.bottom.value) / 2, 0.51f)
    }

    @Test
    fun withNothingToShowTheWayToSearchStays() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        compose.onNodeWithText("Search").assertIsFocused()
    }

    /** The empty and the unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = androidx.compose.runtime.mutableStateOf<FollowingState>(FollowingState.NobodyLive(emptyList()))
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(state.value, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.runOnIdle { state.value = FollowingState.Unreachable }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
    }

    /** The title is where every page puts it, with or without the count; the first row of cards starts under the tabs, as Browse's. */
    @Test
    fun theTitleAndTheFirstRowSitOnTheScaffold() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.Live(listOf(stream("a"), stream("b"))), null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        val title = compose.onNodeWithText("Following").getUnclippedBoundsInRoot()
        assertEquals("title top", 84.px.value, title.top.value, 1f)
        assertEquals("title left", 116.px.value, title.left.value, 1f)
        assertEquals("first row", 300.px.value, compose.onNodeWithTag("card-a").getUnclippedBoundsInRoot().top.value, 1f)
    }

    @Test
    fun theTitleDoesNotMoveWhenTheCountAppears() {
        val state = androidx.compose.runtime.mutableStateOf<FollowingState>(FollowingState.Loading)
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(state.value, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        val before = compose.onNodeWithText("Following").getUnclippedBoundsInRoot().top
        compose.runOnIdle { state.value = FollowingState.Live(listOf(stream("a"))) }
        compose.waitForIdle()
        assertEquals(before.value, compose.onNodeWithText("Following").getUnclippedBoundsInRoot().top.value, 0.5f)
    }

    /** The message starts `state-tabs` under content-top, as Browse's: y 240 + 40. */
    @Test
    fun theMessageSitsUnderContentTop() {
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.Unreachable, null, { _, _ -> }, {}) } } }
        compose.waitForIdle()
        assertEquals(280.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** Mockup "Following — Channels tab": Live · Videos · Channels 24 under the title, the Order pill `pills` after them. */
    @Test
    fun threeTabsUnderTheTitle() {
        var picked: FollowingTab? = null
        showTabs(FollowingTabs(FollowingTab.Channels, ready(listOf(channel("a")))), onTab = { picked = it })
        compose.onNodeWithTag("tab-0").assertTextEquals("Live")
        compose.onNodeWithTag("tab-1").assertTextEquals("Videos")
        compose.onNodeWithTag("tab-2").assertTextEquals("Channels")
        val title = compose.onNodeWithText("Following").getUnclippedBoundsInRoot()
        val live = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot()
        val channels = compose.onNodeWithTag("tab-2").getUnclippedBoundsInRoot()
        val order = compose.onNodeWithTag("choice-pill").getUnclippedBoundsInRoot()
        assertEquals(24.px.value, (live.top - title.bottom).value, 0.5f)
        assertEquals(116.px.value, live.left.value, 1f)
        assertEquals(16.px.value, (order.left - channels.right).value, 0.5f)
        assertEquals("the pill stands centred on the tabs", (channels.top + channels.bottom).value / 2, (order.top + order.bottom).value / 2, 0.5f)
        compose.onNodeWithText("Last live").assertIsDisplayed()
        assertEquals("the first row under the tabs", 300.px.value, compose.onNodeWithTag("channel-a").getUnclippedBoundsInRoot().top.value, 1f)

        // Up from the grid reaches the tab in use, Right from the last tab the Order pill, Left goes back along the tabs.
        compose.onNodeWithTag("channel-a").assertIsFocused()
        compose.press(Key.DirectionUp)
        compose.onNodeWithTag("tab-2").assertIsFocused()
        compose.press(Key.DirectionRight)
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        compose.press(Key.DirectionLeft)
        compose.press(Key.DirectionLeft)
        compose.onNodeWithTag("tab-1").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(FollowingTab.Videos, picked)
    }

    /** The pill is only on Channels: the Live tab has nothing to order. */
    @Test
    fun theOrderIsOnlyOnChannels() {
        showTabs(FollowingTabs(FollowingTab.Live, ready(listOf(channel("a")))))
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()
    }

    /** Mockup "Following — Order panel, Last live chosen": the chosen order has the focus and the check. */
    @Test
    fun theOrderPanelOpensOnTheChosenOrder() {
        showTabs(FollowingTabs(FollowingTab.Channels, ready(listOf(channel("a"))), order = FollowedOrder.Name))
        compose.onNodeWithTag("choice-pill").assertTextEquals("Name")
        compose.press(Key.DirectionUp)
        compose.press(Key.DirectionRight)
        compose.press(Key.DirectionCenter)
        compose.onNodeWithText("Order").assertIsDisplayed()
        compose.onNodeWithTag("choice-Name").assertIsFocused().assertIsSelected()
        compose.onNodeWithTag("choice-LastLive").assertTextEquals("Last live").assertIsNotSelected()
        compose.onNodeWithTag("choice-FollowedSince").assertTextEquals("Followed since").assertIsNotSelected()
    }

    @Test
    fun pickingAnOrderClosesThePanel() {
        var picked: FollowedOrder? = null
        showTabs(FollowingTabs(FollowingTab.Channels, ready(listOf(channel("a")))), onOrder = { picked = it })
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()
        compose.press(Key.DirectionDown)
        compose.onNodeWithTag("choice-Name").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(FollowedOrder.Name, picked)
        compose.onNodeWithTag("choice-Name").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    @Test
    fun backClosesThePanel() {
        var picked: FollowedOrder? = null
        showTabs(FollowingTabs(FollowingTab.Channels, ready(listOf(channel("a")))), onOrder = { picked = it })
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()
        compose.press(Key.Back)
        compose.onNodeWithTag("choice-LastLive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        assertEquals("Back chooses nothing", null, picked)
    }

    @Test
    fun aTileOpensItsChannel() {
        var opened: String? = null
        val channels = listOf(channel("a", viewers = 48_100, lastLiveAt = "2026-12-17T08:00:00Z"), channel("b", lastLiveAt = "2026-12-16T08:00:00Z"), channel("c"))
        showTabs(FollowingTabs(FollowingTab.Channels, ready(channels)), onChannel = { opened = it })
        compose.onNodeWithText("Live · 48.1K").assertIsDisplayed()
        compose.onNodeWithText("No broadcasts yet").assertIsDisplayed()
        compose.onNodeWithTag("channel-a").assertIsFocused()
        compose.press(Key.DirectionRight)
        compose.press(Key.DirectionCenter)
        assertEquals("b", opened)
    }

    @Test
    fun theOpenedTileHasTheFocusOnReturn() {
        val viewModel = FollowingViewModel(
            FollowedLiveSource { emptyList() },
            { _, _, _ -> Page(emptyList(), null) },
            FollowedChannelsSource { listOf(channel("a"), channel("b"), channel("c")) },
            { _, _ -> emptyList() },
            NoPositions,
            MemorySettingsStore(),
            account,
            SavedStateHandle(),
            PendingFollows(),
        ).also {
            it.select(FollowingTab.Channels)
            it.openedChannel("c")
        }
        compose.setContent { TvMode { XtraTvTheme { FollowingScreen(onOpen = { _, _ -> }, onSignedOut = {}, onChannel = {}, viewModel = viewModel) } } }
        compose.waitForIdle()

        compose.onNodeWithTag("channel-c").assertIsFocused()
    }

    /** Unfollowed from its page, the tile with the focus leaves on return: the focus goes to the tile now in its place. */
    @Test
    fun aTileThatLeavesHandsTheFocusOn() {
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Channels, ready(listOf(channel("a"), channel("b"), channel("c")))))
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}, tabs = tabs.value, lastChannel = "b") } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("channel-b").assertIsFocused()

        compose.runOnIdle { tabs.value = tabs.value.copy(channels = ready(listOf(channel("a"), channel("c")))) }
        compose.waitForIdle()

        compose.onNodeWithTag("channel-c").assertIsFocused()
    }

    /** Review focus: Back from a channel opened from the second row lands on its tile (the view model keeps its login). */
    @Test
    fun channelsTabBackFromAChannelFocusesItsTile() {
        val channels = (0 until 20).map { channel("c%02d".format(it)) }
        showTabs(FollowingTabs(FollowingTab.Channels, ready(channels)), lastChannel = "c09")
        compose.onNodeWithTag("channel-c09").assertIsFocused()
    }

    /** Mockup "Following — follows nobody": no Order, a way to Search. */
    @Test
    fun nobodyFollowedOffersSearch() {
        var went: Any? = null
        showTabs(FollowingTabs(FollowingTab.Channels, Paged.Empty), navigate = { went = it })
        compose.onNodeWithText("You don’t follow anyone yet").assertIsDisplayed()
        compose.onNodeWithText("Follow a channel from its page, and it shows here with when it was last live.").assertIsDisplayed()
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()
        compose.onNodeWithText("Search").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertEquals(SearchRoute, went)
    }

    @Test
    fun anUnreachableChannelsTabOffersRetry() {
        var retried = false
        showTabs(FollowingTabs(FollowingTab.Channels, Paged.Unreachable), onRetryTab = { retried = true })
        compose.onNodeWithText("Can’t reach Twitch").assertIsDisplayed()
        assertEquals(280.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
        compose.onNodeWithText("Try again").assertIsFocused()
        compose.press(Key.DirectionCenter)
        assertTrue(retried)
    }

    /** Try again's focus is frozen at its first show (`Unreachable`), so closing the Order panel over it leaves Order focused. */
    @Test
    fun closingTheOrderPanelOverAnUnreachableTabLeavesOrderFocused() {
        showTabs(FollowingTabs(FollowingTab.Channels, Paged.Unreachable))
        compose.onNodeWithText("Try again").assertIsFocused()
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.press(Key.Back)
        compose.onNodeWithTag("choice-LastLive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        compose.onNodeWithText("Try again").assertIsNotFocused()
    }

    /** Fix round 1: the list arriving under the open Order panel takes no focus from it; Back still closes it. */
    @Test
    fun theOrderPanelKeepsTheFocusWhileTheListArrives() {
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Channels, Paged.Loading))
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}, tabs = tabs.value) } } }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.runOnIdle { tabs.value = tabs.value.copy(channels = ready(listOf(channel("a"), channel("b")))) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.press(Key.Back)
        compose.onNodeWithTag("choice-LastLive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    /** Opened over "Can't reach Twitch", the panel keeps the focus when nobody turns out to be followed; closed, Search has it. */
    @Test
    fun aListThatEmptiesUnderThePanelLeavesSearchFocusedOnClose() {
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Channels, Paged.Unreachable))
        compose.setContent { TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}, tabs = tabs.value) } } }
        compose.waitForIdle()
        compose.onNodeWithText("Try again").assertIsFocused()
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.runOnIdle { tabs.value = tabs.value.copy(channels = Paged.Empty) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.press(Key.Back)
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()
        compose.onNodeWithText("Search").assertIsFocused()
    }

    /** Fix round 1: a new order shows from its first tile, not from where the old first tile went; the focus stays on Order. */
    @Test
    fun aNewOrderStartsAtTheTop() {
        val channels = (0 until 40).map { channel("c%02d".format(it)) }
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Channels, ready(channels)))
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    FollowingContent(
                        FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {},
                        tabs = tabs.value, onOrder = { order -> tabs.value = tabs.value.copy(order = order, channels = ready(channels.reversed())) },
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.press(Key.DirectionDown)
        compose.press(Key.DirectionCenter)

        compose.onNodeWithTag("choice-pill").assertIsFocused()
        assertEquals(300.px.value, compose.onNodeWithTag("channel-c39").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** Review focus: a new order while the panel is open leaves the focus in it; closed, Order has it and the list starts at its first tile. */
    @Test
    fun changingTheOrderWhileThePanelIsOpenKeepsTheFocusThere() {
        val channels = (0 until 40).map { channel("c%02d".format(it)) }
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Channels, ready(channels)))
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}, tabs = tabs.value, lastChannel = "c30") } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("channel-c30").assertIsFocused()
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.runOnIdle { tabs.value = tabs.value.copy(order = FollowedOrder.Name, channels = ready(channels.reversed())) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-LastLive").assertIsFocused()

        compose.press(Key.Back)
        compose.onNodeWithTag("choice-LastLive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        assertEquals(300.px.value, compose.onNodeWithTag("channel-c39").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** A reload shows its first tile when the focus is elsewhere, and moves nothing while someone is in the grid. */
    @Test
    fun aReloadShowsItsFirstTileUnlessATileHasTheFocus() {
        val channels = (0 until 40).map { channel("c%02d".format(it)) }
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Channels, ready(channels)))
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}, tabs = tabs.value, lastChannel = "c30") } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("channel-c30").assertIsFocused()
        val before = compose.onNodeWithTag("channel-c30").getUnclippedBoundsInRoot().top

        compose.runOnIdle { tabs.value = tabs.value.copy(channels = ready(listOf(channel("new")) + channels)) }
        compose.waitForIdle()
        compose.onNodeWithTag("channel-c30").assertIsFocused()
        assertEquals("the grid does not move under the focus", before.value, compose.onNodeWithTag("channel-c30").getUnclippedBoundsInRoot().top.value, 0.5f)

        compose.onNodeWithTag("tab-2").requestFocus()
        compose.runOnIdle { tabs.value = tabs.value.copy(channels = ready(listOf(channel("newer"), channel("new")) + channels)) }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-2").assertIsFocused()
        assertEquals(300.px.value, compose.onNodeWithTag("channel-newer").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** Mockup "Following — Videos tab": the channel's name and the views, a highlight or an upload says so between them. */
    @Test
    fun aHighlightSaysSo() {
        showTabs(FollowingTabs(FollowingTab.Videos, videos = ready(listOf(video("a"), video("b", VideoType.Highlight), video("c", VideoType.Upload)))))
        compose.onNodeWithText("Luna · 21.4K views").assertIsDisplayed()
        compose.onNodeWithText("Luna · Highlight · 21.4K views").assertIsDisplayed()
        compose.onNodeWithText("Luna · Upload · 21.4K views").assertIsDisplayed()
        compose.onNodeWithTag("video-a").assertIsFocused()
    }

    @Test
    fun aCardOpensTheVideo() {
        var opened: Video? = null
        showTabs(FollowingTabs(FollowingTab.Videos, videos = ready(listOf(video("a"), video("b")))), onVideo = { opened = it })
        compose.press(Key.DirectionRight)
        compose.press(Key.DirectionCenter)
        assertEquals(video("b"), opened)
    }

    /** Review focus: Back from a video lands on its card, here in the third row (the view model keeps its id). */
    @Test
    fun videosTabBackFromAVideoFocusesItsCard() {
        showTabs(FollowingTabs(FollowingTab.Videos, videos = ready((0 until 12).map { video("v$it") })), lastVideo = "v9")
        compose.onNodeWithTag("video-v9").assertIsFocused()
    }

    /** Emptied under a focused card (a quiet reload), the focus goes to the Videos tab, not nowhere. */
    @Test
    fun noVideosKeepsFocusOnTheTabs() {
        val tabs = mutableStateOf(FollowingTabs(FollowingTab.Videos, videos = ready(listOf(video("a"), video("b")))))
        compose.setContent {
            TvMode { XtraTvTheme { FollowingContent(FollowingState.NobodyLive(emptyList()), null, { _, _ -> }, {}, tabs = tabs.value) } }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("video-a").assertIsFocused()

        compose.runOnIdle { tabs.value = tabs.value.copy(videos = Paged.Empty) }
        compose.waitForIdle()

        compose.onNodeWithText("No videos yet").assertIsDisplayed()
        compose.onNodeWithText("The channels you follow have no past broadcasts, highlights or uploads.").assertIsDisplayed()
        compose.onNodeWithTag("tab-1").assertIsFocused()
    }

    /** Opened on an Empty Videos tab (the saved tab), the Videos tab has the focus from the start. */
    @Test
    fun anEmptyVideosTabIsFocusedWhenOpenedOn() {
        showTabs(FollowingTabs(FollowingTab.Videos, videos = Paged.Empty))
        compose.onNodeWithTag("tab-1").assertIsFocused()
    }

    /** A channel that never streamed says so whole in every language: the tile's status line has ~186 px at body-small. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE) // Texts as wide as on a TV.
    fun neverLiveFitsATileInEveryLanguage() {
        val languages = listOf("en", "de", "es", "fr", "it", "ja", "ko", "nl", "pl", "pt", "ru", "tr", "uk", "zh-Hans", "zh-Hant")
        var room = 0
        var widths = emptyMap<String, Int>()
        compose.setContent {
            XtraTvTheme {
                val context = LocalContext.current
                val measurer = rememberTextMeasurer()
                val style = MaterialTheme.typography.bodySmall
                room = with(LocalDensity.current) { (XtraTheme.size.result - XtraTheme.space.resultX * 2).roundToPx() }
                widths = languages.associateWith { tag ->
                    val language = Configuration(context.resources.configuration).apply { setLocale(Locale.forLanguageTag(tag)) }
                    val text = context.createConfigurationContext(language).getString(R.string.following_never_live)
                    measurer.measure(text, style).size.width
                }
            }
        }
        compose.waitForIdle()
        assertTrue("room $room px, too wide: ${widths.filterValues { it > room }}", widths.values.all { it <= room })
    }
}
