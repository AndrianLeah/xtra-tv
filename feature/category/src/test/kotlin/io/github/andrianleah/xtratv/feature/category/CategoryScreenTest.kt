package io.github.andrianleah.xtratv.feature.category

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsFocused
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.pressKey
import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.designsystem.XtraTvTheme
import io.github.andrianleah.xtratv.core.designsystem.px
import io.github.andrianleah.xtratv.core.model.CategoryInfo
import io.github.andrianleah.xtratv.core.model.Clip
import io.github.andrianleah.xtratv.core.model.ClipPeriod
import io.github.andrianleah.xtratv.core.model.FollowStatus
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.model.Video
import io.github.andrianleah.xtratv.core.model.VideoOrder
import io.github.andrianleah.xtratv.core.model.VideoType
import io.github.andrianleah.xtratv.core.player.ResumePositions
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.twitch.CategoryFollowSource
import io.github.andrianleah.xtratv.core.twitch.CategorySource
import io.github.andrianleah.xtratv.core.twitch.FollowState
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import java.time.Clock

@OptIn(ExperimentalTestApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w960dp-h540dp-xhdpi")
class CategoryScreenTest {
    @get:Rule val compose = createComposeRule()

    private val chess = CategoryInfo("Chess", "Chess", null, 18_100, 1_200)
    private fun stream(login: String) = LiveStream(login, login, login, null, "title", null, 10, null, null)
    private fun video(id: String) = Video(id, "Blitz $id", 3_600, null, 9_100, null, "rookplays", "rookplays")
    private fun clip(slug: String) = Clip(slug, "Mate in one", 28, 41_000, "kairo_tv", null, null, "rookplays", "rookplays")
    private fun live(vararg logins: String, more: More = More.End) = Paged.Ready(logins.map(::stream), more)

    /** Whatever the page was told, by the name of the call. */
    private val calls = mutableListOf<String>()

    private fun show(
        state: MutableState<CategoryState>,
        follow: MutableState<FollowState> = mutableStateOf(FollowState.Hidden),
        lastOpened: String? = null,
        onStream: (LiveStream, List<LiveStream>) -> Unit = { _, _ -> },
        onClip: (Clip) -> Unit = {},
    ) {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    CategoryContent(
                        title = "Chess",
                        state = state.value,
                        lastOpened = lastOpened,
                        onTab = { calls += "tab $it" },
                        onStream = onStream,
                        onVideo = { calls += "video ${it.id}" },
                        onClip = onClip,
                        onRetry = { calls += "retry" },
                        follow = follow.value,
                        onFollow = { calls += "follow" },
                        onUnfollow = { calls += "unfollow" },
                        onRetryFollow = { calls += "retry follow" },
                        onOrder = { calls += "order $it" },
                        onVideoType = { calls += "type $it" },
                        onVideoOrder = { calls += "video order $it" },
                        onPeriod = { calls += "period $it" },
                        onLanguage = { calls += "language $it" },
                        onMore = { calls += "more" },
                    )
                }
            }
        }
        compose.waitForIdle()
    }

    private fun show(state: CategoryState, follow: FollowState = FollowState.Hidden): MutableState<CategoryState> =
        mutableStateOf(state).also { show(it, mutableStateOf(follow)) }

    private fun press(key: Key) {
        compose.onRoot().performKeyInput { pressKey(key) }
        compose.waitForIdle()
    }

    private fun hasTextMatching(pattern: Regex) =
        SemanticsMatcher("text matches $pattern") { node -> node.config.getOrNull(SemanticsProperties.Text).orEmpty().any { pattern.matches(it.text) } }

    private fun top(tag: String) = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().top.value

    /** Mockup "Category — Live": the name, then "18.1K viewers · 1.2K channels live" under it. */
    @Test
    fun theHeaderShowsViewersAndChannels() {
        show(CategoryState(info = chess, live = live("a")))
        compose.onNodeWithText("Chess").assertIsDisplayed()
        compose.onNodeWithText("18.1K viewers · 1.2K channels live").assertIsDisplayed()
        assertTrue(compose.onNodeWithText("18.1K viewers · 1.2K channels live").getUnclippedBoundsInRoot().top > compose.onNodeWithText("Chess").getUnclippedBoundsInRoot().bottom)
    }

    /** Twitch does not always say how many channels are live: the viewers alone, then. */
    @Test
    fun withoutChannelsOnlyViewers() {
        show(CategoryState(info = chess.copy(channels = null), live = live("a")))
        compose.onNodeWithText("18.1K viewers").assertIsDisplayed()
        compose.onNodeWithText("channels live", substring = true).assertDoesNotExist()
    }

    /** Until Twitch answers, the route's name stands alone: no count yet. */
    @Test
    fun beforeTheHeaderLoadsTheNameShows() {
        show(CategoryState(live = live("a")))
        compose.onNodeWithText("Chess").assertIsDisplayed()
        compose.onAllNodes(hasTextMatching(Regex("""\d+(\.\d)?K? viewers.*"""))).assertCountEquals(0)
    }

    /**
     * As the channel page: the box art (132 × 176) ends at content-top, the name at the title's top, the tabs 28 under
     * content-top and the first row of cards at 384, 4 below the channel page's 380, under this page's taller pill.
     */
    @Test
    fun theFirstRowSitsFourBelowTheChannelsUnderTheTallerPill() {
        show(CategoryState(info = chess, live = live("a", "b")))
        compose.onNodeWithTag("box-art").assertWidthIsEqualTo(132.px).assertHeightIsEqualTo(176.px)
        assertEquals(240.px.value, compose.onNodeWithTag("box-art").getUnclippedBoundsInRoot().bottom.value, 1f)
        assertEquals(116.px.value, compose.onNodeWithTag("box-art").getUnclippedBoundsInRoot().left.value, 1f)
        assertEquals(84.px.value, compose.onNodeWithText("Chess").getUnclippedBoundsInRoot().top.value, 1f)
        assertEquals(268.px.value, top("tab-0"), 1f)
        assertEquals(116.px.value, compose.onNodeWithTag("tab-0").getUnclippedBoundsInRoot().left.value, 1f)
        assertEquals(384.px.value, top("card-a"), 1f)
    }

    /** The list's viewport starts where the tabs and the pill end, so scrolled cards never draw over them. */
    @Test
    fun theListStartsUnderTheTabs() {
        val state = show(CategoryState(info = chess, live = live("a", "b")))
        fun check(what: String, grid: String) {
            val start = compose.onNodeWithTag(grid).getUnclippedBoundsInRoot().top.value
            for (tag in listOf("tab-0", "choice-pill")) {
                val bottom = compose.onNodeWithTag(tag).getUnclippedBoundsInRoot().bottom.value
                assertTrue("$what: grid at $start, $tag ends at $bottom", start >= bottom - 0.5f)
            }
        }
        check("Live", "stream-grid")

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Videos, videos = Paged.Ready(listOf(video("1")), More.End)) }
        compose.waitForIdle()
        check("Videos", "card-grid")

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Clips, clips = Paged.Ready(listOf(clip("s1")), More.End)) }
        compose.waitForIdle()
        check("Clips", "card-grid")
    }

    /** Mockups "Category — Live", "— Videos", "— Clips": each tab's pill says its choices, then the languages. */
    @Test
    fun eachTabHasItsPill() {
        val state = show(CategoryState(info = chess, live = live("a")))
        compose.onNodeWithTag("tab-0").assertTextEquals("Live")
        compose.onNodeWithTag("tab-1").assertTextEquals("Videos")
        compose.onNodeWithTag("tab-2").assertTextEquals("Clips")
        compose.onNodeWithTag("choice-pill").assertTextEquals("Most viewers")

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Videos, videos = Paged.Ready(listOf(video("1")), More.End)) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Past broadcasts · Newest first")

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Clips, clips = Paged.Ready(listOf(clip("s1")), More.End)) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Last week")

        compose.runOnIdle { state.value = state.value.copy(languages = setOf(StreamLanguage.IT)) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Last week · Italiano")

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Videos, videoType = VideoType.Highlight, videoOrder = VideoOrder.MostViewed) }
        compose.waitForIdle()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Highlights · Most viewed · Italiano")

        compose.onNodeWithTag("tab-0").performClick()
        assertEquals(listOf("tab Live"), calls)
    }

    /** Mockup "Category — Videos panel": Type, then Order, then the languages; a pick says which. */
    @Test
    fun theVideosPanelHasTypeOrderAndLanguage() {
        show(CategoryState(CategoryTab.Videos, chess, videos = Paged.Ready(listOf(video("1")), More.End)))
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("choice-type-Archive").assertIsFocused().assertIsSelected().assertTextEquals("Past broadcasts")
        compose.onNodeWithTag("choice-type-Highlight").assertTextEquals("Highlights")
        compose.onNodeWithTag("choice-type-Upload").assertTextEquals("Uploads")
        compose.onNodeWithTag("choice-video-order-Newest").assertIsSelected().assertTextEquals("Newest first")
        compose.onNodeWithTag("choice-video-order-MostViewed").assertTextEquals("Most viewed")
        compose.onNodeWithTag("choice-lang-all").assertIsSelected().assertTextEquals("All languages")
        assertTrue(top("choice-type-Archive") < top("choice-type-Highlight"))
        assertTrue(top("choice-type-Upload") < top("choice-video-order-Newest"))
        assertTrue(top("choice-video-order-MostViewed") < top("choice-lang-all"))
        assertTrue(top("choice-lang-all") < top("choice-lang-EN"))
        compose.onNodeWithText("Type").assertIsDisplayed()
        compose.onNodeWithText("Order").assertIsDisplayed()

        press(Key.DirectionDown)
        press(Key.DirectionCenter)
        compose.onNodeWithTag("choice-video-order-MostViewed").performClick()
        compose.waitForIdle()
        assertEquals(listOf("type Highlight", "video order MostViewed"), calls)

        // Back closes it, onto the pill.
        press(Key.Back)
        compose.onNodeWithTag("choice-type-Archive").assertDoesNotExist()
        compose.onNodeWithTag("choice-pill").assertIsFocused()
    }

    /** Mockup "Category — Clips panel": the periods with Last 24 hours first, then the languages; Last week chosen. */
    @Test
    fun theClipsPanelStartsWithLastDay() {
        show(CategoryState(CategoryTab.Clips, chess, clips = Paged.Ready(listOf(clip("s1")), More.End), languages = setOf(StreamLanguage.IT)))
        compose.onNodeWithTag("choice-pill").performClick()
        compose.waitForIdle()

        compose.onNodeWithTag("choice-period-LastDay").assertTextEquals("Last 24 hours")
        compose.onNodeWithTag("choice-period-LastWeek").assertIsFocused().assertIsSelected()
        assertTrue(top("choice-period-LastDay") < top("choice-period-LastWeek"))
        assertTrue(top("choice-period-LastWeek") < top("choice-period-LastMonth"))
        assertTrue(top("choice-period-LastMonth") < top("choice-period-AllTime"))
        assertTrue(top("choice-period-AllTime") < top("choice-lang-all"))
        compose.onNodeWithTag("choice-lang-all").assertIsNotSelected()
        compose.onNodeWithText("Period").assertIsDisplayed()

        press(Key.DirectionUp)
        press(Key.DirectionCenter)
        assertEquals(listOf("period ${ClipPeriod.LastDay}"), calls)
    }

    /** Mockup "Category — nobody in Italiano": it names the category and the languages, and All languages (focused) clears them. */
    @Test
    fun nobodyInALanguageOffersAllLanguages() {
        val state = show(CategoryState(info = chess, live = Paged.Empty, languages = setOf(StreamLanguage.IT)))
        compose.onNodeWithText("Nobody streams Chess in Italiano right now").assertIsDisplayed()
        compose.onNodeWithText("Someone may be live in another language.").assertIsDisplayed()
        compose.onNodeWithTag("choice-pill").assertTextEquals("Most viewers · Italiano")
        compose.onNodeWithText("All languages").assertIsFocused()

        press(Key.DirectionCenter)
        assertEquals(listOf("language null"), calls)

        compose.runOnIdle { state.value = state.value.copy(languages = setOf(StreamLanguage.IT, StreamLanguage.DE)) }
        compose.waitForIdle()
        compose.onNodeWithText("Nobody streams Chess in 2 languages right now").assertIsDisplayed()

        // Nobody live in any language: it says so, with nothing to clear.
        compose.runOnIdle { state.value = state.value.copy(languages = emptySet()) }
        compose.waitForIdle()
        compose.onNodeWithText("Nobody is live in Chess right now").assertIsDisplayed()
        compose.onNodeWithText("Someone may be live in another language.").assertDoesNotExist()
        compose.onNodeWithText("All languages").assertDoesNotExist()
    }

    /** Mockup "Category — unfollow": Following asks first, with the category's own words; Cancel has the focus and Follow gets it back. */
    @Test
    fun unfollowAsksFirstWithCancelFocused() {
        show(CategoryState(info = chess, live = live("a")), FollowState.Shown("game-1", followed = true))
        compose.onNodeWithText("Following").performClick()
        compose.waitForIdle()

        compose.onNodeWithText("Unfollow Chess?").assertIsDisplayed()
        compose.onNodeWithText("It leaves your followed categories in Browse.").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsFocused()
        press(Key.DirectionCenter)

        compose.onNodeWithText("Unfollow Chess?").assertDoesNotExist()
        compose.onNodeWithText("Following").assertIsFocused()
        assertEquals(emptyList<String>(), calls)

        press(Key.DirectionCenter)
        compose.onNodeWithText("Unfollow").performClick()
        compose.waitForIdle()
        assertEquals(listOf("unfollow"), calls)
        compose.onNodeWithText("Unfollow Chess?").assertDoesNotExist()
    }

    @Test
    fun followFollowsAndIsHiddenUntilKnown() {
        val follow = mutableStateOf<FollowState>(FollowState.Hidden)
        show(mutableStateOf(CategoryState(info = chess, live = live("a"))), follow)
        compose.onNodeWithText("Follow").assertDoesNotExist()

        compose.runOnIdle { follow.value = FollowState.Shown("game-1", followed = false) }
        compose.waitForIdle()
        compose.onNodeWithText("Follow").performClick()
        assertEquals(listOf("follow"), calls)
    }

    /** Focus starts on the first card; OK opens the player with what is loaded of Live as its list. */
    @Test
    fun aStreamOpensWithTheLoadedList() {
        var opened: Pair<String, List<String>>? = null
        show(mutableStateOf(CategoryState(info = chess, live = live("a", "b", "c", more = More.Idle))), onStream = { stream, list -> opened = stream.login to list.map { it.login } })
        compose.onNodeWithTag("card-a").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("a" to listOf("a", "b", "c"), opened)
    }

    /** Back from a stream lands on the card you opened, as on Following (the search page's test, moved). */
    @Test
    fun comingBackFocusesTheStreamYouOpened() {
        show(mutableStateOf(CategoryState(info = chess, live = live("a", "b", "c"))), lastOpened = "c")
        compose.onNodeWithTag("card-c").assertIsFocused()
    }

    /** Opened "b", then a raid led to a channel the list does not have: Back focuses "b", not the first card. */
    @Test
    fun aRaidedChannelOutsideTheListGivesTheFocusToTheOneOpened() {
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    CategoryContent(
                        "Chess", CategoryState(info = chess, live = live("a", "b", "c")), lastOpened = "b", onTab = {}, onStream = { _, _ -> },
                        onVideo = {}, onClip = {}, onRetry = {}, lastWatched = "raided",
                    )
                }
            }
        }
        compose.waitForIdle()
        compose.onNodeWithTag("card-b").assertIsFocused()
    }

    /** A clip opens its channel's clip; its card says whose it is and how often it was watched. */
    @Test
    fun aClipOpensItsChannelsClip() {
        var opened: Clip? = null
        show(mutableStateOf(CategoryState(CategoryTab.Clips, chess, clips = Paged.Ready(listOf(clip("mate-1")), More.End))), onClip = { opened = it })
        compose.onNodeWithText("rookplays · 41K views").assertIsDisplayed()
        compose.onNodeWithTag("clip-mate-1").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals("mate-1", opened?.slug)
        assertEquals("rookplays", opened?.channelLogin)
    }

    @Test
    fun aVideoSaysWhoseItIs() {
        show(CategoryState(CategoryTab.Videos, chess, videos = Paged.Ready(listOf(video("1")), More.End)))
        compose.onNodeWithText("rookplays · 9.1K views").assertIsDisplayed()
        compose.onNodeWithTag("video-1").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("video 1"), calls)
    }

    /** Mockup "Browse — Live, the next channels didn't load", on each tab: it says so, and Try again asks again. */
    @Test
    fun aNextPageThatFailedSaysWhichAndOffersTryAgain() {
        val state = show(CategoryState(info = chess, live = live("a", "b", more = More.Failed)))
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more channels")
        press(Key.DirectionDown)
        compose.onNodeWithTag("more-retry").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("retry"), calls)

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Videos, videos = Paged.Ready(listOf(video("1")), More.Failed)) }
        compose.waitForIdle()
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more videos")

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Clips, clips = Paged.Ready(listOf(clip("s1")), More.Failed)) }
        compose.waitForIdle()
        compose.onNodeWithTag("more-failed").assertTextEquals("Couldn’t load more clips")
    }

    /** No videos or clips of the choice: it says so, naming the languages if any; the focus stays on the tabs. */
    @Test
    fun emptyVideosAndClipsSaySo() {
        val state = show(CategoryState(CategoryTab.Videos, chess, videos = Paged.Empty))
        compose.onNodeWithText("No videos of this kind yet").assertIsDisplayed()
        compose.onNodeWithTag("tab-1").assertIsFocused()

        compose.runOnIdle { state.value = state.value.copy(languages = setOf(StreamLanguage.IT)) }
        compose.waitForIdle()
        compose.onNodeWithText("No videos in Italiano yet").assertIsDisplayed()

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Clips, clips = Paged.Empty) }
        compose.waitForIdle()
        compose.onNodeWithText("No clips in Italiano in this period").assertIsDisplayed()

        compose.runOnIdle { state.value = state.value.copy(languages = emptySet()) }
        compose.waitForIdle()
        compose.onNodeWithText("No clips in this period").assertIsDisplayed()
    }

    /** No videos or clips in the languages chosen: as on Live, All languages (focused) clears them. */
    @Test
    fun noVideosInALanguageOffersAllLanguages() {
        val state = show(CategoryState(CategoryTab.Videos, chess, videos = Paged.Empty, languages = setOf(StreamLanguage.IT)))
        compose.onNodeWithText("No videos in Italiano yet").assertIsDisplayed()
        compose.onNodeWithText("All languages").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("language null"), calls)

        compose.runOnIdle { state.value = state.value.copy(tab = CategoryTab.Clips, clips = Paged.Empty) }
        compose.waitForIdle()
        compose.onNodeWithText("No clips in Italiano in this period").assertIsDisplayed()
        compose.onNodeWithText("All languages").assertIsFocused()
        press(Key.DirectionCenter)
        assertEquals(listOf("language null", "language null"), calls)

        // Nothing in any language: no button.
        compose.runOnIdle { state.value = state.value.copy(languages = emptySet()) }
        compose.waitForIdle()
        compose.onNodeWithText("No clips in this period").assertIsDisplayed()
        compose.onNodeWithText("All languages").assertDoesNotExist()
    }

    /** A video watched halfway has the accent bar along its preview's bottom; one never watched has none. */
    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun aVideoShowsHowMuchWasWatched() {
        var accent = Color.Unspecified
        val videos = Paged.Ready(listOf(video("1"), video("2"), video("3")), More.End)
        compose.setContent {
            TvMode {
                XtraTvTheme {
                    accent = MaterialTheme.colorScheme.primary
                    CategoryContent(
                        "Chess", CategoryState(CategoryTab.Videos, chess, videos = videos, watched = mapOf("2" to 0.5f)), null,
                        onTab = {}, onStream = { _, _ -> }, onVideo = {}, onClip = {}, onRetry = {},
                    )
                }
            }
        }
        compose.waitForIdle()
        // Inside the 8 px bar along the preview's bottom, clear of its round corner and short of half its width.
        fun bar(tag: String): Color {
            val image = compose.onNodeWithTag(tag).captureToImage().toPixelMap()
            return image[image.width / 10, image.height * 220 / 302]
        }
        val watched = bar("video-2")
        listOf(accent.red to watched.red, accent.green to watched.green, accent.blue to watched.blue).forEach { (e, a) -> assertEquals("$accent, not $watched", e, a, 0.02f) }
        assertTrue("no bar on a video never watched", bar("video-3") != watched)
    }

    @Test
    fun cannotReachTwitchOffersRetry() {
        show(CategoryState(info = chess, live = Paged.Unreachable))
        compose.onNodeWithText("Can’t reach Twitch").assertIsDisplayed()
        compose.onNodeWithText("Try again").assertIsFocused().performClick()
        assertEquals(listOf("retry"), calls)
    }

    /** The empty and the unreachable states are the one message, 260 across, under the tabs as on the channel page (the search page's test, grown). */
    @Test
    fun everyEmptyAndFailedStateIsTheStateMessage() {
        val state = show(CategoryState(info = chess, live = Paged.Empty))
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        assertEquals(392.px.value, top("state-message"), 1f)
        compose.runOnIdle { state.value = state.value.copy(live = Paged.Unreachable) }
        compose.waitForIdle()
        compose.onNodeWithTag("state-message").assertWidthIsEqualTo(260.px).assertHeightIsEqualTo(260.px)
        assertEquals(392.px.value, top("state-message"), 1f)
    }

    /** A card of the last row asks for the next page of the tab shown. */
    @Test
    fun theLastRowAsksForMore() {
        show(CategoryState(info = chess, live = live("a", "b", more = More.Idle)))
        compose.onNodeWithTag("card-a").assertIsFocused()
        assertEquals(listOf("more"), calls)
    }

    /** The screen's start asks Twitch again whether this person follows the category (it may have changed in Browse): once with the page's own first question. */
    @Test
    fun theScreenStartRefreshesFollow() {
        val asked = mutableListOf<String>()
        val follows = object : CategoryFollowSource {
            override suspend fun followStatus(login: String): FollowStatus? { asked += "status $login"; return FollowStatus("game-1", own = false, followed = false) }
            override suspend fun follow(channelId: String) = true
            override suspend fun unfollow(channelId: String) = true
        }
        val categories = object : CategorySource {
            override suspend fun info(name: String): CategoryInfo? = null
            override suspend fun streams(name: String, order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?) = Page<LiveStream>(emptyList(), null)
            override suspend fun videos(name: String, type: VideoType, order: VideoOrder, languages: Set<StreamLanguage>, cursor: String?) = Page<Video>(emptyList(), null)
            override suspend fun clips(name: String, period: ClipPeriod, languages: Set<StreamLanguage>, cursor: String?) = Page<Clip>(emptyList(), null)
        }
        val viewModel = CategoryViewModel(
            SavedStateHandle(mapOf("name" to "Chess", "displayName" to "Chess")), categories, follows, MemorySettingsStore(), object : ResumePositions {
                override suspend fun get(videoId: String): Long? = null
                override suspend fun set(videoId: String, ms: Long, durationMs: Long) = Unit
            },
            PendingFollows(), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined), Clock.systemUTC(),
        )
        compose.setContent { TvMode { XtraTvTheme { CategoryScreen(onStream = { _, _ -> }, onVideo = {}, onClip = {}, viewModel = viewModel) } } }
        compose.waitForIdle()
        assertEquals(2, asked.count { it == "status Chess" })
    }
}
