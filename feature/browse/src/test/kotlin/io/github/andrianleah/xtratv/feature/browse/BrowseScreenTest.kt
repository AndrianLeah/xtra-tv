package io.github.andrianleah.xtratv.feature.browse

import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotFocused
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.isFocused
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.text.TextLayoutResult
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class BrowseScreenTest {
    @get:Rule val compose = createComposeRule()

    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "Chess", 10, null, null)
    private fun category(name: String) = Category(name, name, null, 1_000)
    private fun live(vararg logins: String, more: More = More.End) = Paged.Ready(logins.map(::stream), more)
    private fun categories(vararg names: String, more: More = More.End) = Paged.Ready(names.map(::category), more)

    private fun show(
        state: MutableState<BrowseState>,
        lastCategory: String? = null,
        onTab: (BrowseTab) -> Unit = {},
        onRetry: () -> Unit = {},
        onStream: (LiveStream, List<LiveStream>) -> Unit = { _, _ -> },
        onOrder: (StreamOrder) -> Unit = {},
        onLanguage: (StreamLanguage?) -> Unit = {},
        onMoreLive: () -> Unit = {},
        onMoreCategories: () -> Unit = {},
    ) {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    BrowseContent(
                        state.value, lastStream = null, lastCategory = lastCategory, onTab = onTab, onStream = onStream, onCategory = {}, onRetry = onRetry,
                        onOrder = onOrder, onLanguage = onLanguage, onMoreLive = onMoreLive, onMoreCategories = onMoreCategories,
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun show(
        state: BrowseState,
        onTab: (BrowseTab) -> Unit = {},
        onRetry: () -> Unit = {},
        onStream: (LiveStream, List<LiveStream>) -> Unit = { _, _ -> },
        onLanguage: (StreamLanguage?) -> Unit = {},
        onMoreLive: () -> Unit = {},
    ): MutableState<BrowseState> = mutableStateOf(state).also { show(it, onTab = onTab, onRetry = onRetry, onStream = onStream, onLanguage = onLanguage, onMoreLive = onMoreLive) }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    @Test
    fun openingALiveStreamGivesTheList() {
        var opened: Pair<String, List<String>>? = null
        show(BrowseState(BrowseTab.Live, live("a", "b")), onStream = { stream, list -> opened = stream.login to list.map { it.login } })
        compose.onNodeWithTag("card-a").assertIsFocused().performKeyInput { pressKey(Key.DirectionCenter) }
        compose.waitForIdle()
        assertEquals("a" to listOf("a", "b"), opened)
    }

    @Test
    fun liveTabFocusesTheFirstCard() {
        show(BrowseState(BrowseTab.Live, live("a", "b")))
        compose.onNodeWithTag("card-a").assertIsFocused()
    }

    /** Opened "b", then a raid led to a channel the list does not have: Back focuses "b", not the first card. */
    @Test
    fun aRaidedChannelOutsideTheListGivesTheFocusToTheOneOpened() {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    BrowseContent(
                        BrowseState(BrowseTab.Live, live("a", "b", "c")), lastStream = "b", lastCategory = null, onTab = {}, onStream = { _, _ -> },
                        onCategory = {}, onRetry = {}, lastWatched = "raided",
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-b").assertIsFocused()
    }

    @Test
    fun categoriesTabShowsTheGrid() {
        show(BrowseState(BrowseTab.Categories, live("a"), categories("Chess", "Art")))
        compose.onNodeWithTag("category-Chess").assertIsFocused()
        compose.onNodeWithTag("category-Art").assertExists()
        compose.onNodeWithTag("card-a").assertDoesNotExist()
    }

    /** Up from the grid lands on the tab in use, not on whichever chip is nearest (seen on the emulator). */
    @Test
    fun upFromTheGridLandsOnTheSelectedTab() {
        show(BrowseState(BrowseTab.Live, live("a", "b", "c", "d")))
        // The first card sits under both chips and Categories is nearer to its middle: Up must still land on Live, the tab in use.
        compose.onNodeWithTag("card-a").assertIsFocused()
        press(Key.DirectionUp)
        compose.onNodeWithTag("tab-1").assertIsNotFocused()
        compose.onNodeWithTag("tab-0").assertIsFocused()
    }

    @Test
    fun tabsSwitchWithOk() {
        var picked: BrowseTab? = null
        show(BrowseState(BrowseTab.Live, live("a")), onTab = { picked = it })
        compose.onNodeWithTag("tab-1").performClick()
        assertEquals(BrowseTab.Categories, picked)
    }

    @Test
    fun cannotReachTwitchOffersRetry() {
        var retried = false
        show(BrowseState(BrowseTab.Live, Paged.Unreachable), onRetry = { retried = true })
        compose.onNodeWithText("Try again").assertIsFocused().performClick()
        assertTrue(retried)
    }

    /** The empty and the unreachable states are the one message: its shape is 260. */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = show(BrowseState(BrowseTab.Live, Paged.Empty))
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        compose.runOnIdle { state.value = BrowseState(BrowseTab.Live, Paged.Unreachable) }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
    }

    /** The tabs sit 24 px under the title (y 184; the file draws 186) and the first row of cards at y 300, as the design file draws them. */
    @Test
    fun tabsAndGridSitWhereTheDesignFileDrawsThem() {
        show(BrowseState(BrowseTab.Live, live("a", "b")))
        assertEquals(184.px.value, compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(116.px.value, compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot().left.value, 1f)
        assertEquals(300.px.value, compose.onNodeWithTag("card-a").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** The message starts `state-tabs` under content-top: y 240 + 40. */
    @Test
    fun theMessageSitsUnderTheTabs() {
        show(BrowseState(BrowseTab.Live, Paged.Empty))
        assertEquals(280.px.value, compose.onNodeWithTag("state-message").getUnclippedBoundsInRoot().top.value, 1f)
    }

    /** Pair 06/07/08: the tab group's pill top at the file's 186: 24 under the title (the file draws 25). */
    @Test
    fun theTabsStandUnderTheTitleAsTheFileDrawsThem() {
        show(BrowseState(BrowseTab.Live, live("a")))
        val title = compose.onNodeWithText("Browse").getUnclippedBoundsInRoot()
        val tab = compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot()
        assertEquals(24.px.value, (tab.top - title.bottom).value, 0.01f)
    }

    /** Mockups "Browse — Live" and "Browse — Live in Italiano": the pill says the order, then the one language or how many. */
    @Test
    fun thePillSaysTheChoice() {
        val state = show(BrowseState(BrowseTab.Live, live("a"), languages = setOf(StreamLanguage.IT)))
        compose.onNodeWithTag("choice-pill").assertTextEquals("Most viewers · Italiano")

        compose.runOnIdle { state.value = state.value.copy(order = StreamOrder.RecentlyStarted, languages = setOf(StreamLanguage.IT, StreamLanguage.DE)) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Recently started · 2 languages")

        compose.runOnIdle { state.value = state.value.copy(order = StreamOrder.MostViewers, languages = emptySet()) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Most viewers")
    }

    /** Only the live streams have an order and languages. */
    @Test
    fun noPillOnCategoriesAndFollowed() {
        val state = show(BrowseState(BrowseTab.Categories, live("a"), categories("Chess"), followed = Paged.Ready(listOf(category("Art")), More.End)))
        compose.onNodeWithTag("category-Chess").assertExists()
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()

        compose.runOnIdle { state.value = state.value.copy(tab = BrowseTab.Followed) }
        compose.waitForIdle()
        compose.onNodeWithTag("category-Art").assertExists()
        compose.onNodeWithTag("choice-pill").assertDoesNotExist()

        compose.runOnIdle { state.value = state.value.copy(tab = BrowseTab.Live) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertExists()
    }

    /** Followed shows only while someone is signed in; a Followed tab saved earlier shows Live then. */
    @Test
    fun noFollowedTabWhenSignedOut() {
        val state = show(BrowseState(BrowseTab.Followed, live("a"), followed = null))
        compose.onNodeWithText("Followed").assertDoesNotExist()
        compose.onNodeWithTag("tab-2").assertDoesNotExist()
        compose.onNodeWithTag("card-a").assertIsFocused()
        compose.onNodeWithTag("choice-pill").assertExists()

        compose.runOnIdle { state.value = state.value.copy(followed = Paged.Ready(listOf(category("Art")), More.End)) }
        compose.waitForIdle()
        compose.onNodeWithTag("tab-2").assertTextEquals("Followed")
        compose.onNodeWithTag("category-Art").assertExists()
    }

    /** In Polish the Followed tab says what the empty message under it says, "Obserwowane kategorie": whole on one line, with the pill still on the screen. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    @Config(qualifiers = "pl-w960dp-h540dp-xhdpi")
    fun polishTabsShowWhole() {
        show(BrowseState(BrowseTab.Live, live("a"), followed = Paged.Ready(listOf(category("Art")), More.End)))
        val tab = compose.onNodeWithTag("tab-2")
        tab.assertTextEquals("Obserwowane kategorie")
        val results = mutableListOf<TextLayoutResult>()
        val _ = tab.fetchSemanticsNode().config[SemanticsActions.GetTextLayoutResult].action?.invoke(results)
        // A text with maxLines = 1 reports one line even when it is cut: whole means the line reaches the string's end and ends inside the text's box (didOverflowWidth compares with the paragraph's constraint, not the box).
        val layout = results.single()
        assertTrue("cut: the line ends at ${layout.getLineEnd(0)} of ${layout.layoutInput.text.length}", layout.getLineEnd(0) == layout.layoutInput.text.length)
        assertTrue("overflows: the line reaches ${layout.getLineRight(0)} of ${layout.size.width} px", layout.getLineRight(0) <= layout.size.width + 0.5f)
        val pill = compose.onNodeWithTag("choice-pill").getUnclippedBoundsInRoot()
        val screen = compose.onRoot().getUnclippedBoundsInRoot()
        assertTrue("the pill ends at ${pill.right}, the screen at ${screen.right}", pill.right <= screen.right)
    }

    /** Mockup "Browse — follows no category": it says so, and Categories (focused) opens that tab. */
    @Test
    fun followingNoCategorySaysSoAndOffersCategories() {
        var picked: BrowseTab? = null
        show(BrowseState(BrowseTab.Followed, live("a"), followed = Paged.Empty), onTab = { picked = it })
        compose.onNodeWithText("You don’t follow any category yet").assertIsDisplayed()
        compose.onNodeWithText("Follow a category from its page, and it shows here with how many are watching it.").assertIsDisplayed()
        compose.onNode(isFocused()).assertTextEquals("Categories")
        compose.onNodeWithTag("tab-1").assertIsNotFocused()

        press(Key.DirectionCenter)

        assertEquals(BrowseTab.Categories, picked)
    }

    /** Nobody live in the languages chosen: it names them, and All languages (focused) clears them. */
    @Test
    fun nobodyInALanguageOffersAllLanguages() {
        var picked: StreamLanguage? = StreamLanguage.EN
        val state = show(BrowseState(BrowseTab.Live, Paged.Empty, languages = setOf(StreamLanguage.IT)), onLanguage = { picked = it })
        compose.onNodeWithText("Nobody is live in Italiano right now").assertIsDisplayed()
        compose.onNodeWithText("Someone may be live in another language.").assertIsDisplayed()
        compose.onNodeWithText("All languages").assertIsFocused()

        press(Key.DirectionCenter)
        assertEquals(null, picked)

        compose.runOnIdle { state.value = state.value.copy(languages = setOf(StreamLanguage.IT, StreamLanguage.DE)) }
        compose.waitForIdle()
        compose.onNodeWithText("Nobody is live in 2 languages right now").assertIsDisplayed()

        compose.runOnIdle { state.value = state.value.copy(languages = emptySet()) }
        compose.waitForIdle()
        compose.onNodeWithText("Nothing to show right now").assertIsDisplayed()
        compose.onNodeWithText("Someone may be live in another language.").assertDoesNotExist()
        compose.onNodeWithText("All languages").assertDoesNotExist()
    }

    /** Back from a category unfollowed on its page: Followed's quiet reload takes its card, and the focus goes to the next one. */
    @Test
    fun unfollowedCategoryHandsTheFocusOn() {
        val state = mutableStateOf(BrowseState(BrowseTab.Followed, live("a"), followed = Paged.Ready(listOf(category("Art"), category("Chess"), category("Retro")), More.End)))
        show(state, lastCategory = "Chess")
        compose.onNodeWithTag("category-Chess").assertIsFocused()

        compose.runOnIdle { state.value = state.value.copy(followed = Paged.Ready(listOf(category("Art"), category("Retro")), More.End)) }
        compose.waitForIdle()

        compose.onNodeWithTag("category-Chess").assertDoesNotExist()
        compose.onNodeWithTag("category-Retro").assertIsFocused()
    }

    /** Mockup "Browse — Order and language": the orders, then All languages, the app's language and the rest by their own names. */
    @Test
    fun thePanelHasTheOrdersThenTheLanguagesTheAppsFirst() {
        show(BrowseState(BrowseTab.Live, live("a"), order = StreamOrder.Recommended))
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Order and language").assertIsDisplayed()
        compose.onNodeWithTag("choice-order-Recommended").assertIsFocused().assertIsSelected()
        compose.onNodeWithTag("choice-lang-all").assertTextEquals("All languages").assertIsSelected()
        val top = { key: String -> compose.onNodeWithTag("choice-$key").getUnclippedBoundsInRoot().top.value }
        assertTrue(top("order-MostViewers") < top("order-RecentlyStarted"))
        assertTrue(top("order-Recommended") < top("lang-all"))
        assertTrue(top("lang-all") < top("lang-EN"))
        assertTrue(top("lang-EN") < top("lang-ASL"))
        compose.onNodeWithTag("choice-lang-ASL").assertTextEquals("American Sign Language")
    }

    /** A pick reloads the list behind the panel: the focus stays on the row picked, and Back puts it on the pill. */
    @Test
    fun reloadingKeepsTheFocusInThePanel() {
        val state = mutableStateOf(BrowseState(BrowseTab.Live, live("a", "b")))
        show(
            state,
            onOrder = { order -> state.value = state.value.copy(order = order, live = Paged.Loading) },
            onLanguage = { language -> state.value = state.value.copy(languages = setOfNotNull(language), live = Paged.Loading) },
        )
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-order-MostViewers").assertIsFocused()

        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.runOnIdle { state.value = state.value.copy(live = live("c", "d")) }
        compose.waitForIdle()

        compose.onNodeWithTag("choice-order-RecentlyStarted").assertIsFocused().assertIsSelected()
        compose.onNodeWithTag("card-c").assertIsNotFocused()

        // All languages, then English, the app's: nobody is live in it, and All languages behind the panel takes no focus either.
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.runOnIdle { state.value = state.value.copy(live = Paged.Empty) }
        compose.waitForIdle()

        compose.onNodeWithTag("choice-lang-EN").assertIsFocused().assertIsSelected()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Recently started · English")

        press(Key.Back)
        compose.onNodeWithTag("choice-lang-EN").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    /** Closing the panel puts the focus on the pill, not on the grid, and a list that arrives after leaves it there. */
    @Test
    fun closingThePanelFocusesThePill() {
        val state = show(BrowseState(BrowseTab.Live, live("a", "b")))
        compose.onNodeWithTag("card-a").assertIsFocused()
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()
        compose.onNodeWithTag("choice-order-MostViewers").assertIsFocused()

        press(Key.Back)

        compose.onNodeWithTag("choice-order-MostViewers").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
        compose.onNodeWithTag("card-a").assertIsNotFocused()

        compose.runOnIdle { state.value = state.value.copy(live = Paged.Loading) }
        compose.waitForIdle()
        compose.runOnIdle { state.value = state.value.copy(live = live("c")) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertIsFocused()

        // OK on the Live tab enters the list again.
        press(Key.DirectionLeft)
        press(Key.DirectionLeft)
        compose.onNodeWithTag("tab-0").assertIsFocused()
        press(Key.DirectionCenter)
        compose.onNodeWithTag("card-c").assertIsFocused()
    }

    /** Mockup "Browse — Live, the next channels loading below": a card of the last row asks for the next page. */
    @Test
    fun theLastRowAsksForMore() {
        var asked = 0
        show(BrowseState(BrowseTab.Live, live("a", "b", more = More.Idle)), onMoreLive = { asked++ })
        compose.onNodeWithTag("card-a").assertIsFocused()
        assertEquals(1, asked)
    }

    /** Mockup "Browse — Live, the next channels didn't load": it says so, and Try again asks again. */
    @Test
    fun aNextPageThatFailedOffersTryAgain() {
        var retried = 0
        val state = show(BrowseState(BrowseTab.Live, live("a", "b", more = More.Failed)), onRetry = { retried++ })
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more channels")
        press(Key.DirectionDown)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(1, retried)

        compose.runOnIdle { state.value = state.value.copy(tab = BrowseTab.Categories, categories = categories("Chess", more = More.Failed)) }
        compose.waitForIdle()
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more categories")
    }

    /** While they load, the categories show the places of box art (sixteen, as in Show all), not of streams. */
    @Test
    fun categoriesLoadWithTheirOwnPlaceholders() {
        val state = mutableStateOf(BrowseState(tab = BrowseTab.Categories))
        show(state)
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(16)
        compose.runOnIdle { state.value = BrowseState(tab = BrowseTab.Followed, followed = Paged.Loading) }
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(16)
        compose.runOnIdle { state.value = BrowseState(tab = BrowseTab.Live) }
        compose.onAllNodesWithTag("grid-placeholder").assertCountEquals(8)
    }
}
