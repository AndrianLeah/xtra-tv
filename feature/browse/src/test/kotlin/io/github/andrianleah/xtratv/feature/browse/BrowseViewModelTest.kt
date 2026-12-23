package io.github.andrianleah.xtratv.feature.browse

import androidx.lifecycle.SavedStateHandle
import io.github.andrianleah.xtratv.core.model.Category
import io.github.andrianleah.xtratv.core.model.LiveStream
import io.github.andrianleah.xtratv.core.model.More
import io.github.andrianleah.xtratv.core.model.Page
import io.github.andrianleah.xtratv.core.model.Paged
import io.github.andrianleah.xtratv.core.model.StreamLanguage
import io.github.andrianleah.xtratv.core.model.StreamOrder
import io.github.andrianleah.xtratv.core.settings.MemorySettingsStore
import io.github.andrianleah.xtratv.core.settings.SettingsStore
import io.github.andrianleah.xtratv.core.settings.StreamLanguagesSetting
import io.github.andrianleah.xtratv.core.twitch.FollowedCategoriesSource
import io.github.andrianleah.xtratv.core.twitch.LIVE_LIST_AGE_MS
import io.github.andrianleah.xtratv.core.twitch.LiveStreamsSource
import io.github.andrianleah.xtratv.core.twitch.PendingFollows
import io.github.andrianleah.xtratv.core.twitch.SignedIn
import io.github.andrianleah.xtratv.core.twitch.TopCategoriesSource
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import java.io.IOException
import java.time.Clock
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

@OptIn(ExperimentalCoroutinesApi::class)
class BrowseViewModelTest {
    private val dispatcher = StandardTestDispatcher()
    private fun stream(login: String) = LiveStream(login, login, login, null, "title", "Chess", 10, null, null)
    private fun category(name: String, viewers: Int = 1_000) = Category(name, name, null, viewers)

    private class Account(var signedIn: Boolean = true) : SignedIn {
        override fun signedIn() = signedIn
    }

    /** One request for Browse's live streams. */
    private data class Asked(val order: StreamOrder, val languages: Set<StreamLanguage>, val cursor: String?)

    /** Answers with [answer] and keeps every request. */
    private class FakeLive(private val answer: (Asked) -> Page<LiveStream>) : LiveStreamsSource {
        val asked = mutableListOf<Asked>()
        override suspend fun liveStreams(order: StreamOrder, languages: Set<StreamLanguage>, cursor: String?): Page<LiveStream> =
            Asked(order, languages, cursor).also { asked += it }.let(answer)
    }

    private fun viewModel(
        live: LiveStreamsSource = LiveStreamsSource { _, _, _ -> Page(listOf(stream("a")), null) },
        top: TopCategoriesSource = TopCategoriesSource { Page(listOf(category("Chess")), null) },
        followed: FollowedCategoriesSource = FollowedCategoriesSource { emptyList() },
        settings: SettingsStore = MemorySettingsStore(),
        account: SignedIn = Account(),
        saved: SavedStateHandle = SavedStateHandle(),
        pending: PendingFollows = PendingFollows(),
        clock: Clock = Clock.systemUTC(),
    ) = BrowseViewModel(live, top, followed, settings, account, saved, pending, clock)

    /** The wall clock, moved by hand. */
    private class HandClock(var ms: Long = 0) : Clock() {
        override fun millis() = ms
        override fun instant(): Instant = Instant.ofEpochMilli(ms)
        override fun getZone(): ZoneId = ZoneOffset.UTC
        override fun withZone(zone: ZoneId): Clock = this
    }

    @Before fun setUp() = Dispatchers.setMain(dispatcher)
    @After fun tearDown() = Dispatchers.resetMain()

    /** The order and the languages chosen last time are the first request's: nothing is asked before they are known. */
    @Test
    fun liveAsksTheRememberedChoice() = runTest(dispatcher) {
        val settings = MemorySettingsStore().apply {
            set(BrowseOrderSetting, StreamOrder.RecentlyStarted)
            set(StreamLanguagesSetting, setOf(StreamLanguage.IT))
        }
        val live = FakeLive { Page(listOf(stream("a")), null) }
        val vm = viewModel(live, settings = settings)
        runCurrent()

        assertEquals(listOf(Asked(StreamOrder.RecentlyStarted, setOf(StreamLanguage.IT), null)), live.asked)
        assertEquals(StreamOrder.RecentlyStarted, vm.state.value.order)
        assertEquals(setOf(StreamLanguage.IT), vm.state.value.languages)
        assertEquals(Paged.Ready(listOf(stream("a")), More.End), vm.state.value.live)
    }

    @Test
    fun aNewOrderReloadsLive() = runTest(dispatcher) {
        val settings = MemorySettingsStore()
        val live = FakeLive { asked -> Page(listOf(stream(asked.order.name)), null) }
        val vm = viewModel(live, settings = settings)
        runCurrent()

        vm.chooseOrder(StreamOrder.Recommended)
        runCurrent()

        assertEquals(listOf(StreamOrder.MostViewers, StreamOrder.Recommended), live.asked.map { it.order })
        assertEquals(Paged.Ready(listOf(stream("Recommended")), More.End), vm.state.value.live)
        assertEquals(StreamOrder.Recommended, vm.state.value.order)
        assertEquals(StreamOrder.Recommended, settings.flow(BrowseOrderSetting).first())
    }

    /** The languages are one setting for every list (a category's too): a pick toggles one in or out of it. */
    @Test
    fun aLanguageReloadsLiveAndIsRememberedForEveryList() = runTest(dispatcher) {
        val settings = MemorySettingsStore()
        val live = FakeLive { Page(listOf(stream("a")), null) }
        val vm = viewModel(live, settings = settings)
        runCurrent()

        vm.pickLanguage(StreamLanguage.IT)
        runCurrent()
        vm.pickLanguage(StreamLanguage.DE)
        runCurrent()

        assertEquals(setOf(StreamLanguage.IT, StreamLanguage.DE), settings.flow(StreamLanguagesSetting).first())
        assertEquals(setOf(StreamLanguage.IT, StreamLanguage.DE), vm.state.value.languages)

        vm.pickLanguage(StreamLanguage.IT)
        runCurrent()

        assertEquals(setOf(StreamLanguage.DE), settings.flow(StreamLanguagesSetting).first())
        assertEquals(
            listOf(emptySet(), setOf(StreamLanguage.IT), setOf(StreamLanguage.IT, StreamLanguage.DE), setOf(StreamLanguage.DE)),
            live.asked.map { it.languages },
        )
        assertEquals(StreamOrder.MostViewers, live.asked.last().order)
    }

    @Test
    fun allLanguagesClearsThem() = runTest(dispatcher) {
        val settings = MemorySettingsStore().apply { set(StreamLanguagesSetting, setOf(StreamLanguage.IT, StreamLanguage.DE)) }
        val live = FakeLive { Page(listOf(stream("a")), null) }
        val vm = viewModel(live, settings = settings)
        runCurrent()

        vm.pickLanguage(null)
        runCurrent()

        assertEquals(emptySet<StreamLanguage>(), settings.flow(StreamLanguagesSetting).first())
        assertEquals(emptySet<StreamLanguage>(), vm.state.value.languages)
        assertEquals(listOf(setOf(StreamLanguage.IT, StreamLanguage.DE), emptySet()), live.asked.map { it.languages })
    }

    /** The next page comes after the last one's cursor, in the same order; the stream Twitch repeats shows once. */
    @Test
    fun moreAppendsLive() = runTest(dispatcher) {
        val live = FakeLive { asked ->
            if (asked.cursor == null) Page(listOf(stream("a"), stream("b")), "c1") else Page(listOf(stream("b"), stream("c")), null)
        }
        val vm = viewModel(live, settings = MemorySettingsStore().apply { set(BrowseOrderSetting, StreamOrder.RecentlyStarted) })
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a"), stream("b")), More.Idle), vm.state.value.live)

        vm.moreLive()
        runCurrent()

        assertEquals(Paged.Ready(listOf(stream("a"), stream("b"), stream("c")), More.End), vm.state.value.live)
        assertEquals(listOf(Asked(StreamOrder.RecentlyStarted, emptySet(), null), Asked(StreamOrder.RecentlyStarted, emptySet(), "c1")), live.asked)
    }

    /** The categories load once, in pages: switching tabs or a new order of the live streams asks nothing again. */
    @Test
    fun categoriesComeInPages() = runTest(dispatcher) {
        val cursors = mutableListOf<String?>()
        val top = TopCategoriesSource { cursor ->
            cursors += cursor
            if (cursor == null) Page(listOf(category("Chess")), "p2") else Page(listOf(category("Chess"), category("Art")), null)
        }
        val vm = viewModel(top = top)
        runCurrent()
        assertEquals(Paged.Ready(listOf(category("Chess")), More.Idle), vm.state.value.categories)

        vm.select(BrowseTab.Categories)
        vm.moreCategories()
        runCurrent()

        assertEquals(Paged.Ready(listOf(category("Chess"), category("Art")), More.End), vm.state.value.categories)

        vm.select(BrowseTab.Live)
        vm.chooseOrder(StreamOrder.Recommended)
        vm.select(BrowseTab.Categories)
        runCurrent()

        assertEquals(listOf(null, "p2"), cursors)
        assertEquals(BrowseTab.Categories, vm.state.value.tab)
    }

    /** Nobody signed in: no Followed tab, nothing asked, and a Followed tab saved earlier opens Live. */
    @Test
    fun followedOnlyWhenSignedIn() = runTest(dispatcher) {
        var asked = 0
        val source = FollowedCategoriesSource { asked++; listOf(category("Chess")) }

        val signedOut = viewModel(followed = source, account = Account(signedIn = false), saved = SavedStateHandle(mapOf("tab" to "Followed")))
        runCurrent()
        signedOut.refreshFollowed()
        signedOut.select(BrowseTab.Followed)
        runCurrent()

        assertEquals(null, signedOut.state.value.followed)
        assertEquals(BrowseTab.Live, signedOut.state.value.tab)
        assertEquals(0, asked)

        val signedIn = viewModel(followed = source, saved = SavedStateHandle(mapOf("tab" to "Followed")))
        assertEquals(Paged.Loading, signedIn.state.value.followed)
        runCurrent()

        assertEquals(Paged.Ready(listOf(category("Chess")), More.End), signedIn.state.value.followed)
        assertEquals(BrowseTab.Followed, signedIn.state.value.tab)
        assertEquals(1, asked)
    }

    @Test
    fun followedCategoriesKeepTheSourcesOrder() = runTest(dispatcher) {
        val vm = viewModel(followed = { listOf(category("Retro", 5), category("Minecraft", 50), category("Chess", 10)) })
        runCurrent()
        assertEquals(Paged.Ready(listOf(category("Retro", 5), category("Minecraft", 50), category("Chess", 10)), More.End), vm.state.value.followed)

        val none = viewModel(followed = { emptyList() })
        runCurrent()
        assertEquals(Paged.Empty, none.state.value.followed)
    }

    /**
     * Back from a category's page where it was unfollowed: the list changes without Loading in between. A refresh while
     * the first load is on its way asks nothing more, and a refresh that fails keeps what shows.
     */
    @Test
    fun followedReloadsQuietlyOnReturn() = runTest(dispatcher) {
        val chess = category("Chess", 8_700)
        val art = category("Art", 1_200)
        var asked = 0
        val vm = viewModel(
            followed = {
                asked++
                when (asked) {
                    1 -> listOf(chess, art)
                    2 -> listOf(art)
                    else -> throw IOException("offline")
                }
            },
        )
        val seen = mutableListOf<Paged<Category>?>()
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.state.map { it.followed }.distinctUntilChanged().toList(seen) }

        vm.refreshFollowed() // Browse shows for the first time while the first load is on its way
        runCurrent()
        assertEquals(1, asked)

        vm.refreshFollowed() // back from Chess's page, where it was unfollowed
        runCurrent()
        vm.refreshFollowed() // Twitch cannot be reached
        runCurrent()

        assertEquals(3, asked)
        assertEquals(listOf(Paged.Loading, Paged.Ready(listOf(chess, art), More.End), Paged.Ready(listOf(art), More.End)), seen)
    }

    /** Try again acts on the tab shown: its first page, its next page, or Followed; the other tabs ask nothing. */
    @Test
    fun retryRetriesTheShownTab() = runTest(dispatcher) {
        var liveCalls = 0
        var topCalls = 0
        var followedCalls = 0
        val vm = viewModel(
            live = { _, _, cursor ->
                liveCalls++
                when (liveCalls) {
                    1, 3 -> throw IOException("offline")
                    else -> if (cursor == null) Page(listOf(stream("a")), "n") else Page(listOf(stream("b")), null)
                }
            },
            top = { topCalls++; if (topCalls == 1) throw IOException("offline") else Page(listOf(category("Chess")), null) },
            followed = { followedCalls++; if (followedCalls == 1) throw IOException("offline") else listOf(category("Art")) },
        )
        runCurrent()
        assertEquals(Paged.Unreachable, vm.state.value.live)
        assertEquals(Paged.Unreachable, vm.state.value.categories)
        assertEquals(Paged.Unreachable, vm.state.value.followed)

        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a")), More.Idle), vm.state.value.live)

        vm.moreLive()
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a")), More.Failed), vm.state.value.live)

        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(stream("a"), stream("b")), More.End), vm.state.value.live)
        assertEquals(1, topCalls)
        assertEquals(1, followedCalls)

        vm.select(BrowseTab.Categories)
        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(category("Chess")), More.End), vm.state.value.categories)

        vm.select(BrowseTab.Followed)
        vm.retry()
        runCurrent()
        assertEquals(Paged.Ready(listOf(category("Art")), More.End), vm.state.value.followed)
        assertEquals(listOf(4, 2, 2), listOf(liveCalls, topCalls, followedCalls))
    }

    @Test
    fun nothingLiveIsEmpty() = runTest(dispatcher) {
        val vm = viewModel(live = { _, _, _ -> Page(emptyList(), null) })
        runCurrent()
        assertEquals(Paged.Empty, vm.state.value.live)
    }

    /**
     * Back races the unfollow on a category's page: Twitch still lists the category while the unfollow is on its way, and
     * answers Followed without it once it has landed. The category is never shown, in flight or after.
     */
    @Test
    fun aCategoryUnfollowedJustBeforeBackIsNotInFollowed() = runTest(dispatcher) {
        var unfollowLanded = false
        val pending = PendingFollows()
        val vm = viewModel(
            followed = { if (unfollowLanded) listOf(category("Retro")) else listOf(category("Chess"), category("Retro")) },
            pending = pending,
        )
        runCurrent()
        assertEquals(Paged.Ready(listOf(category("Chess"), category("Retro")), More.End), vm.state.value.followed)

        val unfollow = pending.start("Chess")
        vm.refreshFollowed()
        runCurrent()
        assertEquals("in flight", Paged.Ready(listOf(category("Retro")), More.End), vm.state.value.followed)

        unfollowLanded = true
        unfollow.finish()
        runCurrent()
        assertEquals("landed", Paged.Ready(listOf(category("Retro")), More.End), vm.state.value.followed)
    }

    /** Twitch answered Followed before the unfollow landed, and the answer reaches the list after it did: asked again. */
    @Test
    fun anAnswerThatPredatesTheUnfollowIsAskedAgain() = runTest(dispatcher) {
        val pending = PendingFollows()
        var unfollowLanded = false
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        var asked = 0
        val vm = viewModel(
            followed = {
                val staleAnswer = !unfollowLanded
                if (asked++ == 1) gate.await()
                if (staleAnswer) listOf(category("Chess")) else emptyList()
            },
            pending = pending,
        )
        runCurrent()
        val unfollow = pending.start("Chess")
        vm.refreshFollowed()
        runCurrent()
        unfollowLanded = true
        unfollow.finish()
        gate.complete(Unit)
        runCurrent()
        assertEquals(Paged.Empty, vm.state.value.followed)
    }

    /** Back in Browse after a stream: live streams a few minutes old are asked again, quietly; younger ones are not, nor on the first start. */
    @Test
    fun anOldLiveListIsAskedAgainOnReturn() = runTest(dispatcher) {
        val clock = HandClock()
        var now = "a"
        val live = FakeLive { Page(listOf(stream(now)), null) }
        val vm = viewModel(live, clock = clock)
        vm.start()
        runCurrent()
        assertEquals(1, live.asked.size)

        now = "b"
        clock.ms = LIVE_LIST_AGE_MS
        vm.start()
        runCurrent()
        assertEquals(1, live.asked.size)

        clock.ms = LIVE_LIST_AGE_MS + 1
        vm.start()
        assertEquals("what shows stays until the answer", Paged.Ready(listOf(stream("a")), More.End), vm.state.value.live)
        runCurrent()
        assertEquals(2, live.asked.size)
        assertEquals(Paged.Ready(listOf(stream("b")), More.End), vm.state.value.live)
    }
}
